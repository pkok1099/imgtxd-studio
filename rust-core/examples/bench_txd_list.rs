//! TXD listing benchmark: measures time and heap-allocation volume for the
//! two listing paths with a deterministic synthetic TXD (no game data needed).
//! Run: cargo run --release --example bench_txd_list
//!
//! `old` = parse_file_lenient (the pre-optimization UI path; copies every
//! texture payload into heap). `new` = parse_file_list (header-only).

use imgtxd_core::txd;
use std::alloc::{GlobalAlloc, Layout, System};
use std::sync::atomic::{AtomicUsize, Ordering};
use std::time::Instant;

struct CountingAlloc;
static ALLOCATED: AtomicUsize = AtomicUsize::new(0);
static ALLOC_CALLS: AtomicUsize = AtomicUsize::new(0);

unsafe impl GlobalAlloc for CountingAlloc {
    unsafe fn alloc(&self, layout: Layout) -> *mut u8 {
        ALLOCATED.fetch_add(layout.size(), Ordering::Relaxed);
        ALLOC_CALLS.fetch_add(1, Ordering::Relaxed);
        System.alloc(layout)
    }
    unsafe fn dealloc(&self, ptr: *mut u8, layout: Layout) {
        System.dealloc(ptr, layout)
    }
    unsafe fn realloc(&self, ptr: *mut u8, layout: Layout, new_size: usize) -> *mut u8 {
        if new_size > layout.size() {
            ALLOCATED.fetch_add(new_size - layout.size(), Ordering::Relaxed);
        }
        ALLOC_CALLS.fetch_add(1, Ordering::Relaxed);
        System.realloc(ptr, layout, new_size)
    }
}

#[global_allocator]
static A: CountingAlloc = CountingAlloc;

fn reset() {
    ALLOCATED.store(0, Ordering::Relaxed);
    ALLOC_CALLS.store(0, Ordering::Relaxed);
}

fn snapshot() -> (usize, usize) {
    (
        ALLOCATED.load(Ordering::Relaxed),
        ALLOC_CALLS.load(Ordering::Relaxed),
    )
}

fn main() {
    let tmp = std::env::temp_dir().join("imgtxd-bench-txd");
    std::fs::create_dir_all(&tmp).unwrap();
    let path = tmp.join("bench_list.txd");

    // 48 textures at 256x256 RGBA (256 KiB payload each -> 12 MiB total).
    let mut textures = Vec::new();
    for i in 0..48u32 {
        textures.push(txd::TxdTexture {
            name: format!("tex_{i:03}"),
            width: 256,
            height: 256,
            depth: 32,
            raster_format: txd::FORMAT_8888,
            d3d_format: 0,
            raw_pixels: vec![i as u8; 256 * 256 * 4],
            ..txd::TxdTexture::default()
        });
    }
    let bytes = txd::build_to_bytes(&textures, txd::RW_VERSION_SA);
    std::fs::write(&path, &bytes).unwrap();
    println!(
        "synthetic TXD: {} textures, {} bytes",
        textures.len(),
        bytes.len()
    );

    let iters = 20usize;

    reset();
    let t = Instant::now();
    for _ in 0..iters {
        let f = txd::parse_file_lenient(&path).unwrap();
        std::hint::black_box(f.textures.len());
    }
    let old_ms = t.elapsed().as_secs_f64() * 1000.0 / iters as f64;
    let (old_alloc, old_calls) = snapshot();

    // warmup
    let _ = txd::parse_file_list(&path).unwrap();
    reset();
    let t = Instant::now();
    for _ in 0..iters {
        let f = txd::parse_file_list(&path).unwrap();
        std::hint::black_box(f.textures.len());
    }
    let new_ms = t.elapsed().as_secs_f64() * 1000.0 / iters as f64;
    let (new_alloc, new_calls) = snapshot();

    reset();
    let t = Instant::now();
    for _ in 0..iters {
        let px = txd::decode_entry_pixels_at(&path, 0).unwrap();
        std::hint::black_box(px.len());
    }
    let dec_ms = t.elapsed().as_secs_f64() * 1000.0 / iters as f64;
    let (dec_alloc, dec_calls) = snapshot();

    println!(
        "old parse_file_lenient : {old_ms:8.3} ms/iter  alloc {:>9} B / {old_calls} calls",
        old_alloc / iters
    );
    println!(
        "new parse_file_list    : {new_ms:8.3} ms/iter  alloc {:>9} B / {new_calls} calls",
        new_alloc / iters
    );
    println!(
        "decode_entry_pixels_at : {dec_ms:8.3} ms/iter  alloc {:>9} B / {dec_calls} calls",
        dec_alloc / iters
    );
    println!(
        "listing allocation ratio old/new: {:.1}x",
        old_alloc as f64 / new_alloc.max(1) as f64
    );
}

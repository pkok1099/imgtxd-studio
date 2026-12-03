//! Raw-format TXD decode benchmark (deterministic synthetic textures).
//! Isolates level-0 decode of each raster format from file I/O.
//!
//! cargo run --release --example bench_decode_formats
use imgtxd_core::txd;
use std::alloc::{GlobalAlloc, Layout, System};
use std::sync::atomic::{AtomicUsize, Ordering};
use std::time::Instant;

struct CountingAlloc;
static ALLOCATED: AtomicUsize = AtomicUsize::new(0);
static CALLS: AtomicUsize = AtomicUsize::new(0);
unsafe impl GlobalAlloc for CountingAlloc {
    unsafe fn alloc(&self, l: Layout) -> *mut u8 {
        ALLOCATED.fetch_add(l.size(), Ordering::Relaxed);
        CALLS.fetch_add(1, Ordering::Relaxed);
        System.alloc(l)
    }
    unsafe fn dealloc(&self, p: *mut u8, l: Layout) {
        System.dealloc(p, l)
    }
    unsafe fn realloc(&self, p: *mut u8, l: Layout, n: usize) -> *mut u8 {
        if n > l.size() {
            ALLOCATED.fetch_add(n - l.size(), Ordering::Relaxed);
        }
        CALLS.fetch_add(1, Ordering::Relaxed);
        System.realloc(p, l, n)
    }
}
#[global_allocator]
static A: CountingAlloc = CountingAlloc;

fn main() {
    let (w, h) = (1024usize, 1024usize);
    let cases: [(&str, u32, u32, usize); 5] = [
        ("RGBA8888", txd::FORMAT_8888, 32, 4),
        ("RGB888", txd::FORMAT_888, 24, 3),
        ("RGB565", txd::FORMAT_565, 16, 2),
        ("RGBA4444", txd::FORMAT_4444, 16, 2),
        ("RGBA1555", txd::FORMAT_1555, 16, 2),
    ];
    let iters = 10usize;
    for (name, fmt, depth, bpp) in cases {
        let mut raw = vec![0u8; w * h * bpp];
        for (i, b) in raw.iter_mut().enumerate() {
            *b = (i.wrapping_mul(31) & 0xFF) as u8;
        }
        let entry = txd::TxdTexture {
            name: name.to_string(),
            width: w,
            height: h,
            depth,
            raster_format: fmt,
            raw_pixels: raw,
            ..txd::TxdTexture::default()
        };
        let _ = txd::decode_pixels(&entry).unwrap(); // warmup
        ALLOCATED.store(0, Ordering::Relaxed);
        CALLS.store(0, Ordering::Relaxed);
        let t = Instant::now();
        for _ in 0..iters {
            let px = txd::decode_pixels(&entry).unwrap();
            std::hint::black_box(px.len());
        }
        let ms = t.elapsed().as_secs_f64() * 1000.0 / iters as f64;
        let a = ALLOCATED.load(Ordering::Relaxed) / iters;
        let c = CALLS.load(Ordering::Relaxed) / iters;
        println!("{name:<10} 1024x1024 decode {ms:8.2} ms  alloc {a:>9} B / {c} calls");
    }
}

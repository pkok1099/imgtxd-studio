//! Stable phase benchmark for a real texdb cache directory (local benchmark
//! only; game data never ships to CI). Best-of-N wall time plus bytes allocated
//! per call, so copy/clone removals show up even when wall time is noisy.
//!
//! cargo run --release --example bench_texdb_phases -- <cache_dir> <name> [iters]

use imgtxd_core::texdb;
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

fn reset() {
    ALLOCATED.store(0, Ordering::Relaxed);
    CALLS.store(0, Ordering::Relaxed);
}
fn snap() -> (usize, usize) {
    (
        ALLOCATED.load(Ordering::Relaxed),
        CALLS.load(Ordering::Relaxed),
    )
}

fn main() {
    let args: Vec<String> = std::env::args().collect();
    let dir = std::path::Path::new(&args[1]);
    let name = &args[2];
    let iters: usize = args.get(3).and_then(|s| s.parse().ok()).unwrap_or(5);
    println!("cache {} name {name} iters {iters}", dir.display());

    // resolve_cache_name
    let mut best = f64::INFINITY;
    for _ in 0..iters {
        let t = Instant::now();
        let r = texdb::resolve_cache_name(dir).unwrap();
        best = best.min(t.elapsed().as_secs_f64());
        std::hint::black_box(r);
    }
    println!("resolve_cache_name : {:8.3} ms", best * 1000.0);

    // describe_cache
    let mut best = f64::INFINITY;
    let mut alloc = 0usize;
    let mut calls = 0usize;
    for _ in 0..iters {
        reset();
        let t = Instant::now();
        let d = texdb::describe_cache(dir).unwrap();
        let e = t.elapsed().as_secs_f64();
        std::hint::black_box(d.textures.len());
        if e < best {
            best = e;
            (alloc, calls) = snap();
        }
    }
    println!(
        "describe_cache     : {:8.3} ms  alloc {:>11} B / {calls} calls",
        best * 1000.0,
        alloc
    );

    // TexdbCache::load
    let mut best = f64::INFINITY;
    let mut alloc = 0usize;
    let mut calls = 0usize;
    for _ in 0..iters {
        reset();
        let t = Instant::now();
        let c = texdb::TexdbCache::load(dir, name).unwrap();
        let e = t.elapsed().as_secs_f64();
        std::hint::black_box(c.manifest.len());
        if e < best {
            best = e;
            (alloc, calls) = snap();
        }
    }
    println!(
        "TexdbCache::load   : {:8.3} ms  alloc {:>11} B / {calls} calls",
        best * 1000.0,
        alloc
    );

    // decode_pixels_at over 100 deterministic indices
    let n = 100usize;
    reset();
    let t = Instant::now();
    let mut ok = 0usize;
    for k in 0..n {
        let idx = (k * 12445) / n;
        if let Some((_, _, _, px)) = texdb::decode_pixels_at(dir, name, idx) {
            ok += 1;
            std::hint::black_box(px.len());
        }
    }
    let per = t.elapsed().as_secs_f64() * 1000.0 / n as f64;
    let (alloc, calls) = snap();
    println!(
        "decode_pixels_at   : {per:8.3} ms/call ({ok}/{n} ok)  alloc {:>11} B / {calls} calls total",
        alloc
    );
}

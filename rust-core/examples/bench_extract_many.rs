//! Extract benchmark for a real RenderWare .img (local benchmark only; game data
//! never ships to CI). Compares the Kotlin/JNI-shaped call pattern
//! (re-open the archive per entry) with one open + serial extraction and
//! with one open + `extract_many` (parallel).
//!
//! cargo run --release --example bench_extract_many -- <img> <dest_dir> [rounds]

use imgtxd_core::img::ImgArchive;
use std::path::{Path, PathBuf};
use std::time::Instant;

fn clear(dir: &Path) {
    let _ = std::fs::remove_dir_all(dir);
    std::fs::create_dir_all(dir).expect("create dest dir");
}

fn report(label: &str, secs: f64, bytes: u64, entries: usize) {
    let mib = bytes as f64 / (1024.0 * 1024.0);
    println!(
        "{label:<22} {:8.1} ms  {:7.1} MiB/s  {} entries",
        secs * 1000.0,
        mib / secs,
        entries
    );
}

fn main() {
    let args: Vec<String> = std::env::args().collect();
    if args.len() < 3 {
        eprintln!("usage: bench_extract_many <img> <dest_dir> [rounds]");
        return;
    }
    let img = PathBuf::from(&args[1]);
    let root = PathBuf::from(&args[2]);
    let rounds: usize = args.get(3).and_then(|s| s.parse().ok()).unwrap_or(2);

    let listing = ImgArchive::open(&img, None).expect("open archive");
    let entries = listing.entries.len();
    let bytes: u64 = listing.entries.iter().map(|e| e.size_bytes()).sum();
    println!(
        "archive {} entries {} payload {} MiB rounds {}",
        img.display(),
        entries,
        bytes / (1024 * 1024),
        rounds
    );

    let mut best_reopen = f64::INFINITY;
    let mut best_serial = f64::INFINITY;
    let mut best_batch = f64::INFINITY;
    for _ in 0..rounds {
        clear(&root);
        let t = Instant::now();
        for (i, e) in listing.entries.iter().enumerate() {
            let archive = ImgArchive::open(&img, None).expect("open");
            archive
                .extract(e, &root.join(format!("{i:05}.bin")))
                .expect("extract");
        }
        best_reopen = best_reopen.min(t.elapsed().as_secs_f64());

        clear(&root);
        let t = Instant::now();
        for (i, e) in listing.entries.iter().enumerate() {
            listing
                .extract(e, &root.join(format!("{i:05}.bin")))
                .expect("extract");
        }
        best_serial = best_serial.min(t.elapsed().as_secs_f64());
    }

    for _ in 0..rounds {
        clear(&root);
        let jobs: Vec<(usize, PathBuf)> = listing
            .entries
            .iter()
            .enumerate()
            .map(|(i, _)| (i, root.join(format!("{i:05}.bin"))))
            .collect();
        let t = Instant::now();
        let n = listing.extract_many(&jobs).expect("extract_many");
        assert_eq!(n, jobs.len());
        best_batch = best_batch.min(t.elapsed().as_secs_f64());
    }
    clear(&root);

    report("serial + reopen", best_reopen, bytes, entries);
    report("serial, one open", best_serial, bytes, entries);
    report("extract_many", best_batch, bytes, entries);
}

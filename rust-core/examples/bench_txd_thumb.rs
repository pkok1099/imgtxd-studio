//! Full decode vs native thumbnail decode for a 1024x1024 TXD texture.
//! Shows the JNI/Java-heap payload the UI would otherwise hold per card.
//!
//! cargo run --release --example bench_txd_thumb
use imgtxd_core::txd;
use std::time::Instant;

fn main() {
    let (w, h) = (1024usize, 1024usize);
    let max: usize = std::env::args()
        .nth(1)
        .and_then(|s| s.parse().ok())
        .unwrap_or(256);
    let entry = txd::TxdTexture {
        name: "big".to_string(),
        width: w,
        height: h,
        depth: 32,
        raster_format: txd::FORMAT_8888,
        raw_pixels: vec![0x5A; w * h * 4],
        ..txd::TxdTexture::default()
    };
    let bytes = txd::build_to_bytes(&[entry], txd::RW_VERSION_SA);
    let path = std::env::temp_dir().join("imgtxd-bench-thumb.txd");
    std::fs::write(&path, &bytes).unwrap();

    let iters = 10usize;
    let _ = txd::decode_entry_pixels_at(&path, 0).unwrap();
    let t = Instant::now();
    let mut full_len = 0usize;
    for _ in 0..iters {
        full_len = txd::decode_entry_pixels_at(&path, 0).unwrap().len();
    }
    let full_ms = t.elapsed().as_secs_f64() * 1000.0 / iters as f64;

    let _ = txd::decode_entry_pixels_at_thumb(&path, 0, max).unwrap();
    let t = Instant::now();
    let mut thumb_len = 0usize;
    let mut thumb_dims = (0, 0);
    for _ in 0..iters {
        let (tw, th, px) = txd::decode_entry_pixels_at_thumb(&path, 0, max).unwrap();
        thumb_len = px.len();
        thumb_dims = (tw, th);
    }
    let thumb_ms = t.elapsed().as_secs_f64() * 1000.0 / iters as f64;

    println!(
        "full  {w}x{h}: {full_ms:7.2} ms, returned {} B ({:.1} MiB)",
        full_len * 4,
        (full_len * 4) as f64 / (1 << 20) as f64
    );
    println!(
        "thumb(max {max}) {}x{}: {thumb_ms:7.2} ms, returned {} B ({:.1} KiB)",
        thumb_dims.0,
        thumb_dims.1,
        thumb_len * 4,
        (thumb_len * 4) as f64 / 1024.0
    );
    println!(
        "JNI bytes avoided: {} B ({:.1}x)",
        (full_len - thumb_len) * 4,
        full_len as f64 / thumb_len as f64
    );
    std::fs::remove_file(&path).ok();
}

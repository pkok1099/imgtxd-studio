//! IMG rebuild / audit benchmark (local data only; copies are made by the
//! caller — this example mutates the archive it is given).
//!
//!   bench_rebuild packed <img>
//!   bench_rebuild frag   <img> <stride>   (delete every stride-th entry)
use std::time::Instant;

fn ms(t: Instant) -> f64 {
    t.elapsed().as_secs_f64() * 1000.0
}

fn main() {
    let a: Vec<String> = std::env::args().collect();
    let mode = a.get(1).map(|s| s.as_str()).unwrap_or("");
    let path = std::path::Path::new(&a[2]);
    let len = std::fs::metadata(path).unwrap().len();
    match mode {
        "packed" => {
            let mut arc = imgtxd_core::img::ImgArchive::open(path, None).unwrap();
            let t = Instant::now();
            arc.rebuild().unwrap();
            println!(
                "rebuild packed: {:.1} ms | {} B -> {} B | entries {}",
                ms(t),
                len,
                std::fs::metadata(path).unwrap().len(),
                arc.entries.len()
            );
        }
        "frag" => {
            let stride: usize = a[3].parse().unwrap();
            let mut arc = imgtxd_core::img::ImgArchive::open(path, None).unwrap();
            let n = arc.entries.len();
            let del: Vec<usize> = (0..n).step_by(stride.max(2)).collect();
            let td = Instant::now();
            arc.delete(&del).unwrap();
            let delete_ms = ms(td);
            let t = Instant::now();
            arc.rebuild().unwrap();
            let rebuild_ms = ms(t);
            println!(
                "delete {} / {}: {:.1} ms | rebuild fragmented: {:.1} ms | {} B -> {} B | entries {}",
                del.len(),
                n,
                delete_ms,
                rebuild_ms,
                len,
                std::fs::metadata(path).unwrap().len(),
                arc.entries.len()
            );
        }
        _ => panic!("usage: bench_rebuild packed|frag ..."),
    }
}

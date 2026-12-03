//! Game-folder audit benchmark (local data only). Calls the same public
//! entry point as `nativeGameAudit` and prints wall time + the report's
//! summary lines, so before/after stays directly comparable.
//!
//!   bench_audit <files_dir>
use std::time::Instant;

fn main() {
    let a: Vec<String> = std::env::args().collect();
    let dir = std::path::Path::new(&a[1]);
    let t = Instant::now();
    let report = imgtxd_core::audit::audit_game_folder(dir).expect("audit");
    let ms = t.elapsed().as_secs_f64() * 1000.0;
    println!(
        "audit_game_folder: {ms:.1} ms | {} bytes report",
        report.len()
    );
    for line in report.lines() {
        if line.contains("Cache texdb terbaca")
            || line.contains("Tekstur disediakan")
            || line.contains("TEKSTUR HILANG")
            || line.contains("TEKSTUR TAK TERPAKAI")
            || line.contains("batas kerja")
        {
            println!("  {line}");
        }
    }
}

//! Synthetic hot-path benchmark that can run anywhere (no game data, no
//! device): IMG open/extract, TXD list/decode/thumb, texdb describe/decode.
//! Numbers are only comparable on the same machine class; the checked-in
//! baseline was produced in release mode on a 4-vCPU x86_64 VM.
//!
//! cargo run --release --example bench_hotpaths
//! cargo run --release --example bench_hotpaths -- --check rust-core/bench/hotpaths-baseline.tsv
//!
//! `--check` exits 1 when a phase is slower than baseline × tolerance
//! (default 1.5, loose enough for a noisy shared VM) or missing from it.

use imgtxd_core::img::{ImgArchive, ImgVersion};
use imgtxd_core::texdb::{self, TexEncoding};
use imgtxd_core::txd;
use std::path::{Path, PathBuf};
use std::time::Instant;

const IMG_ENTRIES: usize = 2000;
const IMG_ENTRY_BYTES: usize = 4096;
const EXTRACT_ENTRIES: usize = 500;
const TXD_TEXTURES: usize = 512;
const TXD_DIM: usize = 32;
const TEXDB_TEXTURES: usize = 2000;
const TEXDB_DIM: usize = 32;

fn best_of(n: usize, mut f: impl FnMut()) -> f64 {
    let mut best = f64::INFINITY;
    for _ in 0..n {
        let t = Instant::now();
        f();
        best = best.min(t.elapsed().as_secs_f64() * 1000.0);
    }
    best
}

fn clear(dir: &Path) {
    let _ = std::fs::remove_dir_all(dir);
    std::fs::create_dir_all(dir).expect("create dir");
}

fn build_img(root: &Path) -> PathBuf {
    let img = root.join("bench.img");
    let src = root.join("payload.bin");
    std::fs::write(&src, vec![0xA5u8; IMG_ENTRY_BYTES]).unwrap();
    let mut arc = ImgArchive::create_empty(&img, ImgVersion::Ver2, None).unwrap();
    for i in 0..IMG_ENTRIES {
        arc.add(&src, Some(&format!("e{i:04}.bin"))).unwrap();
    }
    img
}

fn build_txd(root: &Path) -> PathBuf {
    let entries: Vec<txd::TxdTexture> = (0..TXD_TEXTURES)
        .map(|i| txd::TxdTexture {
            name: format!("t{i:04}"),
            width: TXD_DIM,
            height: TXD_DIM,
            depth: 32,
            raster_format: txd::FORMAT_8888,
            raw_pixels: vec![0x7F; TXD_DIM * TXD_DIM * 4],
            ..txd::TxdTexture::default()
        })
        .collect();
    let path = root.join("bench.txd");
    std::fs::write(&path, txd::build_to_bytes(&entries, txd::RW_VERSION_SA)).unwrap();
    path
}

fn build_texdb(root: &Path) {
    let level0 = vec![0x11u8; TEXDB_DIM * TEXDB_DIM / 2]; // DXT1
    let mut manifest = String::new();
    let mut listings: Vec<Option<Vec<u8>>> = Vec::with_capacity(TEXDB_TEXTURES);
    for i in 0..TEXDB_TEXTURES {
        let name = format!("t{i:04}");
        manifest.push_str(&format!(
            "\"{name}\" width={TEXDB_DIM} height={TEXDB_DIM}\n"
        ));
        listings.push(texdb::build_listing(
            &name,
            TexEncoding::Dxt1,
            TEXDB_DIM,
            TEXDB_DIM,
            &[&level0],
            false,
        ));
    }
    let refs: Vec<Option<&[u8]>> = listings.iter().map(|l| l.as_deref()).collect();
    let (dat, toc) = texdb::rebuild_dat_toc(&refs);
    std::fs::write(root.join("bench.txt"), manifest).unwrap();
    std::fs::write(root.join("bench.etc.dat"), dat).unwrap();
    std::fs::write(root.join("bench.etc.toc"), toc).unwrap();
}

fn run_phases(root: &Path, out: &mut Vec<(String, f64)>) {
    let img_path = build_img(root);
    let archive = ImgArchive::open(&img_path, None).unwrap();
    let extract_dir = root.join("extract_out");
    let jobs: Vec<(usize, PathBuf)> = (0..EXTRACT_ENTRIES)
        .map(|i| (i, extract_dir.join(format!("{i:04}.bin"))))
        .collect();

    let ms = best_of(20, || {
        std::hint::black_box(ImgArchive::open(&img_path, None).unwrap());
    });
    out.push(("img_open".into(), ms));

    let ms = best_of(5, || {
        clear(&extract_dir);
        for (idx, dest) in &jobs {
            let arc = ImgArchive::open(&img_path, None).unwrap();
            arc.extract(&arc.entries[*idx], dest).unwrap();
        }
    });
    out.push(("img_extract_reopen".into(), ms));

    let ms = best_of(5, || {
        clear(&extract_dir);
        for (idx, dest) in &jobs {
            archive.extract(&archive.entries[*idx], dest).unwrap();
        }
    });
    out.push(("img_extract_one_open".into(), ms));

    let ms = best_of(5, || {
        clear(&extract_dir);
        archive.extract_many(&jobs).unwrap();
    });
    out.push(("img_extract_many".into(), ms));

    let txd_path = build_txd(root);
    let ms = best_of(20, || {
        std::hint::black_box(txd::parse_file_list(&txd_path).unwrap());
    });
    out.push(("txd_list".into(), ms));

    let mid = TXD_TEXTURES / 2;
    let ms = best_of(20, || {
        std::hint::black_box(txd::decode_entry_pixels_at(&txd_path, mid).unwrap());
    });
    out.push(("txd_decode_one".into(), ms));

    let ms = best_of(20, || {
        std::hint::black_box(txd::decode_entry_pixels_at_thumb(&txd_path, mid, 128).unwrap());
    });
    out.push(("txd_thumb128".into(), ms));

    build_texdb(root);
    let ms = best_of(10, || {
        std::hint::black_box(texdb::describe_cache(root).unwrap());
    });
    out.push(("texdb_describe".into(), ms));

    let ms = best_of(3, || {
        std::hint::black_box(texdb::TexdbCache::load(root, "bench").unwrap());
    });
    out.push(("texdb_load".into(), ms));

    let ms = best_of(20, || {
        std::hint::black_box(texdb::decode_pixels_at(root, "bench", mid).unwrap());
    });
    out.push(("texdb_decode_one".into(), ms));

    let _ = std::fs::remove_dir_all(&extract_dir);
}

fn read_baseline(path: &Path) -> Vec<(String, f64)> {
    let text = std::fs::read_to_string(path).expect("read baseline");
    let mut out = Vec::new();
    for line in text.lines() {
        let line = line.trim();
        if line.is_empty() || line.starts_with('#') {
            continue;
        }
        let mut parts = line.split('\t');
        let (Some(name), Some(ms)) = (parts.next(), parts.next()) else {
            continue;
        };
        if let Ok(v) = ms.trim().parse::<f64>() {
            out.push((name.to_string(), v));
        }
    }
    out
}

fn main() {
    let args: Vec<String> = std::env::args().collect();
    let mut check: Option<PathBuf> = None;
    let mut tolerance = 1.5f64;
    let mut i = 1;
    while i < args.len() {
        match args[i].as_str() {
            "--check" => {
                check = args.get(i + 1).map(PathBuf::from);
                i += 1;
            }
            "--tolerance" => {
                tolerance = args
                    .get(i + 1)
                    .and_then(|s| s.parse().ok())
                    .unwrap_or(tolerance);
                i += 1;
            }
            other => eprintln!("ignoring unknown argument: {other}"),
        }
        i += 1;
    }

    let root = std::env::temp_dir().join(format!("imgtxd-hotpaths-{}", std::process::id()));
    clear(&root);
    let mut out = Vec::new();
    run_phases(&root, &mut out);
    let _ = std::fs::remove_dir_all(&root);

    println!("# imgtxd hot-path benchmark (synthetic, no game data)");
    println!(
        "# os={} arch={} cpus={}",
        std::env::consts::OS,
        std::env::consts::ARCH,
        std::thread::available_parallelism()
            .map(|p| p.get())
            .unwrap_or(0)
    );
    println!("# scale: img_entries={IMG_ENTRIES} extract={EXTRACT_ENTRIES} txd={TXD_TEXTURES} texdb={TEXDB_TEXTURES}");
    for (name, ms) in &out {
        println!("{name}\t{ms:.3}");
    }

    let Some(base_path) = check else {
        return;
    };
    let baseline = read_baseline(&base_path);
    let mut failed = 0;
    for (name, ms) in &out {
        match baseline.iter().find(|(n, _)| n == name) {
            Some((_, base)) => {
                let limit = base * tolerance;
                if *ms > limit {
                    println!("REGRESSED {name}: {ms:.3} ms > {limit:.3} ms (baseline {base:.3})");
                    failed += 1;
                } else {
                    println!("ok {name}: {ms:.3} ms (baseline {base:.3})");
                }
            }
            None => {
                println!("REGRESSED {name}: missing from baseline");
                failed += 1;
            }
        }
    }
    if failed > 0 {
        eprintln!("{failed} phase(s) regressed beyond {tolerance}x tolerance");
        std::process::exit(1);
    }
}

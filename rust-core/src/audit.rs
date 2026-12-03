//! Whole-game texture audit: cross-references every texture a game's DFF
//! models need against everything its texdb caches provide, and reports
//! what is missing (white/invisible models in game) and what is unused.
//!
//! Scope note: textures provided by TXD archives inside IMGs are not
//! counted yet (mobile games resolve vehicle/ped textures from texdb
//! caches, which is where missing-texture bugs actually bite).

use std::collections::{BTreeMap, BTreeSet, HashMap};
use std::path::Path;
use std::time::{Duration, Instant};

use crate::dff;
use crate::img::ImgArchive;
use crate::texdb;

/// Case-insensitive `.dff` suffix test without allocating a lowercased copy
/// of every entry name (the old `clean_name().to_lowercase().ends_with`).
fn is_dff(name: &str) -> bool {
    name.len() >= 4 && name[name.len() - 4..].eq_ignore_ascii_case(".dff")
}

// Aggregate work budget for one audit run. Every per-format bound (one
// archive's entry count, one chunk's depth/size, one read's allocation) is
// per-unit; a crafted folder multiplies them (IMG entries × DFF texture names)
// into quadratic string retention and repeated reads. These caps bound the
// whole scan. When one is hit the report is still produced, with a note.
const MAX_SCANNED_IMGS: usize = 200_000;
const MAX_SCANNED_DFFS: usize = 200_000;
const MAX_RETAINED_PAIRS: usize = 2_000_000;
const MAX_BYTES_READ: u64 = 512 * 1024 * 1024;
const MAX_WALL_TIME: Duration = Duration::from_secs(20);

/// Audits a GTA `files/` folder (the one containing `texdb/` and the .img
/// archives). Returns an Indonesian report.
pub fn audit_game_folder(files_dir: &Path) -> Result<String, String> {
    let started = Instant::now();
    let mut truncated = false;
    if !files_dir.is_dir() {
        return Err(format!("bukan folder: {}", files_dir.display()));
    }
    // 1. Provided textures from every texdb cache: real names + affiliate
    // names (an affiliate provides its target under another name).
    let mut provided: BTreeSet<String> = BTreeSet::new();
    let mut real_textures: BTreeSet<String> = BTreeSet::new();
    let mut affiliate_targets: HashMap<String, String> = HashMap::new();
    let texdb_dir = files_dir.join("texdb");
    let mut cache_count = 0usize;
    if texdb_dir.is_dir() {
        for entry in std::fs::read_dir(&texdb_dir).map_err(|e| e.to_string())? {
            if started.elapsed() > MAX_WALL_TIME {
                truncated = true;
                break;
            }
            let path = entry.map_err(|e| e.to_string())?.path();
            if !path.is_dir() {
                continue;
            }
            let name = path
                .file_name()
                .unwrap_or_default()
                .to_string_lossy()
                .into_owned();
            if !path.join(format!("{name}.txt")).exists() {
                continue;
            }
            // Manifest only: the audit never decodes cache payloads, so it
            // must not read a multi-hundred-MB .dat just to list names.
            if let Ok(manifest) = texdb::load_manifest(&path, &name) {
                cache_count += 1;
                for m in &manifest {
                    let key = m.name.to_lowercase();
                    provided.insert(key.clone());
                    match &m.affiliate {
                        Some(target) => {
                            affiliate_targets.insert(key, target.to_lowercase());
                        }
                        None => {
                            real_textures.insert(key);
                        }
                    }
                }
            }
        }
    }

    // 2. Referenced textures from every DFF inside every IMG. Android SA
    // keeps its model archives inside texdb/ and anim/, so scan recursively
    // (depth-limited) rather than only the root.
    let mut referenced: BTreeMap<String, BTreeSet<String>> = BTreeMap::new();
    let mut img_count = 0usize;
    let mut dff_count = 0usize;
    let mut img_paths: Vec<std::path::PathBuf> = Vec::new();
    fn collect_imgs(
        dir: &Path,
        depth: usize,
        out: &mut Vec<std::path::PathBuf>,
        truncated: &mut bool,
    ) {
        if depth > 4 || out.len() >= MAX_SCANNED_IMGS {
            *truncated |= out.len() >= MAX_SCANNED_IMGS;
            return;
        }
        let Ok(rd) = std::fs::read_dir(dir) else {
            return;
        };
        for entry in rd.flatten() {
            if out.len() >= MAX_SCANNED_IMGS {
                *truncated = true;
                return;
            }
            let path = entry.path();
            if path.is_dir() {
                collect_imgs(&path, depth + 1, out, truncated);
            } else if path
                .extension()
                .map(|x| x.eq_ignore_ascii_case("img"))
                .unwrap_or(false)
            {
                out.push(path);
            }
        }
    }
    collect_imgs(files_dir, 0, &mut img_paths, &mut truncated);
    let mut bytes_read: u64 = 0;
    let mut retained_pairs: usize = 0;
    'archives: for path in &img_paths {
        if dff_count >= MAX_SCANNED_DFFS || started.elapsed() > MAX_WALL_TIME {
            truncated = true;
            break;
        }
        let path = path.as_path();
        // VER1 needs its .dir next to the .img.
        let dir_path = path.with_extension("dir");
        let dir_ref = if dir_path.exists() {
            Some(dir_path.as_path())
        } else {
            None
        };
        let archive = match ImgArchive::open(path, dir_ref) {
            Ok(a) => a,
            Err(_) => continue,
        };
        img_count += 1;
        // One open per archive and one reusable byte buffer per entry:
        // the old loop opened the archive file and allocated a fresh Vec for
        // every DFF (13k opens/allocations on gta3.img alone).
        let Ok(mut reader) = archive.reader() else {
            continue;
        };
        let mut bytes: Vec<u8> = Vec::new();
        for e in &archive.entries {
            let clean = e.clean_name();
            if !is_dff(clean) {
                continue;
            }
            if dff_count >= MAX_SCANNED_DFFS
                || retained_pairs >= MAX_RETAINED_PAIRS
                || started.elapsed() > MAX_WALL_TIME
            {
                truncated = true;
                break 'archives;
            }
            let Ok(()) = reader.read_entry_into(e, &mut bytes) else {
                continue;
            };
            let next_bytes = bytes_read.saturating_add(bytes.len() as u64);
            if next_bytes > MAX_BYTES_READ {
                truncated = true;
                break 'archives;
            }
            bytes_read = next_bytes;
            dff_count += 1;
            for name in dff::texture_names(&bytes) {
                let entry = referenced.entry(name.to_lowercase()).or_default();
                if entry.insert(clean.to_string()) {
                    retained_pairs += 1;
                }
                if retained_pairs >= MAX_RETAINED_PAIRS {
                    truncated = true;
                    break 'archives;
                }
            }
        }
    }

    // 3. Diff. A referenced name is satisfied when provided directly or via
    // an affiliate whose target is referenced... affiliates provide their
    // own name, so direct set membership is the test. A real texture counts
    // as used when referenced by name, or when one of its affiliates is.
    let missing: Vec<(&String, &BTreeSet<String>)> = referenced
        .iter()
        .filter(|(name, _)| !provided.contains(*name))
        .collect();
    let mut used: BTreeSet<String> = BTreeSet::new();
    for name in referenced.keys() {
        if real_textures.contains(name) {
            used.insert(name.clone());
        }
        if let Some(target) = affiliate_targets.get(name) {
            used.insert(target.clone());
        }
    }
    let unused: Vec<&String> = real_textures
        .iter()
        .filter(|n| !used.contains(*n))
        .collect();

    let mut out = String::new();
    out.push_str(&format!("Folder: {}\n", files_dir.display()));
    out.push_str(&format!(
        "Cache texdb terbaca: {cache_count} · arsip IMG: {img_count} · DFF diperiksa: {dff_count}\n"
    ));
    out.push_str(&format!(
        "Tekstur disediakan cache: {} ({} asli + {} alias)\n",
        provided.len(),
        real_textures.len(),
        affiliate_targets.len()
    ));
    out.push_str(&format!("Tekstur dirujuk DFF: {}\n\n", referenced.len()));
    out.push_str(&format!(
        "TEKSTUR HILANG ({}): dirujuk model tapi tidak ada di cache mana pun — penyebab klasik model putih/tak terlihat.\n",
        missing.len()
    ));
    for (name, dffs) in missing.iter().take(100) {
        out.push_str(&format!(
            "  - {name} (dipakai {} DFF, mis. {})\n",
            dffs.len(),
            dffs.iter().next().cloned().unwrap_or_default()
        ));
    }
    if missing.len() > 100 {
        out.push_str(&format!("  … dan {} lainnya\n", missing.len() - 100));
    }
    out.push_str(&format!(
        "\nTEKSTUR TAK TERPAKAI ({}): ada di cache tapi tidak dirujuk DFF mana pun (kandidat aman untuk dihapus demi ukuran).\n",
        unused.len()
    ));
    for name in unused.iter().take(50) {
        out.push_str(&format!("  - {name}\n"));
    }
    if unused.len() > 50 {
        out.push_str(&format!("  … dan {} lainnya\n", unused.len() - 50));
    }
    out.push_str(
        "\nCatatan: tekstur dari arsip TXD di dalam IMG belum dihitung; tekstur bawaan mesin (font, corona, dsb.) bisa tampak 'hilang' padahal disediakan TXD internal game.\n",
    );
    if truncated {
        out.push_str(
            "\nCatatan: audit dihentikan lebih awal karena batas kerja agregat (jumlah jalur IMG/entri DFF, pasangan tekstur, byte terbaca, atau waktu) tercapai — hasil mungkin tidak lengkap.\n",
        );
    }
    Ok(out)
}

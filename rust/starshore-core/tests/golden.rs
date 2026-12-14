//! Mencocokkan hasil Rust dengan berkas emas yang dibuat dari kode Kotlin (GoldenGen).
//! Jika tes ini gagal, perilaku Rust berbeda dari Kotlin dan pengguna akan melihat urutan/daftar yang beda.

use starshore_core::video_list::{chips, search, Entry, Sort};

fn load() -> String {
    std::fs::read_to_string(concat!(env!("CARGO_MANIFEST_DIR"), "/tests/golden/videolist.tsv"))
        .expect("berkas emas hilang")
}

#[test]
fn rust_matches_kotlin_golden() {
    let text = load();
    let mut entries: Vec<Entry> = Vec::new();
    let mut dataset = String::new();
    let mut checked = 0usize;
    let mut chips_checked = 0usize;
    for line in text.lines() {
        if line.starts_with('#') || line.is_empty() {
            continue;
        }
        let f: Vec<&str> = line.split('\t').collect();
        match f[0] {
            "DATASET" => {
                dataset = f[1].to_string();
                entries.clear();
            }
            "E" => entries.push(Entry {
                // E, nama, folder, ukuran, waktu, hay (huruf kecil dari Kotlin), key (huruf kecil dari Kotlin)
                folder: f[2].to_string(),
                size: f[3].parse().unwrap(),
                modified: f[4].parse().unwrap(),
                hay: f[5].to_string(),
                key: f[6].to_string(),
            }),
            "CHIPS" => {
                let want: Vec<(String, usize)> =
                    f[1..].chunks(2).map(|p| (p[0].to_string(), p[1].parse().unwrap())).collect();
                let folders: Vec<String> = entries.iter().map(|e| e.folder.clone()).collect();
                assert_eq!(chips(&folders), want, "chip folder berbeda pada dataset {dataset}");
                chips_checked += 1;
            }
            "Q" => {
                // Q, kueri mentah, token (dipisah \x1f), folder (* semua / =nama), kode urut, indeks hasil
                let tokens: Vec<String> =
                    if f[2].is_empty() { vec![] } else { f[2].split('\u{1f}').map(|s| s.to_string()).collect() };
                let folder = if f[3] == "*" { None } else { Some(&f[3][1..]) };
                let sort = Sort::from_code(f[4].parse().unwrap()).unwrap();
                let want: Vec<usize> =
                    if f[5].is_empty() { vec![] } else { f[5].split(',').map(|s| s.parse().unwrap()).collect() };
                let got = search(&entries, &tokens, folder, sort);
                assert_eq!(
                    got, want,
                    "hasil beda: dataset {dataset}, kueri {:?}, folder {:?}, urut {:?}",
                    f[1], folder, sort
                );
                checked += 1;
            }
            "END" => {}
            other => panic!("baris tidak dikenal: {other}"),
        }
    }
    assert!(checked > 1000, "terlalu sedikit kasus emas: {checked}");
    assert_eq!(chips_checked, 4);
}

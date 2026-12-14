//! Daftar video: cari, urut, dan chip folder.
//!
//! Harus menghasilkan urutan yang SAMA PERSIS dengan implementasi Kotlin (VideoList.kt):
//! - semua kata pencarian harus cocok pada teks "nama folder",
//! - perbandingan teks per unit UTF-16 (seperti String.compareTo di JVM), bukan per byte UTF-8,
//! - pengurutan stabil.
//!
//! PENTING: Rust TIDAK mengubah huruf besar/kecil. Kotlin mengirim teks yang sudah dijadikan huruf kecil
//! (`hay` dan `key`), karena aturan huruf kecil khusus (mis. sigma akhir kata) bisa berbeda antara
//! JVM, Android (ICU), dan tabel Unicode Rust. Dengan begitu hasilnya tidak bergantung pada versi Unicode.
//! Kecocokan dijaga oleh berkas emas tests/golden/videolist.tsv yang dibuat dari kode Kotlin.

use std::cmp::Ordering;
use std::collections::HashMap;

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Entry {
    /// (nama + " " + folder) dalam huruf kecil, dihitung Kotlin. Dipakai untuk pencocokan kata.
    pub hay: String,
    /// nama dalam huruf kecil, dihitung Kotlin. Dipakai untuk mengurutkan.
    pub key: String,
    /// Folder relatif terhadap akar penyimpanan (apa adanya); kosong bila langsung di akar.
    pub folder: String,
    pub size: i64,
    pub modified: i64,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Sort {
    Newest,
    Largest,
    Name,
}

impl Sort {
    /// Kode sama dengan urutan enum VideoSort di Kotlin: 0 terbaru, 1 terbesar, 2 nama.
    pub fn from_code(code: i32) -> Option<Sort> {
        match code {
            0 => Some(Sort::Newest),
            1 => Some(Sort::Largest),
            2 => Some(Sort::Name),
            _ => None,
        }
    }
}

/// Urutan teks seperti String.compareTo di JVM: per unit UTF-16.
pub fn cmp16(a: &str, b: &str) -> Ordering {
    a.encode_utf16().cmp(b.encode_utf16())
}

/// Cari lalu urutkan. Mengembalikan indeks entri (dari [entries]) sesuai urutan tampil.
///
/// [tokens] sudah dinormalisasi oleh Kotlin (huruf kecil, tanpa kosong). Kosong = semua lolos.
/// [folder] None = semua folder; Some(f) = harus sama persis.
pub fn search(entries: &[Entry], tokens: &[String], folder: Option<&str>, sort: Sort) -> Vec<usize> {
    let mut hits: Vec<usize> = Vec::new();
    for (i, e) in entries.iter().enumerate() {
        if let Some(f) = folder {
            if e.folder != f {
                continue;
            }
        }
        if !tokens.is_empty() && !tokens.iter().all(|t| e.hay.contains(t.as_str())) {
            continue;
        }
        hits.push(i);
    }
    match sort {
        Sort::Newest => hits.sort_by(|&a, &b| {
            entries[b]
                .modified
                .cmp(&entries[a].modified)
                .then_with(|| cmp16(&entries[a].key, &entries[b].key))
        }),
        Sort::Largest => hits.sort_by(|&a, &b| {
            entries[b]
                .size
                .cmp(&entries[a].size)
                .then_with(|| cmp16(&entries[a].key, &entries[b].key))
        }),
        Sort::Name => hits.sort_by(|&a, &b| {
            cmp16(&entries[a].key, &entries[b].key).then_with(|| cmp16(&entries[a].folder, &entries[b].folder))
        }),
    }
    hits
}

/// Folder beserta jumlah video, urut: jumlah terbanyak dulu, lalu nama folder (UTF-16).
pub fn chips(folders: &[String]) -> Vec<(String, usize)> {
    let mut counts: HashMap<&str, usize> = HashMap::new();
    for f in folders {
        *counts.entry(f.as_str()).or_insert(0) += 1;
    }
    let mut v: Vec<(&str, usize)> = counts.into_iter().collect();
    v.sort_by(|a, b| b.1.cmp(&a.1).then_with(|| cmp16(a.0, b.0)));
    v.into_iter().map(|(f, c)| (f.to_string(), c)).collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    /// Pembantu tes: Kotlin yang menghitung huruf kecil di aplikasi; di tes kita memakai to_lowercase() Rust.
    fn e(name: &str, folder: &str, size: i64, modified: i64) -> Entry {
        Entry {
            hay: format!("{} {}", name, folder).to_lowercase(),
            key: name.to_lowercase(),
            folder: folder.into(),
            size,
            modified,
        }
    }

    fn toks(s: &str) -> Vec<String> {
        s.split_whitespace().map(|x| x.to_lowercase()).collect()
    }

    fn sample() -> Vec<Entry> {
        vec![
            e("liburan.mp4", "DCIM/Camera", 50_000_000, 300),
            e("test.mp4", "Download", 5_000_000, 100),
            e("rekaman kelas.mp4", "Movies/Kuliah", 900_000_000, 200),
            e("ulang tahun.mp4", "DCIM/Camera", 20_000_000, 400),
            e("akar.mp4", "", 2_000_000, 50),
        ]
    }

    fn names(entries: &[Entry], idx: &[usize]) -> Vec<String> {
        // di tes, nama dibandingkan dalam huruf kecil (key), sama dengan yang dikirim Kotlin
        idx.iter().map(|&i| entries[i].key.clone()).collect()
    }

    #[test]
    fn search_matches_name_and_folder() {
        let s = sample();
        assert_eq!(names(&s, &search(&s, &toks("TEST"), None, Sort::Newest)), vec!["test.mp4"]);
        assert_eq!(
            names(&s, &search(&s, &toks("camera"), None, Sort::Name)),
            vec!["liburan.mp4", "ulang tahun.mp4"]
        );
        assert_eq!(names(&s, &search(&s, &toks("kuliah"), None, Sort::Name)), vec!["rekaman kelas.mp4"]);
    }

    #[test]
    fn all_tokens_must_match() {
        let s = sample();
        assert_eq!(names(&s, &search(&s, &toks("camera libur"), None, Sort::Name)), vec!["liburan.mp4"]);
        assert!(search(&s, &toks("camera test"), None, Sort::Name).is_empty());
        assert_eq!(search(&s, &[], None, Sort::Name).len(), 5);
    }

    #[test]
    fn folder_filter_is_exact() {
        let s = sample();
        assert_eq!(search(&s, &[], Some("DCIM/Camera"), Sort::Name).len(), 2);
        assert_eq!(search(&s, &[], Some("DCIM"), Sort::Name).len(), 0);
        assert_eq!(names(&s, &search(&s, &[], Some(""), Sort::Name)), vec!["akar.mp4"]);
    }

    #[test]
    fn sort_orders() {
        let s = sample();
        assert_eq!(
            names(&s, &search(&s, &[], None, Sort::Newest)),
            vec!["ulang tahun.mp4", "liburan.mp4", "rekaman kelas.mp4", "test.mp4", "akar.mp4"]
        );
        assert_eq!(
            names(&s, &search(&s, &[], None, Sort::Largest)),
            vec!["rekaman kelas.mp4", "liburan.mp4", "ulang tahun.mp4", "test.mp4", "akar.mp4"]
        );
        assert_eq!(
            names(&s, &search(&s, &[], None, Sort::Name)),
            vec!["akar.mp4", "liburan.mp4", "rekaman kelas.mp4", "test.mp4", "ulang tahun.mp4"]
        );
    }

    #[test]
    fn sort_is_stable_for_full_ties() {
        let s = vec![e("a.mp4", "x", 1, 1), e("A.mp4", "x", 1, 1), e("a.mp4", "x", 1, 1)];
        // nama huruf kecil sama, ukuran dan waktu sama: urutan masuk dipertahankan
        assert_eq!(search(&s, &[], None, Sort::Newest), vec![0, 1, 2]);
        assert_eq!(search(&s, &[], None, Sort::Largest), vec![0, 1, 2]);
        assert_eq!(search(&s, &[], None, Sort::Name), vec![0, 1, 2]);
    }

    #[test]
    fn name_sort_breaks_ties_by_folder() {
        let s = vec![e("a.mp4", "zeta", 1, 1), e("a.mp4", "alfa", 1, 1)];
        assert_eq!(search(&s, &[], None, Sort::Name), vec![1, 0]);
    }

    #[test]
    fn text_order_follows_utf16_not_utf8() {
        // U+FF21 (BMP, tinggi) vs emoji U+1F3AC (pasangan surrogat D83C DFAC).
        // UTF-16: emoji (D83C) < U+FF21; UTF-8/code point: emoji (1F3AC) > U+FF21... urutan harus UTF-16.
        let s = vec![e("\u{FF21}.mp4", "", 1, 1), e("\u{1F3AC}.mp4", "", 1, 1)];
        assert_eq!(search(&s, &[], None, Sort::Name), vec![1, 0]);
        assert_eq!(cmp16("\u{1F3AC}", "\u{FF21}"), Ordering::Less);
        assert_eq!("\u{1F3AC}".cmp("\u{FF21}"), Ordering::Greater); // bukti bedanya dengan urutan byte
    }

    #[test]
    fn lowercase_unicode_matching() {
        let s = vec![e("\u{C9}clair.mp4", "Rekaman", 1, 1)];
        assert_eq!(search(&s, &toks("\u{E9}clair"), None, Sort::Name), vec![0]);
        // Kotlin mengirim token huruf kecil; token huruf besar tidak dinormalisasi lagi di Rust
        assert_eq!(search(&s, &["REKAMAN".to_string()], None, Sort::Name).len(), 0);
        assert_eq!(search(&s, &["rekaman".to_string()], None, Sort::Name), vec![0]);
    }

    #[test]
    fn chips_count_and_order() {
        let f: Vec<String> = ["DCIM/Camera", "Download", "Movies/Kuliah", "DCIM/Camera", ""]
            .iter()
            .map(|x| x.to_string())
            .collect();
        let c = chips(&f);
        assert_eq!(c[0], ("DCIM/Camera".to_string(), 2));
        assert_eq!(
            c[1..].iter().map(|x| x.0.as_str()).collect::<Vec<_>>(),
            vec!["", "Download", "Movies/Kuliah"]
        );
        assert!(chips(&[]).is_empty());
    }

    /// Generator pseudo-acak sederhana (tanpa crate tambahan).
    struct Lcg(u64);
    impl Lcg {
        fn next(&mut self) -> u64 {
            self.0 = self.0.wrapping_mul(6364136223846793005).wrapping_add(1442695040888963407);
            self.0 >> 33
        }
    }

    #[test]
    fn property_results_are_a_sorted_subset_without_duplicates() {
        let mut g = Lcg(42);
        let words = ["liburan", "Kelas", "ULANG", "tahun", "test", "\u{E9}clair", "\u{1F3AC}film", "a", "B"];
        let folders = ["", "DCIM/Camera", "Download", "Movies/Kuliah", "Pictures"];
        let mut entries = Vec::new();
        for _ in 0..300 {
            let n = format!("{}{}.mp4", words[(g.next() % 9) as usize], words[(g.next() % 9) as usize]);
            entries.push(e(&n, folders[(g.next() % 5) as usize], (g.next() % 1000) as i64, (g.next() % 50) as i64));
        }
        for sort in [Sort::Newest, Sort::Largest, Sort::Name] {
            for q in ["", "a", "kelas", "film \u{E9}clair", "zzz"] {
                let r = search(&entries, &toks(q), None, sort);
                let mut seen = std::collections::HashSet::new();
                for &i in &r {
                    assert!(i < entries.len());
                    assert!(seen.insert(i), "indeks ganda");
                }
                for w in r.windows(2) {
                    let (a, b) = (&entries[w[0]], &entries[w[1]]);
                    let ok = match sort {
                        Sort::Newest => a.modified >= b.modified,
                        Sort::Largest => a.size >= b.size,
                        Sort::Name => cmp16(&a.key, &b.key) != Ordering::Greater,
                    };
                    assert!(ok, "urutan salah pada {:?} lalu {:?}", a, b);
                }
            }
        }
    }

    #[test]
    fn weird_input_does_not_panic() {
        let s = vec![e("", "", 0, 0), e("\u{0}\u{FFFD}", "\n", -1, i64::MIN), e("x", "y", i64::MAX, i64::MAX)];
        for sort in [Sort::Newest, Sort::Largest, Sort::Name] {
            assert_eq!(search(&s, &toks("\u{0}"), None, sort).len(), 1);
            assert_eq!(search(&s, &[], None, sort).len(), 3);
        }
        assert_eq!(chips(&[]).len(), 0);
        assert!(Sort::from_code(3).is_none());
        assert!(Sort::from_code(-1).is_none());
    }
}

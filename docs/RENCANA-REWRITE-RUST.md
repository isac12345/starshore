# Laporan Rencana Perombakan Starshore ke Rust

Tanggal: 2026-12-08
Repo: isac12345/starshore
Status: rencana. Belum ada perubahan kode dan belum ada build.

## 1. Ringkasan keputusan

- Bahasa: hybrid. Kotlin untuk UI, service, Media3, Shizuku, dan aksi hapus. Rust untuk scan file, hash, deteksi duplikat, aturan sampah, dan analisis penyimpanan.
- Alasan: kompresi video memakai Media3 Transformer yang memanggil hardware encoder lewat API Android. Shizuku juga API Java. Keduanya tidak bisa diganti Rust tanpa kehilangan hardware encoding atau menulis ulang binder sendiri.
- Rust dipakai di tempat yang memang untung: menjelajah puluhan ribu file, hashing paralel, pengelompokan duplikat, dan aturan sampah yang bisa diuji.
- UI tetap Android View. Tanpa Compose, supaya ukuran tetap kecil dan start tetap cepat.
- minSdk 24, targetSdk 35.
- ABI pertama: arm64-v8a. armeabi-v7a menyusul hanya kalau masih ada pengguna.
- Anggaran APK: di bawah 3 MB. APK sekarang 778 KB, jadi kenaikan 1-2 MB dari .so masih wajar.
- Tidak ada internet, tidak ada iklan, tidak ada analytics. Itu dipertahankan.

## 2. Audit kondisi sekarang

Fakta dari repo:

- 5 file Kotlin, total 2.371 baris: MainActivity 1.294, Compressor 448, Cleaner 300, Compare 259, Sh 70.
- APK rilis v1.0.0 berukuran 797.017 byte (778 KB).
- minSdk 24, compileSdk 34, targetSdk 34, versionName 1.0.0.
- UI disusun manual dengan LinearLayout dan GradientDrawable. Tanpa XML layout, tanpa Compose.
- Scan dan hapus berjalan di single-thread executor, bukan di main thread. Ini sudah benar.
- Duplikat: filter ukuran minimal 10 KB, hash cepat 64 KB pertama dengan MD5, lalu hash penuh MD5. File terkecil dan paling tua dipertahankan.
- Kompresi: Media3 Transformer, DefaultEncoderFactory, efek Presentation dan FrameDropEffect, foreground service dan notifikasi progres.
- Ada cek encoder HEVC hardware. Kalau tidak ada, HEVC tidak dipakai. Ini mencegah encoding software yang lambat.
- Cache dalam app lain: Shizuku lewat refleksi newProcess, atau root lewat su.
- Izin: MANAGE_EXTERNAL_STORAGE, QUERY_ALL_PACKAGES, izin Shizuku, foreground service data sync, wake lock.
- Tanpa unit test dan tanpa instrumented test.
- CI sudah build APK dan punya guard secret keystore saat tag v.

Masalah yang terlihat:

1. Hapus bersifat permanen. Tidak ada trash dan tidak ada undo. Untuk aplikasi pembersih, ini risiko kepercayaan paling besar.
2. Duplikat hanya dibandingkan lewat MD5. Peluang tabrakan kecil, tetapi karena aksinya menghapus, kandidat akhir tetap harus dicek byte per byte.
3. Kebijakan simpan file paling tua sering mengejutkan. Banyak orang ingin foto resolusi terbaik atau file terbaru yang disimpan.
4. MainActivity 1.294 baris mencampur empat tab, dialog, dan logika. Susah diuji dan susah diubah.
5. Tidak ada tes sama sekali. Aturan sampah dan pemilihan file yang dihapus belum punya jaring pengaman.
6. Shizuku.newProcess dipanggil lewat refleksi. Ini bisa patah saat Shizuku berubah versi dan gagal tanpa pesan yang jelas.
7. requestLegacyExternalStorage hanya berlaku sampai Android 10. Di Android 11 ke atas baris ini diabaikan. Tidak berbahaya, tetapi menyesatkan.
8. targetSdk 34. Android 15 menuntut edge-to-edge, jadi target 35 akan mengubah inset dan tampilan.
9. Compare memutar dua MediaPlayer bersamaan. Sinkronisasi bisa melenceng pada video variabel frame rate. Perlu diuji, belum tentu bug.
10. MANAGE_EXTERNAL_STORAGE dan QUERY_ALL_PACKAGES sangat dibatasi Google Play. Untuk distribusi GitHub tidak masalah, untuk Play bermasalah.

## 3. Tanya jawab dan keputusan

T: Kenapa tidak full Rust?
J: UI Android, InputMethodService tidak dipakai di sini, tetapi Activity, foreground service, Media3, dan Shizuku semuanya API Java/Kotlin. Full Rust berarti menulis ulang jembatan binder dan media sendiri. Itu menambah risiko jauh lebih besar daripada manfaatnya.

T: Apakah Rust benar-benar membuat scan jauh lebih cepat?
J: Tidak sepuluh kali. Scan didominasi baca metadata dan disk. Rust menang di jelajah paralel, hashing paralel, dan alokasi yang lebih sedikit. Perkiraan realistis: 1,5 sampai 3 kali lebih cepat pada folder besar, tergantung storage. Klaim berlebihan tidak dipakai.

T: Kenapa kompresi video tidak ditulis di Rust?
J: Media3 sudah memakai hardware encoder. Menulis ulang di Rust berarti memanggil AMediaCodec dan AMediaMuxer lewat NDK, lalu mengurus rotasi, audio, edits, dan fallback sendiri. Itu proyek besar dengan hasil yang sama. Jalur yang benar: pertahankan Media3, perbaiki antrean dan estimasinya.

T: Apakah izinnya aman?
J: Selama rilis lewat GitHub, ya. Aplikasi memang butuh akses penuh untuk membersihkan folder aplikasi lain. Untuk Play Store, izin ini hampir pasti ditolak kecuali ada alasan inti yang kuat. Keputusan distribusi harus diambil sebelum rilis.

T: UI perlu dirombak?
J: Perlu dipecah, bukan diganti teknologi. Empat tab dipisah ke kelas sendiri. Tetap View dan LinearLayout. Compose akan menambah 2-3 MB dan memperlambat start, tidak sepadan untuk aplikasi utilitas.

T: Fitur apa yang bikin orang mau pakai?
J: Lihat bagian 5. Yang paling kuat: trash dengan undo, alasan jelas kenapa file dianggap sampah, preview sebelum hapus, dan peta penyimpanan.

T: Laporan ditaruh di mana?
J: File ini, di repo starshore.

## 4. Arsitektur hybrid

Bagian Kotlin:

- MainActivity dan empat tab: Bersihkan, Kompres, Analisis, Pengaturan.
- Izin storage, Shizuku, dan root.
- Aksi hapus, pindah ke trash, dan restore. Semua operasi destruktif lewat satu lapisan yang bisa diaudit.
- Media3 Transformer, foreground service, notifikasi progres, cancel.
- Compare sebelum-sesudah.
- Preferensi.
- Jembatan JNI ke Rust.

Bagian Rust:

- Jelajah file paralel dengan walkdir dan rayon.
- Baca metadata: ukuran, waktu ubah, ekstensi, kedalaman folder.
- Hash cepat xxh3 128-bit untuk 64 KB pertama, lalu hash penuh untuk kandidat.
- Verifikasi byte per byte sebelum sebuah file boleh masuk daftar hapus duplikat.
- Pengelompokan duplikat dan pemilihan file yang disimpan.
- Aturan sampah: pola path, ekstensi, umur file, folder kosong, APK sisa, cache.
- Analisis: total per folder, file terbesar, distribusi ekstensi.
- Mengembalikan rencana aksi. Rust tidak menghapus apa pun.

Batas API, tiga panggilan saja:

- scan_index(roots, rules_json) -> daftar file dan temuan.
- dup_groups(records_json) -> grup duplikat dan rekomendasi simpan.
- analyze(records_json) -> agregat folder dan file besar.

Aturan integrasi:

- Satu panggilan JNI per operasi, bukan per file dan bukan per frame.
- Data lewat JSON dengan serde. Satu scan 50 ribu file menghasilkan beberapa MB; ini masih wajar untuk satu kali panggilan. Kalau ternyata berat, baru ganti ke format biner.
- Di sisi Rust, jangan pakai panic=abort. Library yang dimuat ke proses aplikasi harus panic=unwind dan setiap fungsi FFI dibungkus catch_unwind. Panic harus kembali sebagai kode error, bukan mematikan aplikasi.
- Tanpa unwrap di jalur FFI.
- Build dengan cargo-ndk di GitHub Actions. Tanpa build di HP.
- opt-level=3, LTO, strip. Ukuran diukur tiap rilis.
- .so harus selaras 16 KB untuk Android 15.
- Fallback: kalau library Rust gagal dimuat, scan memakai jalur Kotlin lama dan aplikasi tetap hidup.

## 5. Fitur pembeda

Posisi produk: pembersih yang bisa dipercaya, kecil, dan tanpa internet. Bukan yang paling banyak fiturnya.

P0, wajib untuk versi pertama:

1. Trash dengan undo.
   - Hapus memindahkan file ke folder trash aplikasi di volume yang sama, jadi rename dan cepat.
   - Masa simpan 7 hari, lalu dibersihkan otomatis.
   - Daftar trash dengan restore per item atau semua.
   - Kalau ruang menipis, tawarkan kosongkan trash, jangan hapus diam-diam.
   - Ini fitur yang paling menambah kepercayaan.

2. Alasan dan preview sebelum hapus.
   - Tiap item menjelaskan kenapa dianggap sampah: aturan, umur, lokasi.
   - Preview gambar dan video sebelum dicentang.
   - Buka lokasi file.
   - Ringkasan: berapa file, berapa MB, apa yang akan hilang.

3. Duplikat yang aman dan bisa dipilih.
   - Verifikasi byte per byte sebelum masuk daftar hapus.
   - Rekomendasi simpan: resolusi terbaik, lalu file terbaru, lalu path terpendek.
   - Pengguna bisa mengganti file yang disimpan per grup.
   - Preview per grup.

4. Peta penyimpanan.
   - Treemap folder dan file terbesar.
   - Ketuk untuk masuk folder dan pilih item.
   - Perhitungan dari Rust, tampilan dari Kotlin.

5. Kompres video yang bisa diperkirakan.
   - Estimasi ukuran hasil sebelum mulai.
   - Antrean beberapa video, progres per item, cancel per item.
   - Hasil yang tidak lebih kecil otomatis dibuang, original dipertahankan.
   - Tombol hapus original hanya muncul setelah hasil diverifikasi.

6. Shizuku dan root yang jujur.
   - Status jelas: belum terpasang, belum diizinkan, siap, atau gagal.
   - Kalau refleksi Shizuku patah, tampilkan pesan versi yang didukung, bukan diam.
   - Tanpa Shizuku atau root, aplikasi tetap berguna untuk storage biasa.

7. Pembersihan yang bisa dijadwalkan, opt-in.
   - Scan mingguan saat charger dan layar mati, lewat WorkManager.
   - Hanya memberi notifikasi temuan. Tidak menghapus otomatis.
   - Bisa dimatikan.

P1, setelah v1 stabil:

- Aturan kustom: folder yang selalu dilewati, ekstensi yang selalu dianggap sampah.
- Ekspor laporan pembersihan ke teks atau CSV.
- Deteksi aplikasi yang sudah dicopot dan sisa foldernya, dengan penjelasan.
- Pembersihan cache per aplikasi dengan daftar ukuran.
- Widget atau shortcut cepat.

P2, jangan dulu:

- Cloud, akun, sinkronisasi.
- AI atau klasifikasi foto.
- Pembersih RAM. Itu mitos dan merusak.
- Toko tema.
- Game booster atau fitur di luar pembersihan.

## 6. Aturan scan dan keamanan

- Akar yang diizinkan tetap seperti sekarang: /sdcard, /storage/emulated/0, path hasil resolve Environment, /data/data, /data/user_de.
- Tolak symlink. Bandingkan canonical path dengan absolute path.
- Jangan pernah menghapus di luar akar yang diizinkan, termasuk lewat path relatif yang aneh.
- Duplikat: ukuran sama, hash cepat sama, hash penuh sama, lalu byte per byte sama. Empat lapis sebelum boleh menghapus.
- File yang sedang dipakai atau gagal dibaca dilewati, bukan dipaksa.
- Semua aksi destruktif lewat satu kelas Kotlin, dengan log lokal berisi path dan hasil. Log tidak berisi isi file.
- Trash memakai rename di volume yang sama. Kalau rename gagal karena beda volume, salin lalu verifikasi ukuran dan hash sebelum hapus asli.
- Sebelum menghapus, cek ruang dan cek file masih ada. Jangan percaya daftar lama setelah pengguna memindahkan file.
- Batalkan operasi dengan aman: file yang sudah dipindah tetap di trash, sisanya tidak disentuh.

## 7. UI dan desain

- Empat tab bawah: Bersihkan, Kompres, Analisis, Pengaturan. Aksi utama di bawah, jangkauan satu tangan.
- Pecah MainActivity menjadi CleanTab, CompressTab, AnalyzeTab, SettingsTab, plus satu kelas builder tampilan bersama.
- Tetap View. Tanpa Compose, tanpa library UI baru.
- Tema: Terang, Gelap, AMOLED, ikut mode sistem. Satu aksen netral.
- Tanpa gradasi, blur, kaca, atau neon. Radius 8dp. Target sentuh minimal 48dp.
- Kontras teks minimal 4.5:1.
- Angka besar ditampilkan jelas: "1,2 GB bisa dibersihkan", bukan deretan angka kecil.
- Dialog konfirmasi menyebut jumlah file dan ukuran, bukan hanya "Yakin?".
- Edge-to-edge untuk Android 15, dengan inset yang dihitung dari ukuran window.
- Rotasi: layout dua kolom di landscape untuk Analisis, daftar tetap satu kolom.

## 8. Privasi dan izin

- Tetap tanpa izin INTERNET.
- allowBackup false.
- Tanpa analytics, tanpa crash reporter yang mengirim data.
- MANAGE_EXTERNAL_STORAGE dipertahankan untuk rilis GitHub. Kalau suatu hari masuk Play, perlu mode SAF terpisah dan fitur dibatasi. Itu keputusan produk, bukan keputusan teknis.
- QUERY_ALL_PACKAGES hanya untuk mendeteksi sisa aplikasi yang sudah dicopot. Jelaskan di README.
- Shizuku opsional. Root opsional. Tanpa keduanya aplikasi tetap jalan.
- Trash berada di storage aplikasi. File di trash tetap memakai ruang sampai dihapus atau kedaluwarsa. Tampilkan angka itu di Pengaturan.
- Tidak ada log isi file, nama foto, atau teks lain yang sensitif di luar path.

## 9. Performa dan ukuran

Target v1:

- Scan 20 ribu file di storage internal: di bawah 4 detik (hangat), di bawah 10 detik (dingin).
- Hashing: di atas 400 MB/s untuk file yang sudah di cache, pada perangkat menengah.
- UI tetap 60 fps saat scan berjalan. Scan tidak boleh di main thread.
- Memori di bawah 120 MB saat kompresi dan scan bersamaan.
- Start cold di bawah 300 ms.
- APK di bawah 3 MB untuk arm64.
- Tidak ada alokasi baru di jalur draw yang berat.

Cara:

- Parallel walk dengan rayon, batasi thread agar tidak menghabiskan baterai.
- Hash hanya kandidat dengan ukuran sama. Jangan hash semua file.
- Quick hash 64 KB dulu, hash penuh hanya untuk yang lolos.
- Streaming, jangan membaca file utuh ke memori.
- Baseline profile untuk start dan scan.
- Ukur dengan Macrobenchmark dan log internal.
- Ukur ukuran .so per rilis di CI.

## 10. Tes dan CI

Unit test JVM:

- Aturan sampah: path, ekstensi, umur, folder kosong, APK sisa.
- Pemilihan file yang disimpan pada grup duplikat.
- Path safety: symlink, path di luar akar, path relatif.
- Pemetaan trash dan restore.
- Format ukuran dan estimasi kompresi.

Instrumented test:

- Hapus lalu restore dari trash.
- Scan saat izin belum diberikan.
- Rotasi dan edge-to-edge.
- Service kompresi saat layar mati dan saat cancel.
- Tanpa Shizuku, dengan Shizuku siap, dan saat refleksi gagal.
- Migrasi preferensi lama.

Rust:

- cargo test untuk aturan, hash, dan pengelompokan.
- clippy dan fmt.
- Tes properti: path acak tidak boleh lolos dari akar.
- Cross-compile arm64 di CI.

CI:

- Build Rust lalu assemble APK.
- Unit test dan instrumented test di emulator.
- Screenshot test 3 tema x 2 orientasi untuk tab utama.
- Cek ukuran APK terhadap anggaran.
- Cek alignment 16 KB.
- Guard secret keystore yang sudah ada dipertahankan.
- Matriks perangkat atau emulator: API 24, 29, 33, 35.

## 11. Rencana fase

Fase 0, keputusan dan desain:

- Bekukan scope v1.
- Putuskan distribusi: GitHub saja atau Play.
- Finalkan aturan trash dan masa simpan.
- Finalkan token warna dan layout empat tab.
- Kriteria lulus: dokumen ini disetujui.

Fase 1, keamanan dan UI:

- Pecah MainActivity.
- Trash dan restore.
- Preview dan alasan sampah.
- Perbaikan izin dan targetSdk 35.
- Kriteria lulus: hapus dan restore lolos tes manual di 3 perangkat.

Fase 2, inti Rust:

- Scan paralel, hash, duplikat, analisis.
- JNI, fallback Kotlin, build CI.
- Kriteria lulus: hasil sama dengan versi lama pada folder uji, lebih cepat, tanpa crash.

Fase 3, fitur:

- Peta penyimpanan.
- Antrean kompresi dan estimasi.
- Jadwal scan opt-in.
- Tema dan edge-to-edge.
- Kriteria lulus: screenshot test dan benchmark lolos.

Fase 4, rilis:

- Uji perangkat, ukuran, dan baterai.
- Migrasi preferensi.
- Rilis dengan keystore yang sama.
- Kriteria lulus: APK di bawah 3 MB, tanpa crash, trash dan restore terbukti.

## 12. Risiko

- JNI panic bisa mematikan proses. Wajib catch_unwind dan fallback Kotlin.
- .so menambah ukuran 1-2 MB. Diukur sejak fase 2, bukan saat rilis.
- Shizuku lewat refleksi bisa patah. Perlu deteksi versi dan pesan yang jelas.
- MANAGE_EXTERNAL_STORAGE menutup pintu Play Store. Keputusan distribusi harus awal.
- Salah hapus adalah risiko terbesar. Trash, verifikasi byte, dan konfirmasi wajib.
- Media3 bisa berubah API antar versi. Kunci versi dan uji kompresi tiap update.
- Perangkat dengan storage lambat membuat scan terasa lama. Batasi thread dan tampilkan progres.
- File di trash memakai ruang. Pengguna harus bisa melihat dan mengosongkannya.
- Migrasi preferensi lama bisa hilang. Baca SharedPreferences "s" dan petakan.
- Update harus memakai keystore yang sama supaya bisa menimpa instalasi lama.

## 13. Pertanyaan terbuka

- Distribusi GitHub saja, atau perlu jalur Play dengan SAF?
- Trash 7 hari atau 30 hari?
- Perlu armeabi-v7a atau arm64 saja?
- Jadwal scan otomatis masuk v1 atau nanti?
- Perlu fitur root lebih dalam, atau Shizuku sudah cukup?
- Perlu mode bahasa Inggris, atau Indonesia saja?

## 14. Definisi selesai v1

- Scan, duplikat, dan analisis berjalan dari inti Rust, dengan fallback Kotlin.
- Trash dan restore terbukti, termasuk pembersihan otomatis.
- Duplikat diverifikasi byte per byte sebelum dihapus.
- Empat tab rapi di portrait dan landscape, termasuk edge-to-edge.
- Tiga tema lolos pemeriksaan kontras.
- Kompresi memakai hardware encoder, dengan estimasi dan antrean.
- Unit test, instrumented test, dan screenshot test lolos.
- APK di bawah 3 MB, alignment 16 KB.
- Tanpa crash di 3 perangkat.
- README dan RELEASE_NOTES diperbarui.

## 15. Catatan urutan kerja

Rencana awal pengguna: keyboard dulu, starshore setelahnya. Dokumen ini disiapkan sekarang supaya keputusan dan scope sudah matang. Eksekusi tetap mengikuti urutan itu, kecuali ada perubahan dari pengguna.

# Laporan Rencana Produk dan Rewrite Rust Starshore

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
- Anggaran APK: di bawah 8 MB. Ukuran bukan prioritas utama; yang penting start cepat dan tidak jank. Compose tetap tidak dipakai.
- Prinsip produk: pemandu untuk orang awam, bukan kotak alat teknisi. Satu tombol aman, bisa dibatalkan, dan menjelaskan alasannya.
- Tidak ada internet, tidak ada iklan, tidak ada analytics. Itu dipertahankan.

## 1a. Diagnosis: kenapa terasa kurang

Masalah utamanya bukan jumlah fitur. Starshore sekarang terasa seperti kotak alat
teknisi: tiga tab, daftar checkbox, istilah teknis, dan keputusan diserahkan ke
pengguna. Orang awam tidak tahu apa itu cache, duplikat, atau APK sisa. Mereka
takut salah hapus. Yang mereka butuhkan adalah pemandu yang berkata:

"Ini yang bisa dibersihkan. Ini aman. Tekan satu tombol. Kalau salah, bisa
dibatalkan."

Yang belum ada dan paling terasa:

1. Beranda yang menjawab satu pertanyaan: berapa yang bisa dibersihkan.
   Sekarang pengguna mendarat di daftar, bukan di ringkasan.
2. Satu tombol "Bersihkan aman" yang hanya memilih item aman. Sekarang semuanya
   checkbox manual.
3. Cache per aplikasi dengan ikon dan ukuran. Ini fitur yang paling instan
   terasa oleh orang awam: WhatsApp 1,2 GB, TikTok 800 MB, Chrome 300 MB.
4. Kategori yang dimengerti: cache, sisa aplikasi, screenshot, video besar,
   file kembar, download lama, folder kosong. Bukan istilah "junk".
5. Alasan dan preview sebelum menghapus, bukan path file mentah.
6. Undo atau trash. Sekarang hapus langsung permanen.
7. Momen hasil yang memuaskan: ruang bertambah, angka turun, ada animasi halus.
8. UI yang ramah: tema terang, teks besar, istilah sederhana, target sentuh
   lebar, dan alur onboarding untuk izin.

Detail teknis yang memperburuk:

- Hanya tema gelap dengan aksen biru neon. Tidak mengikuti mode sistem.
- Banyak teks 13sp dan istilah seperti codec, bitrate, HEVC, Shizuku, log sistem.
- Daftar memakai ScrollView dan LinearLayout, bukan RecyclerView. Ribuan file
  akan berat dan tersendat.
- Tidak ada animasi, skeleton, empty state, atau umpan balik haptic.
- Tidak ada layar hasil setelah membersihkan.
- Tidak ada akses cepat ke cache aplikasi lain, padahal itu sumber sampah
  terbesar di HP orang awam.
- Tidak ada penanda risiko. File aman dan file berharga ditampilkan sama.

Kesimpulan: yang kurang bukan satu fitur ajaib. Yang kurang adalah lapisan
pemandu, kepercayaan, dan kepuasan setelah membersihkan. Fitur teknisnya sudah
cukup; cara orang memakainya yang belum dirancang.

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

Fakta UI dari kode:

- Hanya tema gelap: latar #060A1C, panel #0E1A42, aksen #5B8CFF.
- Teks utama 15sp, label 13sp, keterangan 12sp.
- Tiga tab: Bersihkan, Kompres, Analisis. Pengaturan ada di dalamnya.
- Daftar dibangun dengan ScrollView dan LinearLayout, bukan RecyclerView.
- Tidak ada animasi selain stateListAnimator yang dimatikan.
- Tidak ada perhitungan ruang bebas nyata dengan StatFs.
- Tidak ada daftar cache per aplikasi dengan ikon.
- Tidak ada onboarding, empty state, skeleton, atau layar hasil.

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
J: Perlu dipecah, bukan diganti teknologi. Empat tujuan dipisah ke layar sendiri. Tetap View dan XML. Compose akan menambah 2-3 MB dan memperlambat start, tidak sepadan untuk aplikasi utilitas.

T: Fitur apa yang bikin orang mau pakai?
J: Lihat bagian 5. Yang paling kuat: trash dengan undo, alasan jelas kenapa file dianggap sampah, preview sebelum hapus, dan peta penyimpanan.

T: Laporan ditaruh di mana?
J: File ini, di repo starshore.

## 4. Arsitektur hybrid

Bagian Kotlin:

- MainActivity dan empat tujuan: Beranda, Kompres, Penyimpanan, Pengaturan.
- Izin storage, Shizuku, dan root.
- Aksi hapus, pindah ke trash, dan restore. Semua operasi destruktif lewat satu lapisan yang bisa diaudit.
- Media3 Transformer, foreground service, notifikasi progres, cancel.
- Compare sebelum-sesudah.
- Preferensi.
- Jembatan JNI ke Rust.

Lapisan UI dan arsitektur:

- RecyclerView dan DiffUtil untuk semua daftar. Bukan ScrollView berisi
  LinearLayout.
- Material Components untuk bottom sheet, snackbar, chip, tombol, dan dialog.
  Tanpa Compose, supaya start tetap cepat dan ukuran tetap wajar.
- Coil untuk thumbnail dengan downsampling dan cache. Jangan decode gambar
  ukuran penuh di main thread.
- ViewModel dan coroutines/Flow. Repository memisahkan scan, trash, kompresi,
  dan izin.
- WorkManager untuk scan terjadwal. Foreground service tetap dipakai untuk
  kompresi.
- ViewBinding dan XML layout, dipecah per layar. MainActivity tidak lagi 1.294
  baris.
- Navigasi: satu Activity, empat tujuan bawah, plus layar detail dan trash.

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

## 5. Fitur dan alur produk

Posisi produk: pembersih yang bisa dipercaya untuk orang awam. Kecil, tanpa
internet, satu tombol aman, dan selalu bisa dibatalkan.

### 5.1 Beranda

Beranda harus menjawab satu pertanyaan dalam dua detik: berapa yang bisa
dibersihkan.

- Ring penyimpanan: terpakai, bebas, total. Angka nyata dari StatFs, bukan
  perkiraan.
- Angka utama besar: "2,4 GB bisa dibersihkan".
- Kartu saran, masing-masing dengan ikon, ukuran, jumlah file, satu kalimat
  alasan, dan label risiko.
- Kartu yang tampil: Cache aplikasi, Media WhatsApp, Screenshot, Video besar,
  File kembar, Sisa aplikasi, Download lama, Folder kosong.
- Tombol utama "Bersihkan aman", hanya memilih item hijau.
- Tombol kedua "Periksa dulu", membuka daftar lengkap dengan checkbox.
- Waktu scan terakhir dan tombol scan ulang.
- Setelah bersih: layar hasil, ring turun, rincian, dan tombol "Urungkan".

### 5.2 Kategori yang dimengerti orang

| Kategori | Isi | Risiko |
|---|---|---|
| Cache aplikasi | File sementara yang dibuat aplikasi | Hijau, aman |
| Sampah sistem | Temp, log, thumbnail, file 0 byte | Hijau, aman |
| Folder kosong | Folder tanpa isi | Hijau, aman |
| APK sisa | APK dan XAPK yang sudah terpasang | Hijau, aman |
| Sisa aplikasi | Folder aplikasi yang sudah dicopot | Kuning, periksa |
| Screenshot | Screenshot dan rekaman layar | Kuning, periksa |
| Download lama | File di Download yang lama atau besar | Kuning, periksa |
| Media WhatsApp | Gambar, video, audio, dokumen | Kuning, periksa |
| Video besar | Video di atas 100 MB | Kuning, periksa |
| File kembar | Dua file atau lebih dengan isi sama | Kuning, periksa |
| DCIM dan dokumen | Foto kamera, dokumen pribadi | Merah, jangan otomatis |

Aturan warna:

- Hijau: boleh masuk "Bersihkan aman".
- Kuning: tidak pernah otomatis. Harus dicentang atau dikonfirmasi.
- Merah: tidak pernah masuk daftar hapus. Hanya bisa dibuka lokasinya.

### 5.3 Cache per aplikasi

Ini fitur yang paling instan terasa oleh orang awam.

- Baca ukuran cache, data, dan APK per aplikasi lewat StorageStatsManager
  dengan izin PACKAGE_USAGE_STATS. Android 8 ke atas.
- Daftar aplikasi dengan ikon asli, nama, ukuran cache, dan total. Urutkan dari
  yang terbesar.
- Aksi:
  - Dengan Shizuku atau root: bersihkan cache per aplikasi.
  - Tanpa Shizuku: tombol "Buka pengaturan aplikasi" dan panduan satu tap.
- Jangan pernah menghapus data aplikasi. Hanya cache.
- Jelaskan izin Usage Access dengan gambar, bukan teks teknis.
- Android 7: sembunyikan fitur ini atau tampilkan perkiraan dari folder cache.

### 5.4 Media WhatsApp dan Telegram

- WhatsApp: gambar, video, audio, voice note, dan dokumen. Pisahkan terkirim
  dan diterima.
- Telegram: media dan cache. Cache di Android/data butuh Shizuku.
- Tampilan grid dengan thumbnail, ukuran, dan tanggal. Urutkan terbesar atau
  terlama.
- Semua kategori kuning. Tidak pernah masuk "Bersihkan aman".
- Peringatan jelas: media yang dihapus tidak kembali dari chat.

### 5.5 Trash dan undo

- Hapus memindahkan file ke folder trash aplikasi di volume yang sama, jadi
  rename dan cepat.
- Masa simpan 7 hari, lalu dibersihkan otomatis.
- Daftar trash dengan restore per item atau semua.
- Kalau ruang menipis, tawarkan kosongkan trash. Jangan hapus diam-diam.
- Tampilkan berapa ruang yang masih dipakai trash.

### 5.6 Duplikat

- Verifikasi byte per byte sebelum masuk daftar hapus. Bukan hanya hash.
- Rekomendasi simpan: resolusi terbaik, lalu file terbaru, lalu path terpendek.
- Pengguna bisa mengganti file yang disimpan per grup.
- Grid thumbnail per grup, bukan daftar path.
- Untuk foto, tampilkan dimensi dan tanggal.

### 5.7 Kompres video

- Pilih video, lalu tiga pilihan sederhana:
  - Hemat ruang: hasil paling kecil.
  - Seimbang: default.
  - Kualitas tinggi: hasil paling jernih.
- Estimasi ukuran hasil sebelum mulai, plus "hemat 1,2 GB".
- Pengaturan lanjutan (codec, bitrate, resolusi, fps) disembunyikan di balik
  "Lanjutan".
- Antrean beberapa video, progres per item, cancel per item.
- Hasil yang tidak lebih kecil otomatis dibuang. Original dipertahankan.
- Tombol hapus original hanya muncul setelah hasil diverifikasi.
- Jangan mulai kompresi kalau baterai di bawah 20 persen dan tidak sedang
  diisi.

### 5.8 Analisis penyimpanan

- Bar kategori: Aplikasi, Foto, Video, Audio, Dokumen, Lainnya.
- File terbesar dengan thumbnail, ukuran, dan tanggal.
- Daftar aplikasi dengan ukuran total.
- Pencarian dan urutan: terbesar, terbaru, terlama.
- Treemap hanya di mode lanjutan. Orang awam tidak perlu treemap.

### 5.9 Onboarding dan izin

- Tiga layar:
  1. "Bersihkan tanpa takut" - ada trash dan undo.
  2. "Privat" - tanpa internet, tanpa iklan.
  3. "Satu tombol" - aman, bisa diperiksa dulu.
- Panduan izin MANAGE_EXTERNAL_STORAGE dengan gambar layar Android, bukan teks
  panjang.
- Panduan Usage Access untuk fitur cache per aplikasi.
- Tombol "Lewati dulu" supaya aplikasi tetap bisa dibuka.

### 5.10 Notifikasi ruang menipis

- Opt-in. Default mati.
- Kirim saat ruang tersisa di bawah 10 persen.
- Isi: "Penyimpanan tinggal 8 persen. Ada 1,8 GB sampah."
- Tap membuka Beranda. Tidak pernah menghapus otomatis.

### 5.11 Fitur P1

- Kecilkan foto: batch, preview, kualitas, simpan original, jaga EXIF.
- Scan terjadwal saat charger dan layar mati. Hanya notifikasi.
- Pencarian dan filter di semua daftar.
- Kartu hasil yang bisa dibagikan sebagai gambar.
- Widget atau shortcut "Bersihkan aman".
- Aturan kustom: folder yang selalu dilewati.
- Ekspor laporan pembersihan ke teks atau CSV.
- Deteksi aplikasi yang sudah dicopot, dengan nama dan ikon aplikasi.

### 5.12 Yang sengaja tidak ada

- Pembersih RAM. Itu mitos dan merusak.
- Hapus otomatis tanpa konfirmasi.
- Angka "boost" palsu.
- Cloud, akun, sinkronisasi.
- AI atau klasifikasi foto.
- Toko tema.
- Game booster.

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

### 7.1 Struktur layar

Navigasi bawah, empat tujuan:

1. Beranda: ring penyimpanan, angka bisa dibersihkan, kartu saran, tombol aman.
2. Kompres: daftar video dan antrean.
3. Penyimpanan: kategori, file terbesar, daftar aplikasi, pencarian.
4. Pengaturan: tema, trash, perlindungan folder, izin, jadwal, tentang.

Layar tambahan:

- Detail kategori: daftar item dengan thumbnail, alasan, dan checkbox.
- Hasil pembersihan: angka turun, rincian, tombol Urungkan.
- Trash: restore dan hapus permanen.
- Cache per aplikasi: ikon, ukuran, aksi.
- Media WhatsApp: grid dan filter.
- Grup duplikat: pilih file yang disimpan.
- Wizard kompres: tiga pilihan, estimasi, lanjutan.
- Onboarding: tiga layar dan panduan izin.

### 7.2 Sketsa Beranda

```
+--------------------------------------+
| Penyimpanan                  92%     |
|                                      |
|            ( 2,4 GB )                |
|          bisa dibersihkan            |
|                                      |
|  [ Bersihkan aman ]   [ Periksa ]    |
|                                      |
|  Cache aplikasi            820 MB  > |
|  Media WhatsApp            1,1 GB  > |
|  Screenshot                140 MB  > |
|  Video besar               380 MB  > |
|  File kembar                92 MB  > |
|                                      |
|  Scan terakhir 2 menit lalu    Ulang |
+--------------------------------------+
```

Aturan tampilan:

- Angka utama minimal 40sp. Satu angka, bukan tabel angka.
- Kartu saran maksimal enam di Beranda. Sisanya di Penyimpanan.
- Tiap kartu punya ikon, ukuran, satu kalimat, dan label risiko.
- Tombol utama selebar layar di bawah, jangkauan jempol.
- Tidak ada istilah teknis di layar utama. Codec, bitrate, Shizuku, dan path
  hanya di Lanjutan atau Pengaturan.

### 7.3 Token desain

Terang:

- Latar #F7F7F4, permukaan #FFFFFF, teks #17181B, teks kedua #5F6368.
- Aksen #0F766E, aman #15803D, periksa #B45309, bahaya #B91C1C.

Gelap:

- Latar #121316, permukaan #1B1D21, teks #ECEDEF, teks kedua #A1A6AE.
- Aksen #5EEAD4, aman #4ADE80, periksa #FBBF24, bahaya #F87171.

AMOLED:

- Latar #000000, permukaan #0E0F11, teks #F2F2F2.
- Aksen dan status sama dengan Gelap.

Aturan:

- Radius kartu 16dp, tombol 12dp, chip 8dp.
- Jarak memakai kelipatan 8dp. Padding kartu 16dp.
- Font sistem. Hero 40sp, judul 22sp, isi 16sp, keterangan minimal 14sp.
- Target sentuh minimal 48dp.
- Tanpa gradasi, blur, kaca, atau neon. Elevasi tipis atau garis 1dp.
- Kontras teks minimal 4.5:1. Aksen juga diuji terhadap latar.
- Status tidak boleh dibedakan hanya dengan warna. Selalu ada ikon dan teks.

### 7.4 Animasi

- Ring penyimpanan tumbuh 700ms dengan ease-out. Angka naik 600ms.
- Kartu muncul bergantian, jeda 40ms, geser 8dp dan fade.
- Tombol mengecil 0.97 saat ditekan, 120ms, plus ripple.
- Bottom sheet 250ms. Transisi kartu ke detail memakai shared element.
- Setelah bersih: ring turun, angka berkurang, kartu menutup, centang muncul
  300ms, snackbar "Urungkan" selama 5 detik, haptic ringan.
- Skeleton halus saat scan, bukan spinner besar.
- Hormati pengaturan "hapus animasi" milik Android.

### 7.5 Bahasa

Gunakan kalimat pendek dan kata sehari-hari.

- "2,4 GB bisa dibersihkan", bukan "Total junk 2.4GB".
- "Cache aplikasi" dengan keterangan "File sementara. Aman dihapus."
- "File kembar" dengan keterangan "Isinya sama. Simpan satu saja."
- "Media WhatsApp" dengan keterangan "Video dan foto dari chat. Periksa dulu."
- "Bersihkan aman", bukan "Eksekusi".
- "Urungkan", bukan "Undo".
- "Periksa dulu", bukan "Manual selection".

### 7.6 Landscape, tablet, dan aksesibilitas

- Edge-to-edge untuk Android 15. Inset dihitung dari ukuran window.
- Portrait: satu kolom. Landscape: dua kolom untuk Penyimpanan dan detail.
- Tablet dan layar lipat: daftar di kiri, detail di kanan.
- Font scaling sampai 200 persen tidak boleh memotong tombol.
- TalkBack: label tombol jelas, ikon dekoratif ditandai.
- Getaran bisa dimatikan di Pengaturan.

## 8. Privasi dan izin

- Tetap tanpa izin INTERNET.
- allowBackup false.
- Tanpa analytics, tanpa crash reporter yang mengirim data.
- MANAGE_EXTERNAL_STORAGE dipertahankan untuk rilis GitHub. Kalau suatu hari masuk Play, perlu mode SAF terpisah dan fitur dibatasi. Itu keputusan produk, bukan keputusan teknis.
- QUERY_ALL_PACKAGES hanya untuk mendeteksi sisa aplikasi yang sudah dicopot. Jelaskan di README.
- PACKAGE_USAGE_STATS hanya untuk membaca ukuran cache per aplikasi. Tidak ada data yang dikirim keluar.
- Shizuku opsional dan hanya dipakai untuk aksi yang memang butuh akses sistem. Root opsional. Tanpa keduanya aplikasi tetap jalan.
- Trash berada di storage aplikasi. File di trash tetap memakai ruang sampai dihapus atau kedaluwarsa. Tampilkan angka itu di Pengaturan.
- Tidak ada log isi file, nama foto, atau teks lain yang sensitif di luar path.

## 9. Performa dan ukuran

Target v1:

- Scan 20 ribu file di storage internal: di bawah 4 detik (hangat), di bawah 10 detik (dingin).
- Hashing: di atas 400 MB/s untuk file yang sudah di cache, pada perangkat menengah.
- UI tetap 60 fps saat scan berjalan. Scan tidak boleh di main thread.
- Memori di bawah 120 MB saat kompresi dan scan bersamaan.
- Start cold di bawah 400 ms.
- APK di bawah 8 MB untuk arm64.
- Tidak ada frame di atas 32 ms saat scroll daftar dengan thumbnail.
- Tidak ada alokasi baru di jalur draw yang berat.

Cara:

- Parallel walk dengan rayon, batasi thread agar tidak menghabiskan baterai.
- Hash hanya kandidat dengan ukuran sama. Jangan hash semua file.
- Quick hash 64 KB dulu, hash penuh hanya untuk yang lolos.
- Streaming, jangan membaca file utuh ke memori.
- RecyclerView dengan DiffUtil. Jangan membangun ratusan View di dalam
  ScrollView.
- Thumbnail lewat Coil dengan ukuran target dan cache. Jangan decode gambar
  ukuran penuh di main thread.
- Baseline profile untuk start dan scan.
- Ukur dengan Macrobenchmark dan log internal.
- Ukur ukuran .so per rilis di CI.

## 10. Tes dan CI

Unit test JVM:

- Aturan sampah: path, ekstensi, umur, folder kosong, APK sisa.
- Pemilihan file yang disimpan pada grup duplikat.
- Path safety: symlink, path di luar akar, path relatif.
- Pemetaan trash dan restore.
- Klasifikasi risiko hijau, kuning, merah, dan pemilihan "Bersihkan aman".
- Format ukuran, angka ruang, dan estimasi kompresi.
- Migrasi tema lama 0-7 ke tiga tema baru.

Instrumented test:

- Hapus lalu restore dari trash.
- "Bersihkan aman" hanya memilih item hijau.
- Scan saat izin belum diberikan.
- Cache per aplikasi saat Usage Access diberikan dan ditolak.
- Media WhatsApp selalu meminta konfirmasi.
- Rotasi dan edge-to-edge.
- Service kompresi saat layar mati dan saat cancel.
- Tanpa Shizuku, dengan Shizuku siap, dan saat refleksi gagal.
- Migrasi preferensi lama dan migrasi tema 8 ke 3.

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

## 10a. Kriteria work 100%

Setiap poin harus punya tes otomatis atau langkah manual yang bisa diulang.

Beranda dan angka:

- Angka terpakai dan bebas sama dengan StatFs sebelum dan sesudah bersih.
- Angka "bisa dibersihkan" sama dengan jumlah item yang terpilih.
- Kartu tidak menampilkan ukuran negatif atau dobel.

Bersihkan aman:

- Hanya item hijau yang terpilih. Kuning dan merah tidak pernah ikut.
- File yang gagal dihapus tetap ada dan dilaporkan, bukan dianggap berhasil.
- Setelah hapus, ruang bebas bertambah sesuai ukuran file yang benar-benar
  hilang.

Trash:

- Restore mengembalikan file dengan isi yang sama, bukan hanya nama.
- File kedaluwarsa dibersihkan tanpa menyentuh file lain.
- Menghapus trash permanen meminta konfirmasi.

Duplikat:

- Hanya grup dengan isi byte-per-byte sama yang boleh dihapus.
- File yang disimpan tidak pernah masuk daftar hapus.
- Jika satu file berubah saat scan, file itu dilewati.

Cache per aplikasi:

- Hanya cache yang dihapus. Data aplikasi tidak disentuh.
- Tanpa Shizuku atau root, tombol hapus tidak muncul. Yang muncul hanya
  pengaturan aplikasi.
- Ukuran dari StorageStatsManager cocok dengan yang terlihat di pengaturan
  Android, dalam toleransi kecil.

Media WhatsApp:

- Tidak pernah masuk "Bersihkan aman".
- Ada peringatan sebelum menghapus.
- File yang masih dipakai chat tidak dihapus paksa.

Kompres video:

- Hasil lebih kecil. Kalau tidak, hasil dibuang dan original dipertahankan.
- Original tidak dihapus sebelum hasil bisa diputar dan durasinya sama.
- Cancel menghentikan proses dan tidak merusak file asli.
- Layar mati tidak menghentikan kompresi.

Izin dan fallback:

- Tanpa izin storage, aplikasi tetap terbuka dan menampilkan panduan.
- Tanpa Shizuku atau root, semua fitur dasar tetap jalan.
- Kalau library Rust gagal dimuat, fitur inti tetap jalan lewat Kotlin.

Tampilan:

- Tiga tema x portrait dan landscape lolos screenshot test.
- Font 200 persen tidak memotong tombol.
- Tidak ada crash saat rotasi, resume, atau daftar kosong.
- Tidak ada frame di atas 32 ms saat scroll 1.000 item.

## 11. Rencana fase

Fase 0, keputusan dan desain:

- Bekukan scope v1.
- Putuskan distribusi: GitHub saja atau Play.
- Finalkan aturan trash dan masa simpan.
- Finalkan token warna, tipografi, dan sketsa Beranda.
- Finalkan naskah onboarding dan label risiko.
- Kriteria lulus: dokumen ini dan sketsa disetujui.

Fase 1, fondasi UI dan keamanan:

- Pecah MainActivity menjadi layar-layar kecil.
- RecyclerView, Material Components, Coil, ViewModel.
- Beranda, navigasi bawah, tiga tema, edge-to-edge.
- Onboarding dan panduan izin.
- "Bersihkan aman", preview, alasan, label risiko.
- Trash, restore, dan layar hasil dengan animasi.
- Perbaikan izin dan targetSdk 35.
- Kriteria lulus: hapus dan restore lolos tes di 3 perangkat; item kuning dan
  merah tidak pernah masuk bersihkan aman; angka ruang cocok dengan StatFs.

Fase 2, inti Rust:

- Scan paralel, hash, duplikat, analisis.
- JNI, fallback Kotlin, build CI.
- Kriteria lulus: hasil sama dengan versi lama pada folder uji, lebih cepat,
  tanpa crash.

Fase 3, fitur yang terasa:

- Cache per aplikasi dengan ikon dan Usage Access.
- Media WhatsApp dan Telegram.
- Duplikat dengan grid dan simpan yang terbaik.
- Wizard kompres tiga pilihan, estimasi, antrean.
- Analisis penyimpanan dan file terbesar.
- Notifikasi ruang menipis, opt-in.
- Kriteria lulus: setiap fitur punya tes di bagian 10a.

Fase 4, polish dan rilis:

- Animasi, haptic, empty state, skeleton.
- Font 200 persen, TalkBack, kontras.
- Uji perangkat, ukuran, baterai, dan thermal.
- Migrasi preferensi dan tema lama.
- Rilis dengan keystore yang sama.
- Kriteria lulus: APK di bawah 8 MB, tanpa crash, semua kriteria 10a lolos,
  trash dan restore terbukti.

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
- Fitur cache per aplikasi butuh PACKAGE_USAGE_STATS. Kalau ditolak, fitur harus
  hilang dengan sopan, bukan menampilkan angka kosong.
- Menghapus cache aplikasi lain tetap butuh Shizuku atau root. Tanpa itu, hanya
  bisa membuka pengaturan aplikasi.
- Media WhatsApp yang dihapus tidak kembali dari chat. Wajib kuning dan wajib
  konfirmasi.
- Terlalu banyak fitur bisa membuat v1 tidak selesai. Beranda, bersihkan aman,
  trash, cache per aplikasi, dan kompres adalah batas v1.
- Material Components dan Coil menambah ukuran. Ukur sejak fase 1.
- Animasi bisa tersendat di HP murah. Uji di perangkat lambat, bukan hanya
  emulator.

## 13. Pertanyaan terbuka

- Distribusi GitHub saja, atau perlu jalur Play dengan SAF?
- Trash 7 hari atau 30 hari?
- Perlu armeabi-v7a atau arm64 saja?
- Jadwal scan otomatis masuk v1 atau nanti?
- Perlu fitur root lebih dalam, atau Shizuku sudah cukup?
- Perlu mode bahasa Inggris, atau Indonesia saja?
- Kecilkan foto masuk v1 atau P1?
- Usage Access diminta saat onboarding atau saat pertama membuka cache
  per aplikasi?
- Tema default ikut sistem, atau selalu Terang saat pertama dibuka?

## 14. Definisi selesai v1

- Beranda menampilkan ring penyimpanan, angka nyata dari StatFs, dan kartu saran.
- "Bersihkan aman" hanya memilih item hijau. Kuning dan merah tidak pernah ikut.
- Trash dan restore terbukti, termasuk pembersihan otomatis.
- Duplikat diverifikasi byte per byte sebelum dihapus.
- Cache per aplikasi tampil dengan ikon dan ukuran, dan tetap sopan kalau izin
  Usage Access ditolak.
- Media WhatsApp punya peringatan dan tidak pernah masuk bersihkan aman.
- Kompresi memakai hardware encoder, dengan tiga pilihan, estimasi, dan antrean.
- Empat tujuan bawah rapi di portrait dan landscape, termasuk edge-to-edge.
- Onboarding dan panduan izin ada.
- Tiga tema lolos pemeriksaan kontras, termasuk aksen.
- Animasi ring, kartu, hasil, dan snackbar berjalan tanpa jank.
- Semua kriteria di bagian 10a lolos.
- Unit test, instrumented test, dan screenshot test lolos.
- APK di bawah 8 MB, alignment 16 KB.
- Tanpa crash di 3 perangkat.
- README dan RELEASE_NOTES diperbarui.

## 15. Catatan urutan kerja

Rencana awal pengguna: keyboard dulu, starshore setelahnya. Dokumen ini disiapkan sekarang supaya keputusan dan scope sudah matang. Eksekusi tetap mengikuti urutan itu, kecuali ada perubahan dari pengguna.

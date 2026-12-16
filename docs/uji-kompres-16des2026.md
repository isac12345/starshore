# Uji HP APK Starshore rust-step1 (16 Des 2026)

Laporan untuk Claude. Semua tes dilakukan di HP langsung lewat root, bukan adb.

## APK yang diuji

- CI run: `49553175592`
- File: `Starshore-apk/app-release.apk`
- SHA-256: `c10a017787799379f14aa1407d960c67686f5480cde21386e73482ec306ae07f`
- versionName 1.0.0, versionCode 1, minSdk 24, targetSdk 34
- ABI: arm64-v8a saja, `extractNativeLibs=false`
- Sertifikat baru: SHA-256 `37d7af69...` (debug). Sertifikat APK lama `5858973a...`, jadi harus uninstall dulu.
- Sebelum uninstall, isi Sampah Starshore dipulihkan dan seluruh data dibackup ke
  `/sdcard/Download/starshore-backup-16des2026`.

## Perangkat

- itel P671L, Android 14 (SDK 34)
- Layar 720x1600, aplikasi tampil 540x1209 (scaled)
- Rotasi HP terkunci; tidak bisa dipaksa lewat `settings`/`cmd window`
  (`mCurrentRotation=ROTATION_0` tetap). Manifest aplikasi tidak mengunci orientasi.

## A. Library Rust termuat - LULUS

Perintah checklist `grep libstarshore_core /proc/PID/maps` kosong. Itu bukan gagal:
karena `extractNativeLibs=false`, linker memetakan `.so` langsung dari `base.apk`,
jadi nama di maps adalah path APK, bukan nama library.

Bukti:

```
6dad58c000-6dad5a7000 r--p 00098000 ... /data/app/.../base.apk
```

Offset `0x98000` = 622592, sama dengan offset data `lib/arm64-v8a/libstarshore_core.so`
di zip (dicek dengan `zipalign -c -P 16 -v 4`: OK, 16 KB aligned).
Segmen r-x dan rw juga ada di offset lanjutan. Setelah aplikasi ditutup-buka,
mapping tetap ada.

Saran: kalau ingin cek yang gampang, tulis satu baris log saat
`RustVideoList.available` ditentukan, atau dokumentasikan cek offset `0x98000`.

## B. Hitungan, urutan, chip - COCOK

Perintah pembanding (GNU find):

```
find /storage/emulated/0 -mindepth 1 -path /storage/emulated/0/Android -prune -o \
  -type f \( -iname "*.mp4" -o -iname "*.mkv" -o -iname "*.mov" \
  -o -iname "*.3gp" -o -iname "*.webm" -o -iname "*.m4v" -o -iname "*.avi" \) \
  -size +999999c ! -name "*_starshore.mp4" -printf "%s\t%T@\t%p\n"
```

Hasil: 74 file. Aplikasi: "Semua (74)". Sama.

Folder (find vs aplikasi):

| Folder | Jumlah | Ukuran |
|---|---|---|
| DCIM/Camera | 51 | 1,5 GB |
| Download/1DMP/General | 12 | 1,0 GB |
| .trash-storage/Movies/VideoCompressor/VideoCompressor | 5 | 25 MB |
| .trash-storage/Movies/HSIN | 2 | 55 MB |
| .trash-storage/Download/starshore-test | 1 | 5 MB |
| .trash-storage/Movies/Zani, Movies/HSIN, Download/starshore-test | 1 each | kecil |

Chip di aplikasi dan sheet "Folder lain..." menunjukkan angka dan ukuran yang sama.

Urutan Terbesar (find): 296 MB, 223 MB, 108 MB, 104 MB, 97 MB, 95 MB, 93 MB,
90 MB, 89,5 MB, 81,8 MB.
Aplikasi menampilkan 4 teratas persis sama (296, 223, 108, 104 MB).

Urutan Terbaru (find): `2026-11-30-200348702 (1).mp4`, `test.mp4`,
`HSIN_ZR_20261215_014947.mp4`, ...
Aplikasi menampilkan 3 teratas persis sama.

Sisa 6 item tidak bisa digeser sampai terlihat karena masalah scroll di C7.

Catatan: pemindaian ikut menghitung file `.trash-storage` dan `.trashed-*`
(sampah sistem Android 14). Konsisten dengan find, tapi mungkin perlu
dikecualikan atau diberi tanda supaya user tidak mengompres file yang sudah dibuang.

## C. Perilaku daftar

- Isi otomatis saat masuk tab: LULUS. 74 video muncul tanpa menekan tombol cari.
- Ingat urutan dan folder: LULUS. Pilih sort Nama + folder DCIM/Camera, tutup-buka
  aplikasi, tetap sama. Bukti prefs: `vsort=NAME`, `vfolder=DCIM/Camera`.
- Cari: LULUS. "jojo" = 12 hasil, "test" = 2 hasil, sama dengan file nyata.
- Chip + "Folder lain...": LULUS. Sheet memuat semua folder, jumlah, dan ukuran benar.
- Ketuk / ketuk lagi / tahan: LULUS. Ketuk memilih (estimasi "1 video: 11 MB jadi
  sekitar 6 MB"), ketuk lagi melepas ("Belum ada video dipilih"), tahan membuka
  pemutar video.
- Pilih semua: LULUS. Di hasil "jojo" (12): label jadi "Kosongkan pilihan",
  estimasi "12 video: 1,1 GB jadi sekitar 573 MB", tombol "Kompres 12 video".
  Setelah aplikasi di-restart, pilihan kembali kosong (wajar).
- Muat lagi: LULUS. "Muat lagi (50 dari 74)" lalu daftar jadi 74, posisi tidak lompat.
- Scroll dalam daftar: BERMASALAH. ScrollView daftar ada (tinggi 260dp), tapi geser
  panjang hampir selalu menggeser halaman luar, bukan daftar. Geser pendek yang
  dimulai di tengah daftar baru menggulir daftar. Akibatnya item ke-5 dan seterusnya
  sulit dijangkau. Dugaan: `setOnTouchListener` + `requestDisallowInterceptTouchEvent`
  di `listScroll` tidak cukup melawan ScrollView halaman; cek juga apakah baris
  video (clickable) menelan gesture.
- Rotasi: TIDAK BISA DITES. Rotasi HP terkunci dan tidak bisa dipaksa dari shell.
  Ganti tab sambil memilih video tetap menyimpan pilihan: LULUS.

## D. Kompres satu video - LULUS

Video: `/sdcard/Download/starshore-test/test.mp4`, 10 detik, 1280x720, 11 MB.

1. Buka "Atur", Kualitas diubah dari "Hemat ruang" ke "Seimbang" (tombol tersorot).
   Ringkasan tetap menulis "Hemat ruang · 1080p ..." - perlu dicek apakah memang
   disengaja (nama preset tidak ikut berubah).
2. Preview 5 detik: jadi. Teks: "Preview jadi: 2,2x real-time, c2.unisoc.hevc.encoder",
   perkiraan penuh "±6 MB dari 11 MB".
3. Kompres penuh: selesai. Teks: "Selesai: 1 video. test.mp4: 11 MB jadi 6 MB,
   3,5x real-time, c2.unisoc.hevc.encoder".
   File hasil 5.959.724 byte, md5 `417aa566d6ce6d5e29c730f71dd25bee`.
4. "Asli ke Sampah": asli 10.725.678 byte masuk Sampah
   (index `1797392961369-0`), hasil kompres memakai nama `test.mp4`.
   Pesan aplikasi benar: "File asli dipindah ke Sampah (7 hari). Hasil kompres
   memakai nama file asli..."
5. Bersihkan > Sampah Starshore "Lihat isi (1 file)" > Pulihkan: berhasil.
   Karena `test.mp4` sudah ada, hasil pulihkan bernama `test (1).mp4`
   (10.725.678 byte, md5 `d10b6f914914e88d8228041ba4eda309`, sama dengan asli).
   Pesan "1 file dipulihkan", index Sampah jadi 0 baris.

## E. Kelancaran (gfxinfo) - LULUS

Reset, lalu 40 detik interaksi (ganti tab, gulir, buka sheet):

```
tools/gfxinfo.sh check 5 100
frame: 507, jank: 0 (0.00%), p90: 8ms, p99: 10ms, batas jank: 5%
LULUS
```

## Logcat

Tidak ada FATAL, ANR, atau UnsatisfiedLinkError untuk `app.starshore`.
Hanya ada warning bawaan:
`WindowManager: Exception thrown during dispatchAppVisibility ... shown=false`.

## Kondisi yang ditinggalkan

- APK sudah ditutup (`am force-stop app.starshore`), Termux kembali di depan.
  Aplikasi HSIN juga ditutup. Daemon `hsind` dan `hsin-fpsd` tetap jalan (bawaan).
- `/sdcard/Download/starshore-test/test.mp4` = hasil kompres (5,9 MB).
- `/sdcard/Download/starshore-test/test (1).mp4` = file asli hasil pulihkan.
- Sampah Starshore kosong.
- Backup sebelum tes: `/sdcard/Download/starshore-backup-16des2026`.
- Screenshot bukti: `/data/data/com.termux/files/usr/tmp/opencode/starshore-test/`
  (ss1-ss6, t1-t3, c1-c2, settings.png, s.png, rot.png).

## Yang perlu diperbaiki / dicek Claude

1. Scroll daftar video di dalam halaman (nested scroll) - item ke-5+ sulit dicapai.
2. Cek A: tambah log saat library Rust dimuat, atau dokumentasikan cek offset 0x98000.
3. Pertimbangkan mengecualikan/menandai file `.trash-storage` dan `.trashed-*`.
4. Ringkasan setelan tidak berubah saat Kualitas diganti - pastikan ini disengaja.
5. Rotasi belum teruji karena HP terkunci; tes di HP lain kalau perlu.

## Permintaan baru dari user (16 Des 2026)

- Daftar video diminta tampil sebagai **grid**, bukan list, supaya thumbnail/preview
  lebih jelas. Belum dikerjakan; coding tetap di Claude.
- Saran bentuk: 2 kolom, thumbnail besar (pakai `v.small` yang sudah ada), nama file
  dipotong 1-2 baris, folder + ukuran kecil di bawah, badge durasi di pojok,
  centang pilihan di pojok thumbnail. Tetap dukung ketuk pilih, ketuk lagi lepas,
  tahan untuk putar, "Pilih semua", "Muat lagi", chip folder, dan sort yang sudah ada.
- Usul tambahan: simpan pilihan tampilan (grid/list) di prefs, atau jadikan grid
  satu-satunya tampilan supaya kode lebih sederhana.

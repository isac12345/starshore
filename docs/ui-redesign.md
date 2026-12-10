# Starshore: perintah kerja UI + bug + fitur (untuk Claude)

Tanggal: 2026-12-10
Repo: isac12345/starshore, branch kerja `fase1`
Commit teruji: `a801b79` (APK CI run 48524950776, sha256 8c9df59e...c515)
Hasil: build hijau, unit test hijau, APK terpasang di HP.

## 1. Status tes HP (bukti)

Sudah teruji dan lolos:
- Bersihkan aman: 167 file / 52 MB pindah ke Sampah. UI: "Selesai: 167 file (52 MB)".
- Urungkan terakhir: 164 file dipulihkan, file fisik kembali ke path asal (dicek `stat`, ukuran 41 byte sama).
- Kosongkan sampah: konfirmasi muncul, 52 MB dibebaskan (free space /data naik ~350 MB total sesi), folder trash bersih kecuali index.tsv + .nomedia.
- Pindai: hasil muncul (159 file temp 26 MB, 5 APK sisa 25 MB, 5 APK belum terpasang 83 MB, 20 folder kosong, duplikat 33 salinan 14 MB).

Kompres video:
- Dikonfirmasi user berfungsi lewat tes mandiri ("work"). Tidak ada screenshot
  hasil di laporan ini, jadi statusnya "user-confirmed", bukan hasil tes OpenCode.
- Sisa masalah yang dilaporkan user murni UI/desain.

Tidak ada crash/ANR di logcat selama tes.

## 2. Keluhan user (verbatim, disederhanakan)

1. "UI-nya jelek, masih ada yang tampilannya kayak HTML."
2. "Ribet, dibuat simpel aja semuanya."
3. "Kompres video: nyari videonya susah, harus scroll sampai bawah."
4. "Tambahin fitur yang kurang, cari bug kalau ada."

Catatan: tidak ada WebView/HTML di kode (`grep -i 'html|webview'` kosong).
Kesan "HTML" datang dari dinding teks panjang + widget default + header terlalu makan layar.

## 3. Fakta layout (dasar angka)

- Layar HP: 540x1200 px, density override 280 -> skala 1.75, jadi ~309x686 dp.
- Banner header 210 dp (367 px) = 31% tinggi layar.
- Logo 76 dp + judul 28 sp + tab + chip mode + teks mode + tombol izin:
  konten tab baru mulai di y~593 px, jadi >50% layar habis sebelum konten.
- Satu ScrollView luar membungkus semua tab (MainActivity.kt:215-219), `showTab()` (479-484)
  hanya ganti visibility. Akibat: posisi scroll tab lama terbawa ke tab baru.
  Bukti: setelah scroll di tab Bersihkan lalu ketuk Kompres, halaman mendarat di tengah
  (pengaturan Kualitas), bukan di atas.
- Tab Kompres: urutan = kartu pengaturan dulu (settingsBox di 830-832), baru kartu video
  (833+), tombol Kompres di paling bawah dalam scroll (909-912). Di layar kecil harus
  scroll 2-3 layar untuk memilih video dan menekan Kompres.
- Daftar video: diurutkan ukuran terbesar, dipotong 80 (Cleaner.kt:69-74). Tidak ada
  pencarian, tidak ada sort, tidak ada filter folder. Video baru/recent bisa tidak
  terlihat karena kalah ukuran.
- Header punya dua kontrol mode yang duplikat: chip status (283-288, buka dialog mode)
  dan teks "Mode biasa . ketuk untuk ganti" (292-294) yang juga bisa diketuk.
- Tab Bersihkan: paragraf penjelasan 3 kalimat panjang (501-507) memakan ~170 px.
- Tab Analisis: hanya daftar teks folder + file terbesar, tanpa bar persentase/filter.

## 4. Bug / cacat yang terkonfirmasi

B1. Scroll tab bocor antar tab.
   Bukti: dump UI setelah pindah tab mendarat di tengah konten.
   Fix: reset scroll di `showTab()` (`scroll.scrollTo(0,0)`) atau satu ScrollView per tab.
   File: MainActivity.kt:215-219, 479-484.

B2. Tombol aksi utama tidak terlihat tanpa scroll.
   Bukti: tombol "Kompres N video" ada di y~1050-1111 px, hanya tercapai setelah
   scroll daftar 80 video. "Pindai sekarang" juga di bawah paragraf panjang.
   Fix: action bar tetap di bawah layar (overlay FrameLayout) atau pindahkan tombol
   ke atas kartu.

B3. Daftar video tidak bisa dicari/disortir.
   Bukti: Cleaner.videos() sort by size desc + cap 80 tanpa opsi di UI.
   Fix: field cari nama, sort Terbaru/Terbesar/Nama, filter folder, tombol "muat semua".

B4. Kontrol mode ganda dan membingungkan.
   Bukti: chip + teks mode sama-sama membuka dialog yang sama.
   Fix: satu chip saja ("Biasa / Shizuku / Root"), hapus teks duplikat.

B5. Header memakan >50% layar.
   Bukti: angka di bagian 3.
   Fix: banner 210 dp -> 96-120 dp (atau hapus, sisakan gradient), logo 76 -> 44 dp,
   judul 28 -> 22 sp, subtitle digabung ke chip baris.

B6. Teks penjelasan panjang di tab Bersihkan.
   Bukti: 3 kalimat teknis (501-507), tinggi ~170 px di layar 686 dp.
   Fix: 1 baris ringkas + tombol "Apa yang aman?" buka dialog.

## 5. Spesifikasi UI baru (tanpa dependency baru, ikuti pola yang ada)

Prinsip: satu layar = satu aksi utama yang selalu kelihatan. Tanpa WebView, tanpa
library baru. Bahasa Indonesia, kalimat pendek.

Prinsip desain final dari user: sederhana di mata, mewah di detail, animasi hidup
tapi tidak membosankan, dan tetap ringan di HP kentang. Animasi tidak boleh cuma
fade datar: pakai campuran slide, scale, count-up, dan kilau bintang secukupnya
(daftar di 5.8), dengan durasi pendek supaya tidak jadi lambat.

### 5.1 Header (semua tab)
User menilai desain buatannya sendiri jelek. Arah: kurangi ornamen, bukan buang karakter.
Tema wajib Shorekeeper (palet di 5.6).
- Banner: pakai aset baru `docs/art/banner.jpg` (736x244, crop wajah +
  kupu-kupu), tinggi 104 dp, overlay gradient cInk di sisi kanan.
- Background: pakai `docs/art/bg.jpg` (736x1298, bintang + punggung
  Shorekeeper), overlay cInk alpha ~0.82 supaya teks terbaca.
- Onboarding: pakai `docs/art/onboarding.jpg` (480x480).
- Sumber: Pinterest, fan art. Untuk pemakaian pribadi; kalau nanti dirilis publik,
  ganti dengan art resmi berlisensi.
- Aset juga disalin ke /sdcard/Download/1DMP/General/starshore-art/ dan repo
  starshore cabang `docs/ui-redesign` folder `docs/art/` (ada SHA256SUMS.txt).
- Header polos satu baris: logo 40 dp + "Starshore" 22 sp + subtitle 12 sp di bawahnya.
- Satu baris chip: mode akses (klik -> dialog) + status izin (hanya muncul kalau belum).
- Tab bar tetap 3 tombol, jangan diubah gayanya.
- Target: konten mulai <= 260 px dari atas (sekarang 593 px).

### 5.2 Tab Bersihkan
- Kartu atas: judul besar "Bisa dibebaskan: 52 MB" + 1 baris "Aman: file sementara,
  log, APK sisa, folder kosong." + tombol utama "Pindai" / "Bersihkan aman N file".
- Baris hasil: seluruh baris bisa diketuk untuk buka daftar file (sudah ada `showFiles`),
  beri chevron ">" supaya jelas bisa diketuk.
- Kartu Sampah: ringkas 2 baris + 2 tombol (Pulihkan semua / Kosongkan). Tambah daftar
  isi sampah per file dengan tombol pulihkan satuan (fitur P1).
- Tombol aksi utama tetap di bawah layar (sticky), bukan di ujung scroll.

### 5.3 Tab Kompres (prioritas utama user)
Urutan baru dari atas:
1. Kartu "Pilih video": field cari nama (cocokkan nama file DAN nama folder) +
   baris chip sort (Terbaru/Terbesar/Nama) + chip folder.
2. Chip folder diambil dari hasil scan, bukan daftar hardcoded: "Semua (80)",
   "DCIM/Camera (12)", "Download (9)", "Movies (4)", dst, urut jumlah video terbanyak,
   bisa digeser ke samping. Pilih chip = daftar hanya folder itu. Simpan pilihan
   terakhir di SharedPreferences supaya tidak pusing ulang.
3. Daftar video di dalam ScrollView sendiri, tinggi maksimal ~260 dp, tiap baris:
   thumbnail 56x36 dp, nama 2 baris max, baris kecil "DCIM/Camera . 12 MB . 10 Des",
   checkbox di kanan. Ketuk baris mana saja = toggle pilih (bukan hanya checkbox/thumbnail).
4. Kalau folder video lebih dari 6, tambah tombol "Pilih folder..." yang membuka dialog
   daftar folder + jumlah video + total ukuran. Tanpa Storage Access Framework,
   cukup dari hasil scan yang sudah ada.
5. Naikkan batas daftar dari 80 ke 300 video (hasil scan di-cache), dan tampilkan
   "menampilkan X dari Y video" kalau masih terpotong.
3. Baris ringkasan pengaturan yang bisa dilipat: "HEVC . 720p . 30 . Otomatis . 55%"
   + tombol "Atur". Expanded baru tampilkan kontrol kualitas/codec/resolusi/FPS/ukuran/audio.
4. Action bar sticky bawah: "Preview" (kecil) + "Kompres N video (~6 MB)" (besar).
- Default sort Terbaru, bukan Terbesar.
- Saat memilih video, jangan rebuild seluruh daftar (cukup update baris + tombol),
  supaya posisi scroll tidak lompat (gejala terlihat saat tes: layar sempat kosong).
- Scan video: tampilkan progres jumlah file, cache hasil sampai user tekan "Pindai ulang".

### 5.4 Tab Analisis
- Kartu ringkasan: total terpindai, ruang bebas, jumlah file.
- Folder terbesar: bar horizontal persentase + ukuran (tanpa chart library).
- File terbesar: filter chip jenis (Semua/Video/Gambar/APK/Arsip), tiap baris ketuk
  -> detail + hapus (alur confirmDelete yang ada dipertahankan).
- Tombol "Analisis" sticky bawah.

### 5.5 Konsistensi
- Semua tombol aksi pakai `big()` / `pill()` yang sudah ada.
- Semua kartu pakai `card()` / `cardLp()`.
- Tidak ada teks lebih dari 2 baris di kartu; detail masuk dialog.
- Ikuti palet Shorekeeper di 5.6. Jangan pakai ungu Yinlin; Yinlin hanya contoh pola
  (satu latar gelap + satu warna aksen karakter).

### 5.6 Palet tema Shorekeeper (wajib)

Acuan pola dari Yinlin Keys: latar #120B22 + aksen #B061FF. Starshore versi Shorekeeper
(navy malam + es biru + emas kupu-kupu), diambil dari art banner/bg yang sudah ada:

| nama | hex | pakai |
|------|-----|-------|
| cInk | #060A16 | latar utama, teks di tombol emas |
| cPanel | #0C1528 | kartu dan panel |
| cLine | #1E2E4F | garis, border tombol sekunder |
| cIce | #E8F2FF | teks utama |
| cMute | #93A9C9 | teks sekunder |
| cStar | #E9BC6A | aksen emas: tab aktif, tombol utama, angka penting |
| cStarSoft | #C9973F | border/keadaan ditekan |
| cMoon | #7CC4E8 | info, ikon sekunder |
| cOk | #72E0C4 | status aman (tetap hijau) |

Aturan pakai:
- Tombol utama: isi cStar, teks cInk. Tombol sekunder: transparan + border cLine.
- Tab aktif: isi cStar, teks cInk; tab lain: teks cMute.
- Emas hanya untuk aksen dan aksi, jangan untuk paragraf panjang.
- Status "Aman" tetap cOk, "Periksa dulu" tetap kuning/oranye hangat.
- Ganti definisi warna di MainActivity.kt:51-57, jangan tambah file tema baru.

### 5.7 Ramah orang awam dan anak

Target: orang yang tidak paham istilah teknis bisa pakai tanpa bingung.
- Setiap layar hanya punya satu aksi utama yang besar dan jelas.
- Semua tombol minimal 48 dp; jarak antar tombol minimal 8 dp.
- Teks di kartu maksimal 2 baris. Istilah teknis dipindah ke dialog detail:
  "HEVC/H.265" -> "Hemat ruang", "H.264" -> "Paling kompatibel",
  "bitrate" -> "ukuran hasil", "fstrim" -> "Rapikan penyimpanan (khusus root)".
- Bahasa konsisten: pakai "Sampah", bukan campur "trash/recycle".
- Setiap hasil pindai diberi status jelas: hijau "Aman", kuning "Periksa dulu",
  abu "Butuh izin". Satu baris alasan, bukan paragraf.
- Sebelum menghapus: dialog singkat "Pindahkan ke Sampah? Bisa dipulihkan 7 hari."
  dengan dua tombol besar.
- Keadaan kosong selalu punya gambar kecil + satu kalimat + satu tombol
  (contoh: "Belum ada video. Ketuk Pindai.").
- Setiap ketukan harus ada respons visual (animasi tekan + toast singkat).
- Onboarding 3 kartu sekali saat pertama buka (Bersihkan / Kompres / Aman),
  ada tombol "Lewati". Simpan flag di SharedPreferences.

### 5.8 Animasi wajib (harus jalan walau skala animasi HP 0.0)

Syarat user: aplikasi tetap punya animasi sendiri meskipun animasi sistem dimatikan
(Settings.Global.ANIMATOR_DURATION_SCALE / TRANSITION_ANIMATION_SCALE /
WINDOW_ANIMATION_SCALE = 0).

Cara benar:
- JANGAN pakai ValueAnimator, ObjectAnimator, ViewPropertyAnimator, LayoutTransition,
  atau android:animateLayoutChanges untuk animasi wajib. Semua itu ikut skala sistem;
  saat skala 0 animasi langsung loncat ke akhir.
- Buat satu helper baru `Anim.kt` (~80 baris, tanpa dependency) berbasis
  Choreographer.FrameCallback atau Handler + interpolasi manual. Helper mengubah
  alpha/translationX/translationY/scaleX/scaleY langsung per frame.
- Animasi hanya mengubah alpha, translation, dan scale. Jangan mengubah layout
  (lebar/tinggi) saat animasi berjalan, supaya tidak memicu re-layout tiap frame.

Daftar animasi minimal:
1. Layar dibuka: logo fade + scale 0.92 -> 1.0, 280 ms, plus kilau bintang tipis.
2. Ganti tab: konten fade + naik 12 dp, 180 ms.
3. Tombol ditekan: scale 0.96, 90 ms, lalu balik.
4. Pindai: teks status berdenyut halus + angka file bertambah (count-up).
5. Hasil pindai muncul: kartu slide-up + fade, berurutan 40 ms per kartu.
6. Selesai bersihkan: angka "52 MB dibebaskan" count-up + ledakan bintang kecil
   (custom View, ~40 baris, partikel 300 ms).
7. Pilih video: kotak centang membesar 1.0 -> 1.15 -> 1.0, 120 ms.
8. Kompres: bar progres mengisi halus + denyut saat proses jalan.
9. Action bar bawah muncul saat ada video dipilih: slide-up 16 dp, 160 ms.
10. Sampah dikosongkan: kartu mengecil + fade, 200 ms.

Aturan: durasi 90-300 ms, easing ease-out, tidak memblokir input, tidak
mengulang tanpa henti kecuali indikator proses. Animasi dekoratif pakai warna
cStar (emas) dan cMoon (biru es) supaya terasa Shorekeeper.

### 5.9 Mewah tapi tetap ringan (target HP kentang)

Kesan mewah datang dari komposisi, bukan efek berat. Anggaran:
- APK release <= 2 MB (sekarang 0,8 MB, jangan naik banyak).
- Cold start <= 700 ms di HP kentang. RAM <= 120 MB. Scroll 60 fps.
- Tidak ada CPU/IO berjalan saat aplikasi diam.

Larangan (berat di HP kentang):
- Tanpa blur/RenderEffect, tanpa shadow berlapis, tanpa library baru.
- Tanpa animasi yang mengubah layout (width/height/margin) tiap frame.
- Tanpa decode gambar full-res untuk thumbnail atau background.
- Tanpa String.format/objek baru di dalam onDraw atau loop daftar.

Teknis:
- Thumbnail video: decode dengan inSampleSize ke ~96x64 px, simpan di LruCache
  maksimal 8 MB, recycle saat activity destroy.
- Background: decode sekali dengan ukuran layar, bukan gambar asli 4K.
- Satu executor untuk scan/thumbnail; batalkan job saat activity ditutup.
- Bangun tab secara lazy: jangan panggil buildComp()/renderAna() di onCreate,
  baru bangun saat tab pertama kali dibuka. Sekarang buildComp() jalan di onCreate.
- Daftar 300 video: render 50 baris pertama, tombol "Muat lagi 50" di bawah.
  Jangan rebuild seluruh daftar saat satu checkbox berubah.
- Simpan hasil scan video ke cache; buka tab Kompres tidak memindai ulang.
- Animasi berhenti saat onPause. Layer hardware hanya dipasang selama animasi,
  lalu dilepas (setLayerType NONE).
- Partikel bintang maksimal 12 sekaligus, satu custom View, Paint dibuat sekali.

Murah tapi terlihat mewah:
- Garis emas 1 dp, judul dengan letterSpacing 0.02, jarak antar kartu lega (12 dp).
- Gradient gelap halus di belakang header, bukan gambar penuh yang bergerak.
- Haptic halus 10-15 ms saat pilih video dan saat selesai bersihkan (permission
  VIBRATE, opsional, default aktif, bisa dimatikan di dialog mode).

Kontrak 60 fps (wajib diukur, bukan diklaim):
- Anggaran frame 16,6 ms. Kerja main thread per frame harus < 8 ms.
- Dilarang di main thread: baca file, decode bitmap, scan folder, String.format
  di loop, atau rebuild seluruh daftar saat satu item berubah.
- Dilarang di onDraw: alokasi objek, Paint baru, decode, atau teks baru.
- Animasi dekoratif maksimal 12 partikel, hanya di header, berhenti saat scroll
  atau onPause. Animasi progress boleh jalan terus tapi hanya invalidate area bar.
- Background statis, digambar sekali. Jangan ada dua view transparan penuh layar
  bertumpuk (overdraw).
- Kalau ActivityManager.isLowRamDevice() true: partikel 6, durasi animasi 120 ms,
  thumbnail 64x40, tetap animasi tapi lebih sederhana.
- Cara ukur: `adb shell dumpsys gfxinfo app.starshore reset`, scroll daftar 10 detik,
  lalu `adb shell dumpsys gfxinfo app.starshore framestats`. Target: janky frame
  < 5 persen dan frame ke-90 < 16 ms. OpenCode yang akan mengukur ini di HP.




## 6. Fitur yang kurang (usulan, urut prioritas)

P0 (langsung terasa):
- Cari + sort + pilih folder video (bagian 5.3). Ini permintaan khusus user:
  video harus bisa dicari per folder, dan folder asal harus terlihat di tiap baris.
- Sticky action bar di 3 tab.
- Daftar isi Sampah per file + pulihkan satuan.

P1:
- Pilih semua video di folder yang sedang aktif (bukan semua folder).
- Tombol "Buka folder" di detail video (pakai Intent ACTION_VIEW ke folder).
- Riwayat 3 hasil kompres terakhir + tombol putar/bagikan.
- Onboarding 3 kartu (5.7) dan animasi (5.8) masuk ronde yang sama dengan P0.
- Ringkasan ruang: total bisa dibebaskan vs ruang bebas di kartu atas.
- Simpan hasil kompres ke folder tujuan (default Download/Starshore) + tombol bagikan.
- Filter jenis file di Analisis.
- Widget layar utama kecil (ruang bebas + tombol buka app) dan Tile pengaturan cepat
  "Bersihkan". Dua-duanya API bawaan Android, tanpa dependency.
- Pengingat bersih mingguan lewat AlarmManager + BroadcastReceiver (tanpa WorkManager).

P2:
- Bersih otomatis sungguhan tanpa konfirmasi, khusus mode root, default mati.
- Potong video (trim awal/akhir) sebelum kompres.
- Whitelist folder yang tidak boleh dibersihkan.
- Pengaturan umur Sampah (3/7/14 hari).

Jangan kerjakan P2 dulu sebelum P0/P1 lulus tes HP.

## 7. Definisi selesai untuk Claude

- `gradle assembleDebug` + unit test hijau (lewat CI, bukan build di HP).
- Bundle dikirim ke /sdcard/Download/1DMP/General/ seperti biasa.
- Sertakan di laporan: file yang diubah, cara uji tiap tab, dan risiko regresi.
- OpenCode akan tes: buka app, pindah tab (scroll harus reset), pilih chip folder di
  tab Kompres, cari "test.mp4", pilih via ketuk baris, kompres, cek hasil + Sampah,
  lalu laporkan bukti.
- Cek tema: tidak ada ungu Yinlin, aksen emas cStar konsisten di tab aktif dan tombol
  utama, teks tetap terbaca di atas banner/bg.
- Cek aset: banner.jpg, bg.jpg, onboarding.jpg dari folder starshore-art dipakai,
  decode tidak full-res, APK tidak membengkak.

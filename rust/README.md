# starshore-core (Rust)

Langkah 1 dari rewrite hybrid: logika **daftar video** (cari, urut, chip folder) berjalan di Rust.
Tampilan tetap Kotlin dan tidak berubah. Rust tidak pernah menyentuh file; ia hanya menghitung.

## Isi
- `src/video_list.rs`: `search` (cari kata pada "nama folder", urut Terbaru/Terbesar/Nama) dan `chips`.
- `src/jni_bridge.rs`: tiga fungsi JNI untuk `app.starshore.RustVideoList` (`nativeVersion`, `nativeSearch`, `nativeChips`).
- `tests/golden.rs` dan `tests/golden/videolist.tsv`: berkas emas yang dibuat dari kode Kotlin.

## Aturan penting
- **Rust tidak mengubah huruf besar/kecil.** Kotlin mengirim teks yang sudah huruf kecil (`hay`, `key`) karena aturan
  huruf kecil khusus (mis. sigma akhir kata) bisa berbeda antara JVM, Android (ICU), dan tabel Unicode Rust.
  Tes paritas acak menemukan perbedaan itu pada percobaan pertama.
- Urutan teks memakai unit UTF-16 (seperti `String.compareTo` di JVM), bukan byte UTF-8.
- Pengurutan stabil. Hasil harus sama persis dengan Kotlin (`VideoList.filterKt`, `sortKt`, `chipCountsKt`).
- Tanpa `panic = "abort"`. Setiap fungsi JNI dibungkus `catch_unwind`; kegagalan mengembalikan `null` dan
  Kotlin memakai jalur lama untuk panggilan itu. Library yang tidak ada atau versinya beda juga memakai jalur lama.
- Local reference JNI dihapus per elemen (ART hanya mengizinkan sekitar 512).

## Cara kerja di aplikasi
`VideoList.search(...)` memanggil `RustVideoList.search(...)`; bila hasilnya `null`, dipakai `sortKt(filterKt(...))`.
Untuk pengguna tidak ada perbedaan teks, urutan, maupun tampilan.

## Bangun dan tes
```
cd rust/starshore-core
cargo test --locked                       # tes unit + berkas emas
cargo build --release --locked            # library host (untuk tes paritas Kotlin lewat JNI)
cargo ndk -t arm64-v8a -o ../../app/src/main/jniLibs build --release --locked   # library Android (butuh NDK dan cargo-ndk)
python3 ../../tools/check-elf.py ../../app/src/main/jniLibs/arm64-v8a/libstarshore_core.so --machine aarch64
```
Tanpa langkah terakhir, build Gradle lokal tetap jalan: aplikasi memakai kode Kotlin.

## Membuat ulang berkas emas
Bila perilaku `VideoList.kt` sengaja diubah: jalankan `GoldenGen` (lihat komentar di
`app/src/test/java/app/starshore/GoldenGen.kt`), lalu pastikan `cargo test` dan tes Kotlin sama-sama lulus.
`VideoListGoldenTest` gagal bila berkas tidak sesuai kode Kotlin.

## Syarat lolos di CI
1. `cargo test` lulus.
2. Tes unit Kotlin lulus dengan library host dimuat (CI mewajibkan lewat `STARSHORE_REQUIRE_NATIVE=1`).
3. `tools/check-elf.py`: ELF aarch64, semua segmen LOAD selaras 16 KB, tiga simbol JNI terekspor.
4. `tools/check-apk.py`: APK tidak lebih dari 2 MiB, library arm64 tanpa kompresi dan selaras 16 KB, tidak ada ABI lain.

## Konsekuensi
APK sekarang berisi library native hanya untuk **arm64-v8a**, jadi hanya terpasang di HP ARM 64-bit.
HP 32-bit (armeabi-v7a) dan x86 tidak bisa memasangnya.

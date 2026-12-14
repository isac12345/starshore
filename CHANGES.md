# CHANGES - Starshore

## Unreleased (Fase 1, safety foundation)

- New Trash with undo: cleaned files, big files from Analisis, and originals after a compress are moved to a
  Trash for 7 days instead of being deleted. Restore never overwrites an existing file. Moves across volumes
  are copied and verified (size and SHA-256) before the original is removed.
- New Bersihkan aman: one button that only takes green items. Yellow items (duplicates, app leftovers, APKs
  that are not installed, logs, TRIM) are never ticked automatically. Each row shows a mark and a label, not
  only a color.
- Leftover APKs are now split: APKs of apps that are already installed (green) and APKs that are not installed
  or newer than the installed app (yellow, unticked).
- Leftover app folders ask for confirmation first, because they are removed permanently.
- Shared PathGuard (no symlinks, inside the allowed roots) for Cleaner and Trash.
- Three themes defined (Terang, Gelap, AMOLED) with contrast tests; not yet applied to the screens.
- Home screen widget "Ruang bebas": free space, usage bar, and an Open button. It refreshes every 30 minutes and
  after every clean, restore, or trash-empty. It never deletes anything.
- Quick Settings tile "Bersihkan": opens Starshore on the Bersihkan tab and scans. Deleting still needs a tap in
  the app (Bersihkan aman); the tile never cleans by itself.
- tools/gfxinfo.sh: measures jank with dumpsys gfxinfo (reset, use the app, check; passes at 5% jank or less).
- New Shorekeeper look: navy night, ice blue, butterfly gold (Shore palette, contrast tested). Gold primary
  buttons with dark text, outlined secondary buttons, gold active tab. New art (banner, background, onboarding)
  from docs/art; images are decoded at screen size, not full resolution.
- Slimmer header: banner 96 dp, one row with logo, title, and a single mode chip (the duplicate mode text is gone).
- Tab content no longer inherits the scroll position of the previous tab.
- Bersihkan tab: one short line plus an "Apa yang aman?" dialog instead of a wall of text; big headline with the
  amount that can be freed.
- Animations driven by Choreographer (they keep running when the system animation scale is 0): tab change,
  button press, headline count-up. They only change alpha, translation, and scale.
- Kompres tab: search by name or folder, sort (Terbaru, Terbesar, Nama; remembered), folder chips, a list that
  scrolls on its own and opens 50 at a time, rows with thumbnail, name, folder, size, and date. Tap a row to select,
  long-press to play. Settings are folded into one summary line with an Atur button.
- Sticky primary action at the bottom of every tab (Pindai or Bersihkan aman, Preview and Kompres N video, Analisis).
- Trash contents per file with Pulihkan and days left.
- Three-card onboarding on first launch (Bersihkan, Kompres, Aman) with a Lewati button.
- Plainer wording: Hemat ruang (HEVC), Paling kompatibel (H.264), Ukuran hasil, Rapikan penyimpanan.
- Scan results appear one after another; the header fades in.
- Own dialogs (Sheet) in the Shorekeeper style replace every system AlertDialog, so their animation also runs
  when the system animation scale is 0. The back button closes them. File lists show name, folder, and size per row
  instead of one wall of paths.
- The app now scans automatically when opened (cleaning scan first, then the video list), with a pulsing title and a
  sweeping gold bar while it works. Nothing is deleted automatically.
- Asks the display for its highest refresh rate (up to 120 Hz) at the same resolution; 60 Hz panels are left alone.
  Animations are time-based, so they follow the real frame rate.
- Animation engine: looping animations (pulse, sweep), card pop-in with a small overshoot, new easings.
- First Rust step: video list search, sort, and folder chips now run in Rust (rust/starshore-core). The screens
  stay Kotlin and nothing looks different. If the library is missing or a call fails, the old Kotlin code is used.
  Results are identical (golden file made from the Kotlin code, random parity tests through real JNI).
- The APK now carries a native library for arm64-v8a only, aligned to 16 KB. It installs only on 64-bit ARM phones.
- CI builds and tests the Rust crate, checks the library (ELF, 16 KB, JNI symbols) and the APK (size at most 2 MiB).
- JVM unit tests (Trash, PathGuard, Rules, Theme, Format) run in CI before the build.

## v1.0.0 (first release)

- Scan shared storage, show the list with sizes, and let you tick what to delete.
- Duplicates are matched by file content; one original per group always stays.
- Clean temp files, logs, thumbnails, cache folders, gallery trash, leftover APKs, empty folders.
- Compress video with the hardware encoder, by bitrate up to 90 percent of the original or by target size.
- Keep the original audio, shrink it to 64 kbps, or drop the audio track.
- Slide between original and compressed video, plus a 5 second preview before compressing.
- The Batal button stops a running compression and keeps what is already done.
- Clean app cache under Android/data and Android/media.
- With Shizuku or root: leftovers of uninstalled apps, internal cache, system logs, and TRIM.
- No internet permission, no ads, no data leaving the device.

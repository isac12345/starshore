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

# Starshore

Clean up junk on your phone, shrink video files, and see free space from your home screen. No internet, no ads.

**[Download APK](../../releases/latest)**

Android 7.0+ - no ads - no internet

## Features

| | |
|---|---|
| **Scan** | Lists what it found with sizes. You tick what to delete, then press Bersihkan. |
| **Duplicates** | Matched by file content, not by name. One original per group is always kept. |
| **Junk** | Temp files, logs, thumbnails, cache folders, gallery trash, leftover APKs, empty folders. |
| **Compress** | Hardware encoder, with a bitrate up to 90 percent of the original or a target size. |
| **Video list** | Search by name or folder, sort by newest, largest, or name, and jump between folders with chips. Long lists open 50 at a time. |
| **Trash** | Cleaned files go to the Trash for 7 days. See them one by one and restore a single file, or restore all. |
| **Widget and tile** | Home-screen widget with free space and a Clean button, plus a Quick Settings tile that opens the app and scans. It never deletes by itself. |
| **First run** | A short 3-card introduction in plain language. Animations also keep working when system animation scale is off. |
| **Audio** | Keep the original audio, shrink it to 64 kbps, or drop it. |
| **Compare** | Slide between the original and the compressed video, with a 5 second preview. |
| **Cancel** | The Batal button stops a running compression and keeps what is already done. |
| **Clean cache** | App cache under Android/data and Android/media. |
| **With Shizuku or root** | Leftover folders of uninstalled apps, internal app cache, system logs (logcat, ANR, tombstone), and TRIM. |

## Install

1. Download the latest APK on the [Releases](../../releases) page.
2. Open the APK file and allow installation from this source.
3. Open Starshore and grant file access when Android asks.

## Permissions

| Permission | Why Starshore needs it |
|---|---|
| `MANAGE_EXTERNAL_STORAGE` | Reads and deletes files anywhere in shared storage, and reads videos for compression. Android 11 and newer always ask you on a settings screen. |
| `READ_EXTERNAL_STORAGE` and `WRITE_EXTERNAL_STORAGE` | Older Android only, up to Android 12. Not used on Android 13 and newer. |
| `QUERY_ALL_PACKAGES` | Finds out which apps are no longer installed, so their leftover folders can be listed. |
| `moe.shizuku.manager.permission.API_V23` | Shizuku access. Used to clean cache inside other apps without root. |
| `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_DATA_SYNC` | Keeps compression alive with the screen off. A foreground notification is shown while it runs. |
| `WAKE_LOCK` | Stops the phone from sleeping during a long compression. Released when done. |
| `POST_NOTIFICATIONS` | The progress notification on Android 13 and newer. |

## Warnings

- Files you clean (duplicates, temp files, leftover APKs, big files from Analisis, originals after a
  compress) go to the Starshore Trash for 7 days and can be restored from the Bersihkan tab. Space is only
  freed once the Trash is emptied (manually, or automatically after 7 days).
- These are still permanent: app cache, leftovers of uninstalled apps (asked to confirm first), and empty folders.
- "Bersihkan aman" only picks green items: temp files and logs, leftover APKs of apps that are already
  installed, empty folders, and app cache. Duplicates, app leftovers, APKs that are not installed, logs and
  TRIM are never ticked for you.
- Read the list first. If you are not sure about an item, do not tick it.
- Compressing only moves the original to the Trash when you tap Asli ke Sampah. A result that is not
  smaller is discarded and the original is kept.
- Without Shizuku or root, the app only cleans cache under `Android/data` and `Android/media`.

## Privacy

- No internet permission, so nothing leaves the device.
- No analytics, no tracking, no server.
- Scanning happens on the device. The result list is shown only inside the app.

## Limitations

- Cleaning inside other apps needs Shizuku or root.
- Not tested on every phone. Some ROMs block TRIM or system log access; when that happens Starshore says
  it was skipped instead of failing.
- Release APKs are signed with the project key, while CI artifacts from a normal push are debug-signed.

## Widget and quick tile

- Add the widget "Ruang bebas" from the home screen widget list: free space, usage bar, and a button that opens the app.
- Add the "Bersihkan" tile from the Quick Settings editor. Tapping it opens the Bersihkan tab and scans.
  It never deletes by itself.

## Measuring smoothness

Run from adb shell (or any shell that may call `dumpsys`):

    sh tools/gfxinfo.sh reset
    # use the app for 30-60 seconds: scroll, switch tabs, scan
    sh tools/gfxinfo.sh check        # passes at 5% jank or less, needs at least 100 frames

`sh tools/test-gfxinfo.sh` tests the script itself with fake `dumpsys` output.

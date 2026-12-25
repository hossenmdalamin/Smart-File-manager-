# Smart File Manager

Offline-first Android file manager, **App Media Hub**, system **Media Picker**, and **Auto-Watermark** utility built with Kotlin & Jetpack Compose.

> Current version: **v1.4.0** (`versionCode 4`) · Package: `com.alamin.smartmediapicker` · **No internet permission**

## Features

- **Home Dashboard:** Storage usage breakdown, mounted SD Card / USB OTG detection, Categories (`Images`, `Videos`, `Audio`, `Docs`, `Archives`, `APKs`), Collections (`Starred`, `Safe Folder`, `Trash`, `Large Files`), Quick App Media strip, and Pinned Folders.
- **App Media Hub (`Apps`):** Auto-detects media from WhatsApp, WA Business, Telegram, Facebook, Messenger, Instagram, TikTok, Snapchat, CapCut, imo, Viber, SHAREit, Bluetooth, Screenshots, Screen Recorder, Downloads, and other `Android/media/` or media subfolders, with real app icons (`QUERY_ALL_PACKAGES`) and sub-filters (`Images`, `Videos`, `Audio`, `Docs`, `Sent`, `Statuses`, `Stickers/GIF`). Includes `+ SAF Folder` picker for custom folders.
- **Dual Folder Modes & Separate Sorting:**
  - `All Folders` (flat view of every folder) and `File System` (nested directory tree with interactive path breadcrumb).
  - Independent **Folder Sort** (`Path A–Z / Z–A`, `Name`, `Count`, `Size`, `Modified`) and **File Sort** (`Newest`, `Oldest`, `Name`, `Size`, `File Type`).
  - Persistent Grid/List layouts, custom folder icons/colors/photos, Hidden Files toggle, `Create Folder`, and `Create Text File`.
- **File Operations & Archives:** `Copy`, `Move`, `Rename`, `Batch Rename` (with live preview), `Compress to ZIP`, `Inspect ZIP`, `Extract ZIP` (Zip-Slip protected), `Starred / Favorites`, `Color Labels`, `Saved Searches`, Date/Size filters, and `MD5 / SHA-256` checksums in File Properties.
- **Temporary Trash (30-day auto-expiry):** Moves items safely to `.SmartFileManagerTrash` with restore support, countdown badges, manual permanent delete confirmation, and automatic cleanup of entries older than 30 days on app launch.
- **Safe Folder (PIN + Fingerprint):** App-private vault protected by salted SHA-256 4–6 digit PIN and optional Android Biometric/Fingerprint unlock (`androidx.biometric:1.4.0`).
- **Auto-Watermark & System Picker:** Works as an Android `GET_CONTENT` / `PICK` provider and direct sharer. When enabled, stamps a temporary copy (Text, Logo, or Both, 5 positions, 3 styles, size/opacity sliders, live preview) without modifying original files.
- **Google Files-style Settings:** Theme (`System / Light / Dark`), default start tab, file extensions toggle, WhatsApp `.Statuses` toggle, Trash confirmation, Large File threshold, permissions status, SAF folder manager, and app cache cleaner.

## Privacy & Android Notes

- Requires **no `INTERNET` permission** — all indexing, hashing, watermarking, and vaulting run locally on device.
- On Android 11–16, `MANAGE_EXTERNAL_STORAGE` unlocks `Android/media/` and full file management, while `Android/data/` and `Android/obb/` remain restricted by Android Scoped Storage.

## Build

```bash
./gradlew assembleDebug --console=plain
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`

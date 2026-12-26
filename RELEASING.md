# Release Signing & Update Publishing Guide

This document describes how to sign **Smart File Manager** (`com.alamin.smartmediapicker`) safely and how to format GitHub Releases so the in-app updater works reliably.

---

## 1. Configure Your Existing Release Signing Key

Release builds **never** fall back to the debug signing key. Debug builds (`./gradlew assembleDebug`) and unit tests (`./gradlew testDebugUnitTest`) work without any signing setup.

To build a signed release APK (`./gradlew assembleRelease`), provide these four values using **one** of the options below (never commit real values):

- `RELEASE_STORE_FILE` — path to your existing `.jks` / `.keystore` file (absolute, or relative to the repo root)
- `RELEASE_STORE_PASSWORD` — keystore password
- `RELEASE_KEY_ALIAS` — alias of your signing key inside the keystore
- `RELEASE_KEY_PASSWORD` — key password

### Option A: Local `keystore.properties` (recommended on your computer)

```bash
cp keystore.properties.example keystore.properties
```

Edit `keystore.properties` (already ignored by `.gitignore`) with your real path and credentials.

### Option B: User Gradle properties (`~/.gradle/gradle.properties`)

Add the same four keys to `~/.gradle/gradle.properties` outside the repository.

### Option C: Environment variables (CI / terminal)

```bash
export RELEASE_STORE_FILE="/path/to/your-existing-key.jks"
export RELEASE_STORE_PASSWORD="..."
export RELEASE_KEY_ALIAS="..."
export RELEASE_KEY_PASSWORD="..."
./gradlew assembleRelease --console=plain
```

> **Security Warning about JSON Key Backups**
>
> An encrypted JSON backup containing fields like `PBKDF2-SHA256`, `AES-256-GCM`, `salt`, `iv`, `data`, and `publicKey` is **not** automatically an Android `.jks` / `.keystore` file. Do **not** commit it to this repository or assume it can sign APKs without verifying its format and private-key contents separately.

---

## 2. Verify Signing Certificate Compatibility Before Publishing

Android only allows updating an already-installed app when the new APK has:
1. The same `applicationId` (`com.alamin.smartmediapicker`),
2. A strictly higher numeric `versionCode`, and
3. The **same signing certificate** (or a valid Android APK signature rotation lineage).

Compare the SHA-256 certificate fingerprint of the currently installed/original APK with your newly built release APK:

```bash
# Inspect the original/installed APK (or pull base.apk with adb)
apksigner verify --print-certs path/to/original-installed.apk

# Inspect the newly built release APK
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

Confirm both outputs print the exact same `Signer #1 certificate SHA-256 digest`. A newly generated, unrelated key **cannot** update an existing installation without uninstalling first (which deletes user data).

*(For reference, debug APKs built in AntiGem/Termux are signed by Android's local debug certificate, which differs between machines unless the same `debug.keystore` is used.)*

---

## 3. Release Asset & Checksum Naming Conventions

Before creating a GitHub Release:
1. Increment `versionCode` (strictly greater than the previously published release) and update `versionName` in `app/build.gradle.kts`.
2. Build and sign APK(s) with your existing key.
3. Name APK assets clearly by ABI so devices select the right architecture:
   - `Smart-File-Manager-v<versionName>-arm64-v8a.apk` (also matches `arm64`)
   - `Smart-File-Manager-v<versionName>-armeabi-v7a.apk` (also matches `armv7`)
   - `Smart-File-Manager-v<versionName>-x86_64.apk`
   - `Smart-File-Manager-v<versionName>-x86.apk`
   - `Smart-File-Manager-v<versionName>-universal.apk` (used as fallback when no exact ABI match exists)

### SHA-256 Checksum Asset (Fallback Verification)

The in-app updater **prefers GitHub's built-in `digest` (`sha256:...`)** metadata on each release asset. If unavailable, it looks for a matching checksum asset in the same release:
- `<assetName>.sha256` (preferred), e.g., `Smart-File-Manager-v1.4.2-arm64-v8a.apk.sha256`
- `<assetName>.sha256.txt` / `<assetName>.sha256sum`
- `SHA256SUMS.txt` / `checksums.sha256`

Generate one with:

```bash
sha256sum Smart-File-Manager-v1.4.2-arm64-v8a.apk > Smart-File-Manager-v1.4.2-arm64-v8a.apk.sha256
```

If both GitHub's `digest` and an `update-metadata.json` checksum are present and disagree, the updater rejects the download. When GitHub's `digest` is absent, the updater fetches the matching `.sha256` checksum asset as a fallback (and cross-checks it against `update-metadata.json` if present). If **no** trusted checksum is available, the updater refuses to install the APK.

---

## 4. Recommended Release Metadata Asset: `update-metadata.json`

Upload an optional `update-metadata.json` asset alongside your APKs so the updater compares exact numeric Android `versionCode` values instead of falling back to tag parsing:

```json
{
  "schemaVersion": 1,
  "packageName": "com.alamin.smartmediapicker",
  "versionCode": 6,
  "versionName": "1.4.2",
  "assets": [
    {
      "name": "Smart-File-Manager-v1.4.2-arm64-v8a.apk",
      "abi": "arm64-v8a",
      "sha256": "<64-char-lowercase-sha256-hex>"
    }
  ]
}
```

If `update-metadata.json` is omitted, the updater checks for a line like `versionCode: 6` in the release body, and finally falls back to numeric dotted version comparison on `tag_name` vs `versionName`.

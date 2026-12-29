# Release Signing & Update Publishing Guide

This guide prepares signed **Smart File Manager** APKs for `com.alamin.smartmediapicker` and formats GitHub Release assets for the in-app updater.

## 1. Configure local signing

Release builds do not silently fall back to the debug signing key. Keep the keystore and all passwords outside Git; never upload them to GitHub.

Set these four values in the untracked, gitignored `keystore.properties` file:

- `RELEASE_STORE_FILE` — absolute path to the local `.jks` / `.keystore`
- `RELEASE_STORE_PASSWORD` — keystore password
- `RELEASE_KEY_ALIAS` — key alias
- `RELEASE_KEY_PASSWORD` — key password

The repository includes `keystore.properties.example` as a template. Do not commit the real `keystore.properties` or the keystore file.

### Important: existing Debug Key versus production key

Android app updates require the same package name, a higher numeric versionCode, and the same signing certificate (or a valid signing-certificate rotation lineage).

If an already-installed copy was signed with the AntiGem/Termux Android Debug Key, reusing that exact same key is the practical way to preserve update compatibility for that installation. This is a compatibility measure, **not a production signing recommendation**. Debug keys are not appropriate as a long-term public production signing identity. Switching to a different production key later will prevent ordinary in-place updates unless a supported signing-key rotation is configured; uninstalling first removes local app data.

Before publishing, compare the SHA-256 signer fingerprint of the installed/original APK and every newly built APK:

```bash
apksigner verify --print-certs path/to/original-installed.apk
apksigner verify --print-certs path/to/new-release.apk
```

The signer certificate SHA-256 digests must match exactly.

## 2. Build the five APK variants locally

The Android Gradle configuration creates APKs for:

- `arm64-v8a`
- `armeabi-v7a`
- `x86_64`
- `x86`
- `universal` (fallback containing all supported ABIs)

Build and run the unit tests from the repository root:

```bash
./gradlew clean testDebugUnitTest assembleRelease --console=plain
```

The signed Gradle outputs should appear under `app/build/outputs/apk/release/`. Do not publish if the build or tests fail.

## 3. Package release assets and checksums

After a successful signed Release build, run:

```bash
bash scripts/package-release.sh
```

The script reads `versionName` and `versionCode` from `app/build.gradle.kts`, copies the five signed APKs, and calculates checksums from the final APK bytes. It creates:

```text
release-assets/v<versionName>/
  Smart-File-Manager-v<versionName>-arm64-v8a.apk
  Smart-File-Manager-v<versionName>-arm64-v8a.apk.sha256
  Smart-File-Manager-v<versionName>-armeabi-v7a.apk
  Smart-File-Manager-v<versionName>-armeabi-v7a.apk.sha256
  Smart-File-Manager-v<versionName>-x86_64.apk
  Smart-File-Manager-v<versionName>-x86_64.apk.sha256
  Smart-File-Manager-v<versionName>-x86.apk
  Smart-File-Manager-v<versionName>-x86.apk.sha256
  Smart-File-Manager-v<versionName>-universal.apk
  Smart-File-Manager-v<versionName>-universal.apk.sha256
  update-metadata.json
  SHA256SUMS.txt
```

The script intentionally stops if that version's output folder already exists, to avoid silently mixing old and new APKs. Move or remove the old folder before packaging again.

## 4. Publish the GitHub Release

Create a **stable** GitHub Release with tag `v<versionName>` (for this build: `v1.6.2`). Include a release-note line with the exact numeric version code, for example:

```text
versionCode: 9
```

Upload every file inside `release-assets/v<versionName>/` as a release asset. Do not upload the keystore or `keystore.properties`.

The in-app updater prefers GitHub's built-in asset digest (`sha256:...`). If unavailable, it supports the matching `<apk-name>.sha256` asset and `update-metadata.json`. If trusted checksums are missing or disagree, the updater blocks installation.

## 5. Metadata format

The packaging script generates `update-metadata.json` using the actual SHA-256 digest of each packaged APK. Its structure is:

```json
{
  "schemaVersion": 1,
  "packageName": "com.alamin.smartmediapicker",
  "versionCode": 9,
  "versionName": "1.6.2",
  "assets": [
    {
      "name": "Smart-File-Manager-v1.6.2-arm64-v8a.apk",
      "abi": "arm64-v8a",
      "sha256": "<64-character-lowercase-sha256-hex>"
    }
  ]
}
```

The real generated file contains one entry for each of the four ABI-specific APKs and the universal APK. Do not hand-edit its hashes after packaging.

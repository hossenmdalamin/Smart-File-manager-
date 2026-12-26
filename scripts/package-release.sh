#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APP_GRADLE="$ROOT_DIR/app/build.gradle.kts"
APK_DIR="$ROOT_DIR/app/build/outputs/apk/release"

VERSION_NAME="$(sed -nE 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"([^"]+)".*/\1/p' "$APP_GRADLE" | head -n 1)"
VERSION_CODE="$(sed -nE 's/^[[:space:]]*versionCode[[:space:]]*=[[:space:]]*([0-9]+).*/\1/p' "$APP_GRADLE" | head -n 1)"
PACKAGE_NAME="com.alamin.smartmediapicker"

if [[ -z "$VERSION_NAME" || -z "$VERSION_CODE" ]]; then
    echo "ERROR: Could not read versionName/versionCode from app/build.gradle.kts." >&2
    exit 1
fi

if ! command -v sha256sum >/dev/null 2>&1; then
    echo "ERROR: sha256sum is required. Install coreutils and try again." >&2
    exit 1
fi

OUT_DIR="$ROOT_DIR/release-assets/v$VERSION_NAME"
if [[ -e "$OUT_DIR" ]]; then
    echo "ERROR: $OUT_DIR already exists. Move or remove that folder before packaging again." >&2
    exit 1
fi

mkdir -p "$OUT_DIR"

copy_apk() {
    local abi="$1"
    local gradle_name="$2"
    local release_name="Smart-File-Manager-v${VERSION_NAME}-${abi}.apk"
    local source="$APK_DIR/$gradle_name"

    if [[ ! -s "$source" ]]; then
        echo "ERROR: Expected signed APK not found: $source" >&2
        exit 1
    fi

    cp "$source" "$OUT_DIR/$release_name"
    echo "Packaged: $release_name"
}

copy_apk "arm64-v8a" "app-arm64-v8a-release.apk"
copy_apk "armeabi-v7a" "app-armeabi-v7a-release.apk"
copy_apk "x86_64" "app-x86_64-release.apk"
copy_apk "x86" "app-x86-release.apk"
copy_apk "universal" "app-universal-release.apk"

# Generate updater-compatible per-APK checksum assets.
for apk in "$OUT_DIR"/*.apk; do
    name="$(basename "$apk")"
    (cd "$OUT_DIR" && sha256sum "$name" > "$name.sha256")
done

# Build metadata from the exact packaged APK bytes, not from source placeholders.
metadata_tmp="$OUT_DIR/update-metadata.json.tmp"
{
    printf '{\n'
    printf '  "schemaVersion": 1,\n'
    printf '  "packageName": "%s",\n' "$PACKAGE_NAME"
    printf '  "versionCode": %s,\n' "$VERSION_CODE"
    printf '  "versionName": "%s",\n' "$VERSION_NAME"
    printf '  "assets": [\n'

    first=1
    for entry in \
        "arm64-v8a:Smart-File-Manager-v${VERSION_NAME}-arm64-v8a.apk" \
        "armeabi-v7a:Smart-File-Manager-v${VERSION_NAME}-armeabi-v7a.apk" \
        "x86_64:Smart-File-Manager-v${VERSION_NAME}-x86_64.apk" \
        "x86:Smart-File-Manager-v${VERSION_NAME}-x86.apk" \
        "universal:Smart-File-Manager-v${VERSION_NAME}-universal.apk"; do
        abi="${entry%%:*}"
        name="${entry#*:}"
        digest="$(sha256sum "$OUT_DIR/$name" | awk '{print $1}')"
        if [[ "$first" -eq 0 ]]; then
            printf ',\n'
        fi
        printf '    {"name": "%s", "abi": "%s", "sha256": "%s"}' "$name" "$abi" "$digest"
        first=0
    done

    printf '\n  ]\n'
    printf '}\n'
} > "$metadata_tmp"
mv "$metadata_tmp" "$OUT_DIR/update-metadata.json"

(
    cd "$OUT_DIR"
    sha256sum ./*.apk > SHA256SUMS.txt
)

echo
echo "Release assets created successfully:"
echo "$OUT_DIR"
printf 'Version: %s (versionCode %s)\n' "$VERSION_NAME" "$VERSION_CODE"
echo "Includes 5 APKs, 5 individual .sha256 files, update-metadata.json, and SHA256SUMS.txt."

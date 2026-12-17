#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C

android_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
repo_dir="$(cd -- "$android_dir/../.." && pwd)"
sdk_dir="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
: "${sdk_dir:?Set ANDROID_HOME or ANDROID_SDK_ROOT to the Android SDK directory}"
build_tools="$sdk_dir/build-tools/34.0.0"
apk="$android_dir/app/build/outputs/apk/native/debug/app-native-debug.apk"
artifact_dir="$android_dir/build/ci-apk"

test -s "$apk"
metadata="$("$build_tools/aapt" dump badging "$apk")"
printf '%s\n' "$metadata"
if ! grep -q "^package: name='com\.learningos\.quiz\.debug\.features\.motion\.sidebyside' " <<< "$metadata" ||
   ! grep -q "^application-label:'Learning OS Quiz" <<< "$metadata" ||
   ! grep -qx 'application-debuggable' <<< "$metadata"; then
  printf '%s\n' "Unexpected package, label or build type for the native Debug APK." >&2
  exit 1
fi

signature="$("$build_tools/apksigner" verify --verbose --print-certs "$apk")"
printf '%s\n' "$signature"
grep -qx 'Verified using v2 scheme (APK Signature Scheme v2): true' <<< "$signature"

mkdir -p "$artifact_dir"
cp -- "$apk" "$artifact_dir/Learning-OS-Quiz-Flow-V2.1.2-Side-by-Side.apk"
printf '%s\n' "$metadata" > "$artifact_dir/APK-METADATA.txt"
printf '%s\n' "$signature" > "$artifact_dir/APK-SIGNATURE.txt"
cp -- "$repo_dir/LICENSE" "$repo_dir/THIRD_PARTY_NOTICES.md" "$artifact_dir/"
cp -R -- "$repo_dir/LICENSES" "$artifact_dir/"
git -C "$repo_dir" rev-parse HEAD > "$artifact_dir/SOURCE-COMMIT.txt"
cd -- "$artifact_dir"
sha256sum Learning-OS-Quiz-Flow-V2.1.2-Side-by-Side.apk > SHA256SUMS.txt
cat SHA256SUMS.txt

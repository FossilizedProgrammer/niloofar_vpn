#!/usr/bin/env bash
set -euo pipefail

# Cross-builds the NullDPI engine (Go) for Android and drops it into jniLibs as
# libnulldpi.so. The app exec's it from nativeLibraryDir like every other
# engine: the .so suffix is what lets Android extract it as an executable
# native library.
#
# GOOS=android is required, not GOOS=linux: Android refuses to exec a binary
# whose ELF interpreter is the desktop loader, and its PIE requirement rules
# out a fixed-address ET_EXEC. The NDK clang is only the cgo linker for the Go
# runtime; NullDPI itself is pure Go.
#
# Usage:
#   ./tools/nulldpi/build-android.sh
#   NULLDPI_SRC=/path/to/nulldpi ./tools/nulldpi/build-android.sh
#
# Defaults to a sibling nulldpi checkout and the newest NDK under the SDK in
# local.properties. GO, NULLDPI_SRC and ANDROID_NDK_HOME override those.
# After replacing the binary run ./tools/build-apks.sh --update-manifest and
# ./tools/build-apks.sh --check.

cd "$(dirname "$0")/../.."
PROJECT=$PWD
SRC=${NULLDPI_SRC:-$PROJECT/../nulldpi}
GO=${GO:-go}
OUT=$PROJECT/app/src/main/jniLibs
GRADLE_FILE=$PROJECT/app/build.gradle.kts

[ -s "$SRC/main.go" ] || {
    printf 'NullDPI sources not found: %s\n' "$SRC" >&2
    printf 'Point NULLDPI_SRC at a nulldpi checkout before running this.\n' >&2
    exit 1
}
command -v "$GO" >/dev/null 2>&1 || {
    printf 'Go toolchain not found: %s\n' "$GO" >&2
    exit 1
}

MIN_SDK=$(sed -nE 's/^[[:space:]]*minSdk = ([0-9]+).*/\1/p' "$GRADLE_FILE")
[[ "$MIN_SDK" =~ ^[0-9]+$ ]] || {
    printf 'Could not read minSdk from %s\n' "$GRADLE_FILE" >&2
    exit 1
}

if [ -z "${ANDROID_NDK_HOME:-}" ]; then
    SDK_DIR=$(sed -nE 's/^sdk\.dir=//p' "$PROJECT/local.properties" 2>/dev/null | tail -n 1)
    SDK_DIR=${SDK_DIR:-${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}}
    [ -n "$SDK_DIR" ] && [ -d "$SDK_DIR/ndk" ] &&
        ANDROID_NDK_HOME=$(find "$SDK_DIR/ndk" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1)
fi
[ -n "${ANDROID_NDK_HOME:-}" ] && [ -d "$ANDROID_NDK_HOME" ] || {
    printf 'No Android NDK found. Set ANDROID_NDK_HOME or install one under the SDK.\n' >&2
    exit 1
}
TOOLCHAIN="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"

build() {
    local abi=$1 arch=$2 cc=$3 goarm=${4:-}
    printf 'Building NullDPI for %s...\n' "$abi"
    (
        cd "$SRC"
        env CGO_ENABLED=1 GOOS=android GOARCH="$arch" ${goarm:+GOARM=$goarm} \
            CC="$TOOLCHAIN/$cc$MIN_SDK-clang" \
            "$GO" build -trimpath -buildvcs=false -buildmode=pie \
            -ldflags='-s -w -extldflags=-Wl,-z,max-page-size=16384' \
            -o "$OUT/$abi/libnulldpi.so" .
    )
    ls -l "$OUT/$abi/libnulldpi.so"
}

build armeabi-v7a arm armv7a-linux-androideabi 7
build arm64-v8a arm64 aarch64-linux-android

printf '%s\n' \
    'Done. Record the new hashes with ./tools/build-apks.sh --update-manifest,' \
    'then verify the tree with ./tools/build-apks.sh --check.'

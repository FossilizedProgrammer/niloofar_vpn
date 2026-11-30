#!/bin/sh
# Cross-builds the Lantern proxy (lantern-core/cmd/lantern-proxy of the fork
# checkout) for Android and drops it into jniLibs as liblantern.so. The source
# checkout is never written to: the tree is copied to a scratch directory and
# the servers-json.patch is applied there (see the file for what it adds).
#
# Engine notes (all learned the hard way, same as the other cores):
#   - The binary must carry the novpn tag, or it refuses to run at all: without
#     it radiance builds its TUN inbound and the command aborts with "built
#     without the novpn tag". The remaining tags are the ones the fork's own
#     build.sh passes.
#   - CGO_ENABLED=1 with the NDK clang as CC, exactly like libffvpn.so: pure-Go
#     DNS dies on Android (no /etc/resolv.conf), and outline-sdk's unix resolver
#     pulled in by radiance is cgo-only anyway.
#   - The result is renamed to .so so the package installer marks it executable;
#     the app execs it from nativeLibraryDir.
#   - First build downloads the toolchain go.mod asks for (GOTOOLCHAIN) and the
#     module graph, which takes a while; later builds are incremental.
set -e

case "${1:-}" in
    -h|--help)
        printf '%s\n' \
            'Usage: ./tools/lantern/build-android.sh' \
            'Rebuilds only the Lantern native engine for ARM32 and ARM64.' \
            'Use ./tools/build-apks.sh to package the complete multicore app.' \
            'Defaults: the fork checkout at /home/me/Music/2 and SDK NDK 26.3.11579264.' \
            'Optional overrides: LANTERN_SRC, ANDROID_HOME, ANDROID_NDK_HOME, NDKROOT.'
        exit 0
        ;;
esac
[ "$#" -eq 0 ] || { printf '%s\n' 'Unexpected arguments; use --help.' >&2; exit 2; }

HERE=$(cd "$(dirname "$0")" && pwd)
PROJECT=$(cd "$HERE/../.." && pwd)
SRC=${LANTERN_SRC:-/home/me/Music/2}
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
if [ -z "$SDK" ] && [ -f "$PROJECT/local.properties" ]; then
    SDK=$(sed -n 's/^sdk.dir=//p' "$PROJECT/local.properties")
fi
NDKROOT=${NDKROOT:-${ANDROID_NDK_HOME:-${SDK:+$SDK/ndk/26.3.11579264}}}
NDK=$NDKROOT/toolchains/llvm/prebuilt/linux-x86_64/bin
API=26
OUT=$PROJECT/app/src/main/jniLibs
TAGS="with_gvisor,with_quic,with_wireguard,with_utls,with_grpc,novpn"

[ -s "$SRC/go.mod" ] || { printf 'Lantern fork sources not found: %s\n' "$SRC" >&2; exit 1; }
[ -s "$SRC/third_party/radiance/go.mod" ] || { printf 'Vendored radiance not found under %s/third_party\n' "$SRC" >&2; exit 1; }
[ -n "$NDKROOT" ] || { printf '%s\n' 'Android SDK not found; configure sdk.dir in local.properties.' >&2; exit 1; }
for tool in armv7a-linux-androideabi26-clang aarch64-linux-android26-clang llvm-strip; do
    [ -x "$NDK/$tool" ] || { printf 'Missing NDK tool: %s\n' "$NDK/$tool" >&2; exit 1; }
done
for tool in go patch tar; do
    command -v "$tool" >/dev/null 2>&1 || { printf 'Missing build tool: %s\n' "$tool" >&2; exit 1; }
done

# A fresh copy prevents stale sources and patches from leaking into a rebuild.
# Only what the module build reads is copied: the module files plus the source
# trees the replace directives and imports reach into — not the Flutter app or
# the platform wrappers around the checkout.
SCRATCH=$(mktemp -d "${TMPDIR:-/tmp}/niloofar-lantern.XXXXXX")
trap 'rm -rf "$SCRATCH"' 0
trap 'exit 1' HUP INT TERM
printf 'Copying %s to %s\n' "$SRC" "$SCRATCH"
for part in go.mod go.sum lantern-core third_party protos; do
    if [ -e "$SRC/$part" ]; then
        (cd "$SRC" && tar -cf - "$part") | (cd "$SCRATCH" && tar xf -)
    fi
done
for patch in servers-json; do
    echo "Applying $patch.patch"
    (cd "$SCRATCH" && patch -p1 -i "$HERE/$patch.patch")
done

VERSION=$(cd "$SRC" && git describe --tags --always --dirty 2>/dev/null || echo dev)

# Pin the toolchain to the go.mod line, like the fork's own Makefile does:
# sing-box linknames into the os package's pidfd plumbing, which only links
# under the Go version the module was written against — "auto" resolving to an
# older local toolchain dies in the link with "invalid reference to
# os.checkPidfdOnce".
GO_VERSION_LINE=$(grep '^go ' "$SCRATCH/go.mod" | awk '{print "go" $2}')
[ -n "$GO_VERSION_LINE" ] || GO_VERSION_LINE=auto

build() {
    abi=$1
    goarch=$2
    prefix=$3
    goarm=$4
    echo "Building $abi"
    mkdir -p "$OUT/$abi"
    # CXX is as necessary as CC: radiance pulls in C++ packages (go-libutp)
    # whose #cgo flags carry -marm, which only the NDK wrapper understands —
    # a host g++ rejects it and the build dies before it starts.
    env GOOS=android GOARCH=$goarch CGO_ENABLED=1 \
        CC="$NDK/${prefix}${API}-clang" CXX="$NDK/${prefix}${API}-clang++" \
        ${goarm:+GOARM=$goarm} GOTOOLCHAIN="$GO_VERSION_LINE" \
        go build -C "$SCRATCH" -tags "$TAGS" -trimpath \
        -ldflags="-s -w -checklinkname=0 -X main.version=$VERSION-android -extldflags=-Wl,-z,max-page-size=16384" \
        -o "$OUT/$abi/liblantern.so.tmp" ./lantern-core/cmd/lantern-proxy
    "$NDK/llvm-strip" -o "$OUT/$abi/liblantern.so" "$OUT/$abi/liblantern.so.tmp"
    rm -f "$OUT/$abi/liblantern.so.tmp"
    ls -l "$OUT/$abi/liblantern.so"
}

build armeabi-v7a arm armv7a-linux-androideabi 7
build arm64-v8a arm64 aarch64-linux-android

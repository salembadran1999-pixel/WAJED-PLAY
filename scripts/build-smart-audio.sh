#!/usr/bin/env bash
# Build only audio decoders and the official Media3 JNI bridge. No video decoder/encoder/network.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
: "${NDK:?Set ANDROID_NDK_HOME to NDK 28.2.13676358}"
[[ "$(uname -s)" == Linux ]] || { echo "Use Linux or GitHub Actions for the native build." >&2; exit 1; }
[[ -f "$NDK/build/cmake/android.toolchain.cmake" ]] || { echo "Invalid NDK path" >&2; exit 1; }
BIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
[[ -x "$BIN/aarch64-linux-android24-clang" ]] || { echo "NDK API 24 ARM64 compiler missing" >&2; exit 1; }
# The commit archive's checksum was calculated from the downloaded source.
REV=64f08760e20e4b48b5278f1cc1f8829f3c198f5c
SHA=208a9fa8baadd5d073c7cacd355236e62d33a6613418aa7aacdcd01fe00c8c8f
WORK="$ROOT/build/smart-audio"
SOURCE="$WORK/source"
ARCHIVE="$WORK/ffmpeg-${REV}.tar.gz"
OUT="$ROOT/app/build/generated/wajedAudio/jniLibs"
RELINK="$WORK/relink"
JOBS="${WAJED_AUDIO_JOBS:-$(nproc)}"
[[ "$JOBS" =~ ^[1-9][0-9]*$ ]] || exit 1
mkdir -p "$WORK" "$OUT" "$RELINK"
if [[ ! -f "$ARCHIVE" ]]; then
    curl --fail --location --retry 3 --output "$ARCHIVE.tmp" "https://codeload.github.com/FFmpeg/FFmpeg/tar.gz/$REV"
    mv "$ARCHIVE.tmp" "$ARCHIVE"
fi
printf '%s  %s\n' "$SHA" "$ARCHIVE" | sha256sum --check
mkdir -p "$SOURCE"
tar -xzf "$ARCHIVE" --strip-components=1 -C "$SOURCE"

DECODERS=aac,ac3,eac3,dca,truehd,mlp,mp1,mp2,mp3,vorbis,opus,flac,alac,amrnb,amrwb,pcm_mulaw,pcm_alaw
for abi in armeabi-v7a arm64-v8a x86 x86_64; do
    extra=()
    case "$abi" in
        armeabi-v7a) arch=arm; cpu=armv7-a; target=armv7a-linux-androideabi; extra+=(--extra-cflags="-march=armv7-a -mfloat-abi=softfp");;
        arm64-v8a) arch=aarch64; cpu=armv8-a; target=aarch64-linux-android;;
        x86) arch=x86; cpu=i686; target=i686-linux-android; extra+=(--disable-asm);;
        x86_64) arch=x86_64; cpu=x86-64; target=x86_64-linux-android; extra+=(--disable-asm);;
    esac
    BUILD="$WORK/ffmpeg-$abi"
    PREFIX="$WORK/install-$abi"
    JNI="$WORK/jni-$abi"
    mkdir -p "$BUILD" "$PREFIX" "$JNI" "$RELINK/$abi" "$OUT/$abi"
    (
        cd "$BUILD"
        "$SOURCE/configure" \
            --prefix="$PREFIX" --target-os=android --arch="$arch" --cpu="$cpu" --enable-cross-compile \
            --cc="$BIN/${target}24-clang" --cxx="$BIN/${target}24-clang++" --ld="$BIN/${target}24-clang" \
            --ar="$BIN/llvm-ar" --nm="$BIN/llvm-nm" --ranlib="$BIN/llvm-ranlib" --strip="$BIN/llvm-strip" \
            --enable-static --disable-shared --enable-pic --disable-symver \
            --disable-gpl --disable-nonfree --disable-version3 --disable-autodetect \
            --disable-everything --disable-programs --disable-doc --disable-network \
            --disable-avdevice --disable-avformat --disable-avfilter --disable-postproc --disable-swscale \
            --enable-avcodec --enable-avutil --enable-swresample --enable-decoder="$DECODERS" \
            --disable-v4l2-m2m --disable-vulkan "${extra[@]}"
        make -j"$JOBS"
        make install
    )
    cmake -S "$ROOT/native/wajed-audio" -B "$JNI" -G Ninja \
        -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
        -DANDROID_ABI="$abi" -DANDROID_PLATFORM=android-24 -DANDROID_STL=c++_static \
        -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON -DCMAKE_BUILD_TYPE=Release -DFFMPEG_PREFIX="$PREFIX"
    cmake --build "$JNI" --parallel "$JOBS"
    test -s "$JNI/libffmpegJNI.so"
    cp "$JNI/libffmpegJNI.so" "$OUT/$abi/"
    # Keep relinking material with the corresponding source for LGPL distribution.
    cp -a "$PREFIX/include" "$RELINK/$abi/"
    cp "$PREFIX"/lib/libavcodec.a "$PREFIX"/lib/libavutil.a "$PREFIX"/lib/libswresample.a "$RELINK/$abi/"
    cp "$BUILD/ffbuild/config.mak" "$BUILD/config.h" "$RELINK/$abi/"
    find "$JNI/CMakeFiles/ffmpegJNI.dir" -name '*.o' -exec cp '{}' "$RELINK/$abi/" ';'
    "$BIN/llvm-readelf" -h "$OUT/$abi/libffmpegJNI.so"
done
cp "$ARCHIVE" "$RELINK/"
cp "$SOURCE/COPYING.LGPLv2.1" "$SOURCE/LICENSE.md" "$RELINK/"
cp "$ROOT/native/wajed-audio/CMakeLists.txt" "$ROOT/native/wajed-audio/ffmpeg_jni.cc" "$ROOT/scripts/build-smart-audio.sh" "$RELINK/"
cp -a "$ROOT/app/src/main/java/androidx/media3/decoder/ffmpeg" "$RELINK/media3-audio-java"
cp "$ROOT/app/src/main/assets/wajed-licenses/media3-apache-2.0.txt" "$RELINK/"
echo "Smart Audio native libraries built. Relinking material: $RELINK"

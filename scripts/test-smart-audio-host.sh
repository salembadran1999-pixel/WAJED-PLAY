#!/usr/bin/env bash
# Build the exact selected decoders for the CI host and verify synthetic frames.
# This tests codec selection/decoding, not Android AudioTrack or device rendering.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SOURCE="${1:-$ROOT/build/smart-audio/source}"
BUILD="$ROOT/build/smart-audio/host-test"
DECODERS=aac,ac3,eac3,dca,truehd,mlp,mp1,mp2,mp3,vorbis,opus,flac,alac,amrnb,amrwb,pcm_mulaw,pcm_alaw
mkdir -p "$BUILD"
(
    cd "$BUILD"
    "$SOURCE/configure" --disable-everything --disable-programs --disable-doc --disable-network \
        --disable-autodetect --disable-x86asm --disable-avdevice --disable-avformat --disable-swscale \
        --disable-postproc --disable-avfilter --enable-avcodec --enable-avutil --enable-swresample \
        --disable-gpl --disable-nonfree --disable-version3 --enable-static --disable-shared --enable-pic \
        --enable-decoder="$DECODERS"
    make -j"${WAJED_AUDIO_JOBS:-$(nproc)}"
    cc -I"$SOURCE" -I"$BUILD" "$ROOT/scripts/tests/codec-smoke.c" \
        libavcodec/libavcodec.a libswresample/libswresample.a libavutil/libavutil.a -lm -lpthread -o codec-smoke
    ./codec-smoke "$ROOT/scripts/tests/ac3-tone.ac3" "$ROOT/scripts/tests/eac3-tone.eac3" "$ROOT/scripts/tests/mp2-tone.mp2"
)

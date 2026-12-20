#!/usr/bin/env python3
"""Verify the APK packages Smart Audio Java classes and 16 KiB-aligned ELF JNI for four ABIs."""
import struct
import sys
import zipfile
from pathlib import Path

ABI = {"armeabi-v7a": (1, 40), "arm64-v8a": (2, 183), "x86": (1, 3), "x86_64": (2, 62)}


def verify_elf(data, abi):
    assert data[:4] == b"\x7fELF", "Expected ELF library"
    klass, machine = ABI[abi]
    assert data[4] == klass and data[5] == 1, f"{abi}: ELF class/endian mismatch"
    assert struct.unpack_from("<H", data, 18)[0] == machine, f"{abi}: architecture mismatch"
    if klass == 2:
        offset = struct.unpack_from("<Q", data, 32)[0]
        size, count = struct.unpack_from("<HH", data, 54)
        alignment_offset, format_ = 48, "<Q"
    else:
        offset = struct.unpack_from("<I", data, 28)[0]
        size, count = struct.unpack_from("<HH", data, 42)
        alignment_offset, format_ = 28, "<I"
    load = 0
    for i in range(count):
        at = offset + i * size
        if struct.unpack_from("<I", data, at)[0] == 1:
            load += 1
            alignment = struct.unpack_from(format_, data, at + alignment_offset)[0]
            assert alignment >= 16384, f"{abi}: PT_LOAD alignment {alignment} < 16 KiB"
    assert load, f"{abi}: no loadable ELF segment"
    assert b"Java_androidx_media3_decoder_ffmpeg_FfmpegLibrary_ffmpegHasDecoder" in data, f"{abi}: JNI symbol missing"
    print(f"OK {abi}: ELF architecture, 16 KiB segments, JNI symbol")


def verify(apk):
    with zipfile.ZipFile(apk) as archive:
        for abi in ABI:
            verify_elf(archive.read(f"lib/{abi}/libffmpegJNI.so"), abi)
        dex = [archive.read(info) for info in archive.namelist() if info.startswith("classes") and info.endswith(".dex")]
        assert any(b"Landroidx/media3/decoder/ffmpeg/FfmpegAudioRenderer;" in d for d in dex)
        assert not any(b"Landroidx/media3/decoder/ffmpeg/ExperimentalFfmpegVideoRenderer;" in d for d in dex)
        for notice in ("smart-audio-notice.txt", "ffmpeg-lgpl-2.1.txt", "media3-apache-2.0.txt"):
            assert f"assets/wajed-licenses/{notice}" in archive.namelist(), f"Missing {notice}"
    print(f"Verified {apk}")


if __name__ == "__main__":
    assert len(sys.argv) == 2, "Pass APK path"
    verify(Path(sys.argv[1]))

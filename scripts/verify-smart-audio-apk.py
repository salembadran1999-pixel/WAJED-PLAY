#!/usr/bin/env python3
"""Verify the APK packages Smart Audio Java classes and 16 KiB-aligned ELF JNI for four ABIs."""
import struct
import subprocess
import tempfile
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
    # Media3 1.11.1 registers native methods dynamically in JNI_OnLoad.
    # Java_* symbols are not expected; require an exported, defined entry point.
    with tempfile.NamedTemporaryFile(suffix=".so") as library:
        library.write(data)
        library.flush()
        symbols = subprocess.check_output(
            ["readelf", "--dyn-syms", "--wide", library.name], text=True
        )
    exported = False
    for line in symbols.splitlines():
        fields = line.split()
        if (len(fields) >= 8 and fields[3] == "FUNC"
                and fields[4] in ("GLOBAL", "WEAK")
                and fields[5] in ("DEFAULT", "PROTECTED")
                and fields[6] != "UND" and fields[7] == "JNI_OnLoad"):
            exported = True
            break
    assert exported, f"{abi}: exported JNI_OnLoad missing"
    for name in (
        b"androidx/media3/decoder/ffmpeg/FfmpegLibrary",
        b"androidx/media3/decoder/ffmpeg/FfmpegAudioDecoder",
        b"ffmpegGetVersion", b"ffmpegGetInputBufferPaddingSize", b"ffmpegHasDecoder",
        b"ffmpegInitialize", b"ffmpegDecode", b"ffmpegGetChannelCount",
        b"ffmpegGetSampleRate", b"ffmpegReset", b"ffmpegRelease",
    ):
        assert name + b"\0" in data, f"{abi}: missing JNI registration name {name!r}"
    print(f"OK {abi}: ELF architecture, 16 KiB segments, dynamic JNI registrations")


def verify(apk, expected_abis=None):
    with zipfile.ZipFile(apk) as archive:
        expected = set(expected_abis) if expected_abis else set(ABI)
        assert expected and expected <= set(ABI), "Unknown ABI"
        packaged = {name.split("/")[1] for name in archive.namelist()
                    if name.startswith("lib/") and name.endswith(".so")}
        assert packaged == expected, f"APK ABIs {packaged} differ from expected {expected}"
        for abi in sorted(expected):
            verify_elf(archive.read(f"lib/{abi}/libffmpegJNI.so"), abi)
        vlc = [name for name in archive.namelist()
               if name.startswith("lib/") and Path(name).name.lower().startswith("libvlc")
               and name.endswith(".so")]
        assert not vlc, f"Embedded VLC libraries are forbidden in Lite APK: {vlc}"
        dex = [archive.read(info) for info in archive.namelist() if info.startswith("classes") and info.endswith(".dex")]
        assert any(b"Landroidx/media3/decoder/ffmpeg/FfmpegAudioRenderer;" in d for d in dex)
        assert not any(b"Lorg/videolan/libvlc/" in d for d in dex), "Embedded VLC classes in Lite APK"
        assert not any(b"Landroidx/media3/decoder/ffmpeg/ExperimentalFfmpegVideoRenderer;" in d for d in dex)
        for notice in ("smart-audio-notice.txt", "ffmpeg-lgpl-2.1.txt", "media3-apache-2.0.txt"):
            assert f"assets/wajed-licenses/{notice}" in archive.namelist(), f"Missing {notice}"
    print(f"Verified {apk}")


if __name__ == "__main__":
    assert len(sys.argv) >= 2, "Pass APK path and optional list of expected ABIs"
    verify(Path(sys.argv[1]), sys.argv[2:] or None)

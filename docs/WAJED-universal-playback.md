# WAJED PLAY — Universal Playback

- ExoPlayer/Media3 remains the default player, with HLS/DASH, added RTSP and the existing Smart Audio FFmpeg extension.
- On local parsing/decoder failure or unsupported audio tracks, fullscreen playback can transfer to bundled LibVLC 3.6.5. RTMP-family, RTSPS, UDP/RTP, SRT and MMS-family URLs are routed directly to the alternative. The playlist parser recognizes those network schemes; actual support depends on VLC's compiled modules and source details.
- No automatic switch for HTTP authentication, missing files, DRM, Cast or ordinary network errors. The existing failed-playback UI offers manual alternative selection. VLC tries its hardware-capable mode and one software retry, with manual HW/SW choice, audio/subtitle tracks, timeline, channel navigation and volume.
- Standard inline previews still use ExoPlayer; if they fail, fullscreen can use the alternative. Cast and existing track UI remain on ExoPlayer. The alternative has its own compact controls; it is not a full replica of the primary player.
- Native decoding is hardware-dependent; software decoding may be slow for 4K, HDR and AV1 on low-end TV boxes. DRM and all arbitrary codecs/protocols cannot be guaranteed.

## Release checks
1. Build debug APK and signed AAB with existing Smart Audio workflow.
2. Test HLS/TS/DASH/RTSP, MP4/MKV/WebM, legacy AVI/WMV/FLV, AAC/AC3/E-AC3/DTS, H264/HEVC/VP9/AV1 on actual devices using authorized, known-good media.
3. Test forced VLC and hardware/software switching, unsupported audio, subtitles, seek/resume, zapping/back, volume, a network error, lifecycle background, and Cast unaffected.
4. Validate final AAB native alignment and ABI install size using bundletool and 16 KB Android devices. LibVLC 3.6.5 downloaded AAR has 16 KB ELF LOAD segment alignment for all arm64-v8a and x86_64 libraries; this does not establish final AAB compliance. 32-bit libc++ alignment is 4 KB.
5. Review third-party license and redistribution obligations before release. LibVLC Android is provided under LGPL 2.1 (https://central.sonatype.com/artifact/org.videolan.android/libvlc-all/3.6.5); source project https://code.videolan.org/videolan/libvlcjni. Include appropriate license and notices for shipped native code and verify the full license/source requirements for the actual distribution.

No full device or app-build validation has been performed by this patch in the local environment.

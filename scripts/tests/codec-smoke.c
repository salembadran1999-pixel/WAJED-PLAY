/* Standalone host smoke test for pinned LGPL FFmpeg audio decoders. */
#include <libavcodec/avcodec.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static int decode_one(const char *decoder, const char *file) {
    const AVCodec *codec = avcodec_find_decoder_by_name(decoder);
    AVCodecContext *ctx = codec ? avcodec_alloc_context3(codec) : NULL;
    AVPacket *pkt = av_packet_alloc();
    AVFrame *frame = av_frame_alloc();
    FILE *input = fopen(file, "rb");
    int status = 1;
    if (!ctx || !pkt || !frame || !input) goto done;
    if (fseek(input, 0, SEEK_END)) goto done;
    long length = ftell(input);
    if (length <= 0 || length > 65536 || fseek(input, 0, SEEK_SET)) goto done;
    if (av_new_packet(pkt, (int)length) < 0 || fread(pkt->data, 1, length, input) != (size_t)length) goto done;
    if (avcodec_open2(ctx, codec, NULL) < 0 || avcodec_send_packet(ctx, pkt) < 0 ||
        avcodec_receive_frame(ctx, frame) < 0 || frame->nb_samples <= 0 || frame->sample_rate != 48000 ||
        frame->ch_layout.nb_channels != 2) goto done;
    printf("DECODE OK %s: %d samples, %d Hz, %d channels\n", decoder, frame->nb_samples,
           frame->sample_rate, frame->ch_layout.nb_channels);
    status = 0;
done:
    if (input) fclose(input);
    av_frame_free(&frame);
    av_packet_free(&pkt);
    avcodec_free_context(&ctx);
    if (status) fprintf(stderr,"Decode failed: %s\n", decoder);
    return status;
}

int main(int argc, char **argv) {
    if (argc != 4) return 2;
    const char *names[] = {"aac","ac3","eac3","dca","truehd","mlp","mp1","mp2","mp3","vorbis",
                           "opus","flac","alac","amrnb","amrwb","pcm_mulaw","pcm_alaw"};
    for (size_t i=0; i<sizeof(names)/sizeof(names[0]); i++) {
        if (!avcodec_find_decoder_by_name(names[i])) {
            fprintf(stderr,"Missing decoder: %s\n", names[i]);
            return 1;
        }
    }
    if (avcodec_find_decoder_by_name("h264") || avcodec_find_decoder_by_name("hevc")) {
        fprintf(stderr,"Unexpected video decoder\n");
        return 1;
    }
    printf("17 audio decoders available; no H.264 or HEVC software decoder\n");
    return decode_one("ac3",argv[1]) || decode_one("eac3",argv[2]) || decode_one("mp2",argv[3]);
}

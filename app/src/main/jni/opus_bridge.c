#include <jni.h>
#include <stdio.h>
#include <stdlib.h>
#include <stdint.h>
#include <string.h>
#include <unistd.h>
#include <fcntl.h>
#include <errno.h>
#include <android/log.h>
#include <opusfile.h>

#define LOG_TAG "EdiSound-OpusBridge"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

typedef struct {
    OggOpusFile *of;
    int channels;
    int sample_rate;
    int64_t total_samples;
} OpusContext;

typedef struct {
    int fd;
    int64_t start_offset;
    int64_t length;
} FdStreamContext;

static const char *op_error_to_string(int err) {
    switch (err) {
        case OP_EREAD: return "OP_EREAD (read/seek operation failed)";
        case OP_EFAULT: return "OP_EFAULT (memory allocation or internal error)";
        case OP_EIMPL: return "OP_EIMPL (unsupported channel count or feature)";
        case OP_EINVAL: return "OP_EINVAL (invalid stream arguments)";
        case OP_ENOTFORMAT: return "OP_ENOTFORMAT (stream is not Opus or header missing)";
        case OP_EBADHEADER: return "OP_EBADHEADER (corrupted header packet)";
        case OP_EVERSION: return "OP_EVERSION (unrecognized Opus version)";
        case OP_EBADPACKET: return "OP_EBADPACKET (corrupted packet)";
        case OP_EBADLINK: return "OP_EBADLINK (seek link corruption)";
        case OP_EBADTIMESTAMP: return "OP_EBADTIMESTAMP (invalid timestamps)";
        default: return "UNKNOWN_ERROR";
    }
}

/* Custom stream callbacks for FileDescriptor */
static int fd_cb_read(void *_stream, unsigned char *_ptr, int _nbytes) {
    FdStreamContext *s = (FdStreamContext *)_stream;
    if (!s || s->fd < 0 || _nbytes <= 0) return 0;

    if (s->length > 0) {
        off_t cur = lseek(s->fd, 0, SEEK_CUR);
        if (cur < 0) return OP_EREAD;
        int64_t rel = (int64_t)cur - s->start_offset;
        if (rel >= s->length) return 0; // EOF
        if (rel + _nbytes > s->length) {
            _nbytes = (int)(s->length - rel);
        }
    }

    ssize_t n = read(s->fd, _ptr, (size_t)_nbytes);
    if (n < 0) {
        LOGE("fd_cb_read: read() failed, errno=%d (%s)", errno, strerror(errno));
        return OP_EREAD;
    }
    return (int)n;
}

static int fd_cb_seek(void *_stream, opus_int64 _offset, int _whence) {
    FdStreamContext *s = (FdStreamContext *)_stream;
    if (!s || s->fd < 0) return -1;

    off_t target = 0;
    if (_whence == SEEK_SET) {
        target = (off_t)(s->start_offset + _offset);
    } else if (_whence == SEEK_CUR) {
        off_t cur = lseek(s->fd, 0, SEEK_CUR);
        if (cur < 0) return -1;
        target = cur + (off_t)_offset;
    } else if (_whence == SEEK_END) {
        if (s->length > 0) {
            target = (off_t)(s->start_offset + s->length + _offset);
        } else {
            off_t end = lseek(s->fd, 0, SEEK_END);
            if (end < 0) return -1;
            target = end + (off_t)_offset;
        }
    } else {
        return -1;
    }

    if (target < (off_t)s->start_offset) return -1;
    if (s->length > 0 && target > (off_t)(s->start_offset + s->length)) return -1;

    off_t res = lseek(s->fd, target, SEEK_SET);
    return (res >= 0) ? 0 : -1;
}

static opus_int64 fd_cb_tell(void *_stream) {
    FdStreamContext *s = (FdStreamContext *)_stream;
    if (!s || s->fd < 0) return -1;

    off_t cur = lseek(s->fd, 0, SEEK_CUR);
    if (cur < 0) return -1;
    return (opus_int64)(cur - s->start_offset);
}

static int fd_cb_close(void *_stream) {
    FdStreamContext *s = (FdStreamContext *)_stream;
    if (s) {
        if (s->fd >= 0) {
            close(s->fd);
            s->fd = -1;
        }
        free(s);
    }
    return 0;
}

static const OpusFileCallbacks OPUS_FD_CALLBACKS = {
    fd_cb_read,
    fd_cb_seek,
    fd_cb_tell,
    fd_cb_close
};

static const OpusFileCallbacks OPUS_FD_NO_CLOSE_CALLBACKS = {
    fd_cb_read,
    fd_cb_seek,
    fd_cb_tell,
    NULL // Explicitly NULL: we manually and safely manage stream & fd lifetime!
};

static int find_image_magic_offset(const unsigned char *data, size_t len, size_t *out_offset) {
    if (!data || len < 4 || !out_offset) return 0;
    *out_offset = 0;

    // JPEG: FF D8 FF
    if (len >= 3 && data[0] == 0xFF && data[1] == 0xD8 && data[2] == 0xFF) {
        return 1;
    }
    // PNG: 89 50 4E 47
    if (len >= 4 && data[0] == 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47) {
        return 1;
    }

    // Offset might be shifted due to header or padding, scan first 1024 bytes
    size_t scan_limit = (len > 1024) ? 1024 : len - 4;
    for (size_t i = 1; i < scan_limit; i++) {
        if (data[i] == 0xFF && data[i+1] == 0xD8 && data[i+2] == 0xFF) {
            *out_offset = i;
            LOGI("find_image_magic_offset: Found JPEG header at offset %u", (unsigned int)i);
            return 1;
        }
        if (data[i] == 0x89 && data[i+1] == 0x50 && data[i+2] == 0x4E && data[i+3] == 0x47) {
            *out_offset = i;
            LOGI("find_image_magic_offset: Found PNG header at offset %u", (unsigned int)i);
            return 1;
        }
    }
    return 0;
}

/*
 * Method:    nativeOpenFd
 * Signature: (IJJ)J
 */
JNIEXPORT jlong JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeOpenFd(JNIEnv *env, jobject thiz, jint raw_fd, jlong offset, jlong length) {
    if (raw_fd < 0) {
        LOGE("nativeOpenFd: Invalid raw_fd=%d", raw_fd);
        return 0;
    }

    int dup_fd = dup(raw_fd);
    if (dup_fd < 0) {
        LOGE("nativeOpenFd: dup(%d) failed: errno=%d (%s)", raw_fd, errno, strerror(errno));
        return 0;
    }

    FdStreamContext *stream = (FdStreamContext *)malloc(sizeof(FdStreamContext));
    if (!stream) {
        LOGE("nativeOpenFd: Failed to allocate FdStreamContext");
        close(dup_fd);
        return 0;
    }
    stream->fd = dup_fd;
    stream->start_offset = (int64_t)offset;
    stream->length = (int64_t)length;

    if (stream->start_offset > 0) {
        lseek(stream->fd, (off_t)stream->start_offset, SEEK_SET);
    }

    int err = 0;
    OggOpusFile *of = op_open_callbacks(stream, &OPUS_FD_CALLBACKS, NULL, 0, &err);
    if (!of || err != 0) {
        LOGE("nativeOpenFd: op_open_callbacks FAILED! Code %d [%s] (rawFd=%d, dupFd=%d)",
             err, op_error_to_string(err), raw_fd, dup_fd);
        fd_cb_close(stream);
        return 0;
    }

    OpusContext *ctx = (OpusContext *)malloc(sizeof(OpusContext));
    if (!ctx) {
        LOGE("nativeOpenFd: Failed to allocate OpusContext memory");
        op_free(of);
        return 0;
    }
    memset(ctx, 0, sizeof(OpusContext));

    ctx->of = of;
    ctx->sample_rate = 48000;
    ctx->channels = 2; // op_read_stereo always outputs 2-channel stereo
    ctx->total_samples = op_pcm_total(of, -1);
    if (ctx->total_samples < 0) ctx->total_samples = 0;

    int orig_channels = op_channel_count(of, -1);
    LOGI("nativeOpenFd: SUCCESS (rawFd=%d, dupFd=%d, OrigCh: %d, OutCh: 2, 48kHz, TotalSamples: %lld, DurMs: %lld)",
         raw_fd, dup_fd, orig_channels, (long long)ctx->total_samples,
         (long long)((ctx->total_samples * 1000) / 48000));

    return (jlong)(intptr_t)ctx;
}

/*
 * Method:    nativeOpen
 * Signature: (Ljava/lang/String;)J
 */
JNIEXPORT jlong JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeOpen(JNIEnv *env, jobject thiz, jstring file_path) {
    if (!file_path) {
        LOGE("nativeOpen: file_path is NULL");
        return 0;
    }

    const char *native_path = (*env)->GetStringUTFChars(env, file_path, 0);
    if (!native_path) {
        LOGE("nativeOpen: Failed to get UTF chars for file path");
        return 0;
    }

    LOGI("nativeOpen: Opening file '%s'", native_path);

    int err = 0;
    OggOpusFile *of = op_open_file(native_path, &err);
    if (!of || err != 0) {
        LOGE("nativeOpen: op_open_file failed with error code %d [%s] on '%s'",
             err, op_error_to_string(err), native_path);
        FILE *test_fp = fopen(native_path, "rb");
        if (!test_fp) {
            LOGE("nativeOpen: fopen also failed (errno=%d: %s) - BB10 permission denied or virtual path",
                 errno, strerror(errno));
        } else {
            LOGW("nativeOpen: fopen succeeded, but op_open_file rejected file (error=%d). Corrupted Ogg Opus?", err);
            fclose(test_fp);
        }
        (*env)->ReleaseStringUTFChars(env, file_path, native_path);
        return 0;
    }

    OpusContext *ctx = (OpusContext *)malloc(sizeof(OpusContext));
    if (!ctx) {
        LOGE("nativeOpen: Failed to allocate OpusContext memory");
        op_free(of);
        (*env)->ReleaseStringUTFChars(env, file_path, native_path);
        return 0;
    }
    memset(ctx, 0, sizeof(OpusContext));

    ctx->of = of;
    ctx->sample_rate = 48000;
    ctx->channels = 2; // op_read_stereo always outputs 2-channel stereo
    ctx->total_samples = op_pcm_total(of, -1);
    if (ctx->total_samples < 0) ctx->total_samples = 0;

    int orig_channels = op_channel_count(of, -1);
    LOGI("nativeOpen: SUCCESS for '%s' [Orig Ch: %d, Out Ch: 2, SampleRate: 48kHz, TotalSamples: %lld]",
         native_path, orig_channels, (long long)ctx->total_samples);

    (*env)->ReleaseStringUTFChars(env, file_path, native_path);
    return (jlong)(intptr_t)ctx;
}

/*
 * Method:    nativeRead
 * Signature: (J[SI)I
 */
JNIEXPORT jint JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeRead(JNIEnv *env, jobject thiz, jlong handle, jshortArray buffer, jint max_samples) {
    OpusContext *ctx = (OpusContext *)(intptr_t)handle;
    if (!ctx || !ctx->of) {
        LOGE("nativeRead: Invalid context handle");
        return -1;
    }

    if (!buffer || max_samples <= 0) {
        LOGE("nativeRead: Invalid buffer or max_samples=%d", max_samples);
        return -1;
    }

    jshort *pcm_data = (jshort *)(*env)->GetPrimitiveArrayCritical(env, buffer, NULL);
    if (!pcm_data) {
        LOGE("nativeRead: GetPrimitiveArrayCritical returned NULL");
        return -1;
    }

    int samples_per_channel = op_read_stereo(ctx->of, (opus_int16 *)pcm_data, max_samples);
    int total_shorts = 0;

    if (samples_per_channel > 0) {
        total_shorts = samples_per_channel * 2;
    } else if (samples_per_channel == 0) {
        total_shorts = 0;
    } else if (samples_per_channel == OP_HOLE) {
        LOGW("nativeRead: OP_HOLE encountered in stream; skipping gap");
        total_shorts = 0;
    } else {
        LOGE("nativeRead: op_read_stereo error %d [%s]",
             samples_per_channel, op_error_to_string(samples_per_channel));
        total_shorts = -1;
    }

    (*env)->ReleasePrimitiveArrayCritical(env, buffer, pcm_data, 0);
    return total_shorts;
}

/*
 * Method:    nativeSeek
 * Signature: (JJ)I
 */
JNIEXPORT jint JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeSeek(JNIEnv *env, jobject thiz, jlong handle, jlong sample_offset) {
    OpusContext *ctx = (OpusContext *)(intptr_t)handle;
    if (!ctx || !ctx->of) {
        LOGE("nativeSeek: Invalid context handle");
        return -1;
    }

    LOGI("nativeSeek: Seeking to sample %lld", (long long)sample_offset);
    int ret = op_pcm_seek(ctx->of, (ogg_int64_t)sample_offset);
    if (ret != 0) {
        LOGE("nativeSeek: op_pcm_seek failed with error %d [%s]", ret, op_error_to_string(ret));
    }
    return ret;
}

/*
 * Method:    nativeGetTotalSamples
 * Signature: (J)J
 */
JNIEXPORT jlong JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeGetTotalSamples(JNIEnv *env, jobject thiz, jlong handle) {
    OpusContext *ctx = (OpusContext *)(intptr_t)handle;
    if (!ctx) return 0;
    return (jlong)ctx->total_samples;
}

/*
 * Method:    nativeGetChannels
 * Signature: (J)I
 */
JNIEXPORT jint JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeGetChannels(JNIEnv *env, jobject thiz, jlong handle) {
    OpusContext *ctx = (OpusContext *)(intptr_t)handle;
    if (!ctx) return 2;
    return ctx->channels;
}

/*
 * Method:    nativeGetSampleRate
 * Signature: (J)I
 */
JNIEXPORT jint JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeGetSampleRate(JNIEnv *env, jobject thiz, jlong handle) {
    OpusContext *ctx = (OpusContext *)(intptr_t)handle;
    if (!ctx) return 48000;
    return ctx->sample_rate;
}

/*
 * Method:    nativeGetTag
 * Signature: (JLjava/lang/String;)Ljava/lang/String;
 */
JNIEXPORT jstring JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeGetTag(JNIEnv *env, jobject thiz, jlong handle, jstring tag_name) {
    OpusContext *ctx = (OpusContext *)(intptr_t)handle;
    if (!ctx || !ctx->of || !tag_name) return NULL;

    const char *c_tag = (*env)->GetStringUTFChars(env, tag_name, 0);
    if (!c_tag) return NULL;

    const OpusTags *tags = op_tags(ctx->of, -1);
    jstring result = NULL;
    if (tags) {
        const char *val = opus_tags_query(tags, c_tag, 0);
        if (val) {
            result = (*env)->NewStringUTF(env, val);
        }
    }
    (*env)->ReleaseStringUTFChars(env, tag_name, c_tag);
    return result;
}

/*
 * Method:    nativeGetPicture
 * Signature: (J)[B
 */
JNIEXPORT jbyteArray JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeGetPicture(JNIEnv *env, jobject thiz, jlong handle) {
    OpusContext *ctx = (OpusContext *)(intptr_t)handle;
    if (!ctx || !ctx->of) return NULL;

    const OpusTags *tags = op_tags(ctx->of, -1);
    if (!tags) return NULL;

    const char *pic_tag = opus_tags_query(tags, "METADATA_BLOCK_PICTURE", 0);
    if (!pic_tag) return NULL;

    OpusPictureTag pic;
    opus_picture_tag_init(&pic);
    int pic_err = opus_picture_tag_parse(&pic, pic_tag);
    jbyteArray result = NULL;
    if (pic_err == 0 && pic.data != NULL && pic.data_length > 4) {
        size_t magic_offset = 0;
        int valid = find_image_magic_offset((const unsigned char *)pic.data, pic.data_length, &magic_offset);
        size_t final_len = pic.data_length - magic_offset;
        if (valid && final_len > 4) {
            result = (*env)->NewByteArray(env, (jsize)final_len);
            if (result) {
                (*env)->SetByteArrayRegion(env, result, 0, (jsize)final_len, (const jbyte *)(pic.data + magic_offset));
                LOGI("nativeGetPicture: Extracted %u bytes of valid image (magic offset %u)",
                     (unsigned int)final_len, (unsigned int)magic_offset);
            }
        } else {
            LOGW("nativeGetPicture: Picture data does not contain valid image magic bytes!");
        }
    }
    opus_picture_tag_clear(&pic);
    return result;
}

/*
 * Method:    nativeExtractFastMetadataFd
 * Signature: (IJJ)Lcom/edisound/player/model/OpusMetadata;
 * Lightweight extractor: only reads title, artist, album, and duration.
 * Guarantees zero file descriptor leaks by closing dup_fd and freeing stream unconditionally.
 */
JNIEXPORT jobject JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeExtractFastMetadataFd(JNIEnv *env, jclass clazz, jint raw_fd, jlong offset, jlong length) {
    if (raw_fd < 0) return NULL;

    int dup_fd = dup(raw_fd);
    if (dup_fd < 0) {
        LOGE("nativeExtractFastMetadataFd: dup(%d) failed, errno=%d (%s)", raw_fd, errno, strerror(errno));
        return NULL;
    }

    FdStreamContext *stream = (FdStreamContext *)malloc(sizeof(FdStreamContext));
    if (!stream) {
        close(dup_fd);
        return NULL;
    }
    stream->fd = dup_fd;
    stream->start_offset = (int64_t)offset;
    stream->length = (int64_t)length;

    if (stream->start_offset > 0) {
        lseek(stream->fd, (off_t)stream->start_offset, SEEK_SET);
    }

    int err = 0;
    OggOpusFile *of = op_open_callbacks(stream, &OPUS_FD_NO_CLOSE_CALLBACKS, NULL, 0, &err);
    if (!of || err != 0) {
        LOGE("nativeExtractFastMetadataFd: op_open_callbacks failed (%d) [%s]", err, op_error_to_string(err));
        if (of) op_free(of);
        close(dup_fd);
        free(stream);
        return NULL;
    }

    // Fast-pass: DO NOT call op_pcm_total(of, -1).
    // op_pcm_total forces heavy bisection seeks to the end of the file across slow MicroSD.
    // Duration is set to 0 and will be computed lazily upon track playback.
    jlong durationMs = 0;

    // 2. Vorbis Comments
    const OpusTags *tags = op_tags(of, -1);
    const char *title_str = NULL;
    const char *artist_str = NULL;
    const char *album_str = NULL;

    if (tags) {
        title_str = opus_tags_query(tags, "TITLE", 0);
        artist_str = opus_tags_query(tags, "ARTIST", 0);
        album_str = opus_tags_query(tags, "ALBUM", 0);
    }

    // 3. Create OpusMetadata Java object
    jclass metaClass = (*env)->FindClass(env, "com/edisound/player/model/OpusMetadata");
    jobject metaObj = NULL;
    if (metaClass) {
        jmethodID ctor = (*env)->GetMethodID(env, metaClass, "<init>", "()V");
        if (ctor) {
            metaObj = (*env)->NewObject(env, metaClass, ctor);
            if (metaObj) {
                jfieldID fidTitle = (*env)->GetFieldID(env, metaClass, "title", "Ljava/lang/String;");
                jfieldID fidArtist = (*env)->GetFieldID(env, metaClass, "artist", "Ljava/lang/String;");
                jfieldID fidAlbum = (*env)->GetFieldID(env, metaClass, "album", "Ljava/lang/String;");
                jfieldID fidDuration = (*env)->GetFieldID(env, metaClass, "durationMs", "J");

                (*env)->SetLongField(env, metaObj, fidDuration, durationMs);

                if (title_str) {
                    jstring jTitle = (*env)->NewStringUTF(env, title_str);
                    if (jTitle) {
                        (*env)->SetObjectField(env, metaObj, fidTitle, jTitle);
                        (*env)->DeleteLocalRef(env, jTitle);
                    }
                }
                if (artist_str) {
                    jstring jArtist = (*env)->NewStringUTF(env, artist_str);
                    if (jArtist) {
                        (*env)->SetObjectField(env, metaObj, fidArtist, jArtist);
                        (*env)->DeleteLocalRef(env, jArtist);
                    }
                }
                if (album_str) {
                    jstring jAlbum = (*env)->NewStringUTF(env, album_str);
                    if (jAlbum) {
                        (*env)->SetObjectField(env, metaObj, fidAlbum, jAlbum);
                        (*env)->DeleteLocalRef(env, jAlbum);
                    }
                }
            }
        }
    }

    // UNCONDITIONAL CLEANUP:
    op_free(of);
    close(dup_fd);
    free(stream);

    return metaObj;
}

/*
 * Method:    nativeExtractPictureFd
 * Signature: (IJJ)[B
 * Extracts picture on-demand with JPEG/PNG magic bytes offset detection.
 * Guarantees zero file descriptor leaks by closing dup_fd and freeing stream unconditionally.
 */
JNIEXPORT jbyteArray JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeExtractPictureFd(JNIEnv *env, jclass clazz, jint raw_fd, jlong offset, jlong length) {
    if (raw_fd < 0) return NULL;

    int dup_fd = dup(raw_fd);
    if (dup_fd < 0) return NULL;

    FdStreamContext *stream = (FdStreamContext *)malloc(sizeof(FdStreamContext));
    if (!stream) {
        close(dup_fd);
        return NULL;
    }
    stream->fd = dup_fd;
    stream->start_offset = (int64_t)offset;
    stream->length = (int64_t)length;

    if (stream->start_offset > 0) {
        lseek(stream->fd, (off_t)stream->start_offset, SEEK_SET);
    }

    int err = 0;
    OggOpusFile *of = op_open_callbacks(stream, &OPUS_FD_NO_CLOSE_CALLBACKS, NULL, 0, &err);
    if (!of || err != 0) {
        if (of) op_free(of);
        close(dup_fd);
        free(stream);
        return NULL;
    }

    const OpusTags *tags = op_tags(of, -1);
    jbyteArray result = NULL;

    if (tags) {
        const char *pic_tag = opus_tags_query(tags, "METADATA_BLOCK_PICTURE", 0);
        if (pic_tag) {
            OpusPictureTag pic;
            opus_picture_tag_init(&pic);
            int pic_err = opus_picture_tag_parse(&pic, pic_tag);
            if (pic_err == 0 && pic.data != NULL && pic.data_length > 4) {
                size_t magic_offset = 0;
                int valid = find_image_magic_offset((const unsigned char *)pic.data, pic.data_length, &magic_offset);
                size_t final_len = pic.data_length - magic_offset;
                if (valid && final_len > 4) {
                    result = (*env)->NewByteArray(env, (jsize)final_len);
                    if (result) {
                        (*env)->SetByteArrayRegion(env, result, 0, (jsize)final_len,
                                                   (const jbyte *)(pic.data + magic_offset));
                        LOGI("nativeExtractPictureFd: Extracted %u bytes of valid image (magic offset %u)",
                             (unsigned int)final_len, (unsigned int)magic_offset);
                    }
                } else {
                    LOGW("nativeExtractPictureFd: Picture data does not contain valid image magic bytes!");
                }
            } else {
                LOGW("nativeExtractPictureFd: opus_picture_tag_parse returned error code %d", pic_err);
            }
            opus_picture_tag_clear(&pic);
        }
    }

    op_free(of);
    close(dup_fd);
    free(stream);

    return result;
}

/*
 * Method:    nativeGetTagFd
 * Signature: (IJJLjava/lang/String;)Ljava/lang/String;
 * Queries a Vorbis comment tag directly from an FD stream with leak-proof cleanup.
 */
JNIEXPORT jstring JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeGetTagFd(JNIEnv *env, jclass clazz, jint raw_fd, jlong offset, jlong length, jstring tag_name) {
    if (raw_fd < 0 || !tag_name) return NULL;

    int dup_fd = dup(raw_fd);
    if (dup_fd < 0) return NULL;

    FdStreamContext *stream = (FdStreamContext *)malloc(sizeof(FdStreamContext));
    if (!stream) {
        close(dup_fd);
        return NULL;
    }
    stream->fd = dup_fd;
    stream->start_offset = (int64_t)offset;
    stream->length = (int64_t)length;

    if (stream->start_offset > 0) {
        lseek(stream->fd, (off_t)stream->start_offset, SEEK_SET);
    }

    int err = 0;
    OggOpusFile *of = op_open_callbacks(stream, &OPUS_FD_NO_CLOSE_CALLBACKS, NULL, 0, &err);
    if (!of || err != 0) {
        if (of) op_free(of);
        close(dup_fd);
        free(stream);
        return NULL;
    }

    const char *c_tag = (*env)->GetStringUTFChars(env, tag_name, 0);
    jstring result = NULL;
    if (c_tag) {
        const OpusTags *tags = op_tags(of, -1);
        if (tags) {
            const char *val = opus_tags_query(tags, c_tag, 0);
            if (val) {
                result = (*env)->NewStringUTF(env, val);
            }
        }
        (*env)->ReleaseStringUTFChars(env, tag_name, c_tag);
    }

    op_free(of);
    close(dup_fd);
    free(stream);

    return result;
}

/*
 * Method:    nativeExtractMetadataFd
 * Signature: (IJJ)Lcom/edisound/player/model/OpusMetadata;
 * Full metadata extractor with leak-proof cleanup.
 */
JNIEXPORT jobject JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeExtractMetadataFd(JNIEnv *env, jclass clazz, jint raw_fd, jlong offset, jlong length) {
    if (raw_fd < 0) return NULL;

    int dup_fd = dup(raw_fd);
    if (dup_fd < 0) {
        LOGE("nativeExtractMetadataFd: dup(%d) failed: errno=%d", raw_fd, errno);
        return NULL;
    }

    FdStreamContext *stream = (FdStreamContext *)malloc(sizeof(FdStreamContext));
    if (!stream) {
        close(dup_fd);
        return NULL;
    }
    stream->fd = dup_fd;
    stream->start_offset = (int64_t)offset;
    stream->length = (int64_t)length;

    if (stream->start_offset > 0) {
        lseek(stream->fd, (off_t)stream->start_offset, SEEK_SET);
    }

    int err = 0;
    OggOpusFile *of = op_open_callbacks(stream, &OPUS_FD_NO_CLOSE_CALLBACKS, NULL, 0, &err);
    if (!of || err != 0) {
        LOGE("nativeExtractMetadataFd: op_open_callbacks failed (%d) [%s]", err, op_error_to_string(err));
        if (of) op_free(of);
        close(dup_fd);
        free(stream);
        return NULL;
    }

    // 1. Duration in milliseconds
    ogg_int64_t total_samples = op_pcm_total(of, -1);
    jlong durationMs = 0;
    if (total_samples > 0) {
        durationMs = (jlong)((total_samples * 1000) / 48000);
    }

    // 2. Vorbis Comments
    const OpusTags *tags = op_tags(of, -1);
    const char *title_str = NULL;
    const char *artist_str = NULL;
    const char *album_str = NULL;
    const char *pic_tag = NULL;

    if (tags) {
        title_str = opus_tags_query(tags, "TITLE", 0);
        artist_str = opus_tags_query(tags, "ARTIST", 0);
        album_str = opus_tags_query(tags, "ALBUM", 0);
        pic_tag = opus_tags_query(tags, "METADATA_BLOCK_PICTURE", 0);
    }

    // 3. Create OpusMetadata Java object
    jclass metaClass = (*env)->FindClass(env, "com/edisound/player/model/OpusMetadata");
    jobject metaObj = NULL;
    if (metaClass) {
        jmethodID ctor = (*env)->GetMethodID(env, metaClass, "<init>", "()V");
        if (ctor) {
            metaObj = (*env)->NewObject(env, metaClass, ctor);
            if (metaObj) {
                jfieldID fidTitle = (*env)->GetFieldID(env, metaClass, "title", "Ljava/lang/String;");
                jfieldID fidArtist = (*env)->GetFieldID(env, metaClass, "artist", "Ljava/lang/String;");
                jfieldID fidAlbum = (*env)->GetFieldID(env, metaClass, "album", "Ljava/lang/String;");
                jfieldID fidDuration = (*env)->GetFieldID(env, metaClass, "durationMs", "J");
                jfieldID fidPic = (*env)->GetFieldID(env, metaClass, "pictureBytes", "[B");

                (*env)->SetLongField(env, metaObj, fidDuration, durationMs);

                if (title_str) {
                    jstring jTitle = (*env)->NewStringUTF(env, title_str);
                    if (jTitle) {
                        (*env)->SetObjectField(env, metaObj, fidTitle, jTitle);
                        (*env)->DeleteLocalRef(env, jTitle);
                    }
                }
                if (artist_str) {
                    jstring jArtist = (*env)->NewStringUTF(env, artist_str);
                    if (jArtist) {
                        (*env)->SetObjectField(env, metaObj, fidArtist, jArtist);
                        (*env)->DeleteLocalRef(env, jArtist);
                    }
                }
                if (album_str) {
                    jstring jAlbum = (*env)->NewStringUTF(env, album_str);
                    if (jAlbum) {
                        (*env)->SetObjectField(env, metaObj, fidAlbum, jAlbum);
                        (*env)->DeleteLocalRef(env, jAlbum);
                    }
                }

                // 4. Picture extraction with magic byte detection
                if (pic_tag) {
                    OpusPictureTag pic;
                    opus_picture_tag_init(&pic);
                    int pic_err = opus_picture_tag_parse(&pic, pic_tag);
                    if (pic_err == 0 && pic.data != NULL && pic.data_length > 4) {
                        size_t magic_offset = 0;
                        int valid = find_image_magic_offset((const unsigned char *)pic.data, pic.data_length, &magic_offset);
                        size_t final_len = pic.data_length - magic_offset;
                        if (valid && final_len > 4) {
                            jbyteArray jPicBytes = (*env)->NewByteArray(env, (jsize)final_len);
                            if (jPicBytes) {
                                (*env)->SetByteArrayRegion(env, jPicBytes, 0, (jsize)final_len,
                                                           (const jbyte *)(pic.data + magic_offset));
                                (*env)->SetObjectField(env, metaObj, fidPic, jPicBytes);
                                (*env)->DeleteLocalRef(env, jPicBytes);
                            }
                        }
                    }
                    opus_picture_tag_clear(&pic);
                }
            }
        }
    }

    op_free(of);
    close(dup_fd);
    free(stream);

    return metaObj;
}

/*
 * Method:    nativeClose
 * Signature: (J)V
 */
JNIEXPORT void JNICALL
Java_com_edisound_player_engine_OpusDecoder_nativeClose(JNIEnv *env, jobject thiz, jlong handle) {
    OpusContext *ctx = (OpusContext *)(intptr_t)handle;
    if (!ctx) return;

    LOGI("nativeClose: Closing Opus stream handle");
    if (ctx->of) {
        op_free(ctx->of);
        ctx->of = NULL;
    }
    free(ctx);
}

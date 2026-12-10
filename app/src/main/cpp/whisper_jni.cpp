// JNI bridge between WhisperNative.kt and whisper.cpp: model lifetime, one transcription at a time per
// context, progress and segment callbacks into Kotlin, and an abort flag that stops a running inference.

#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <atomic>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#include "ggml-backend.h"
#include "whisper.h"

#define LOG_TAG "MyScribeWhisper"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)

namespace {

constexpr int kSampleRate = WHISPER_SAMPLE_RATE;

enum Status : jint { kOk = 0, kAborted = 1, kFailed = -1 };

struct Session {
    whisper_context *ctx = nullptr;
    std::atomic<bool> abort{false};
    std::string language;  // language of the last run, e.g. "de"
};

struct RunCallbacks {
    JNIEnv *env;
    jobject listener;
    jmethodID onProgress;
    jmethodID onSegment;
    Session *session;
};

std::once_flag backendsLoaded;

void logCallback(ggml_log_level level, const char *text, void *) {
    if (level >= GGML_LOG_LEVEL_WARN) __android_log_write(ANDROID_LOG_WARN, LOG_TAG, text);
}

bool abortCallback(void *data) {
    return static_cast<Session *>(data)->abort.load(std::memory_order_relaxed);
}

void progressCallback(whisper_context *, whisper_state *, int progress, void *data) {
    auto *cb = static_cast<RunCallbacks *>(data);
    cb->env->CallVoidMethod(cb->listener, cb->onProgress, static_cast<jint>(progress));
    if (cb->env->ExceptionCheck()) cb->env->ExceptionClear();
}

void segmentCallback(whisper_context *, whisper_state *state, int newSegments, void *data) {
    auto *cb = static_cast<RunCallbacks *>(data);
    JNIEnv *env = cb->env;
    const int total = whisper_full_n_segments_from_state(state);
    for (int i = total - newSegments; i < total; ++i) {
        const char *text = whisper_full_get_segment_text_from_state(state, i);
        if (text == nullptr) continue;
        // Bytes, not NewStringUTF: a segment may end inside a multi-byte character, which Kotlin
        // decodes leniently while JNI's modified UTF-8 would abort.
        const auto length = static_cast<jsize>(std::strlen(text));
        jbyteArray bytes = env->NewByteArray(length);
        if (bytes == nullptr) { env->ExceptionClear(); continue; }
        env->SetByteArrayRegion(bytes, 0, length, reinterpret_cast<const jbyte *>(text));
        const jlong startMs = whisper_full_get_segment_t0_from_state(state, i) * 10;
        const jlong endMs = whisper_full_get_segment_t1_from_state(state, i) * 10;
        env->CallVoidMethod(cb->listener, cb->onSegment, bytes, startMs, endMs);
        if (env->ExceptionCheck()) env->ExceptionClear();
        env->DeleteLocalRef(bytes);
    }
}

// "Auto" means German or English: detect on the first 30 seconds and choose the likelier of the two,
// so a voice message is never transcribed in a third language.
std::string detectGermanOrEnglish(Session *session, const float *samples, int count, int threads) {
    const int window = std::min(count, 30 * kSampleRate);
    if (whisper_pcm_to_mel(session->ctx, samples, window, threads) != 0) return "de";
    std::vector<float> probabilities(static_cast<size_t>(whisper_lang_max_id() + 1), 0.0f);
    if (whisper_lang_auto_detect(session->ctx, 0, threads, probabilities.data()) < 0) return "de";
    const float de = probabilities[static_cast<size_t>(whisper_lang_id("de"))];
    const float en = probabilities[static_cast<size_t>(whisper_lang_id("en"))];
    LOGI("Language probabilities: de %.3f, en %.3f", de, en);
    return en > de ? "en" : "de";
}

Session *session(jlong handle) { return reinterpret_cast<Session *>(handle); }

}  // namespace

extern "C" {

JNIEXPORT void JNICALL
Java_com_martensening_my_1scribe_engine_WhisperNative_nativeLoadBackends(JNIEnv *env, jobject, jstring dir) {
    const char *path = env->GetStringUTFChars(dir, nullptr);
    std::string directory(path);
    env->ReleaseStringUTFChars(dir, path);
    std::call_once(backendsLoaded, [&directory] {
        whisper_log_set(logCallback, nullptr);
        ggml_backend_load_all_from_path(directory.c_str());
        LOGI("ggml devices: %zu, %s", ggml_backend_dev_count(), whisper_print_system_info());
    });
}

JNIEXPORT jlong JNICALL
Java_com_martensening_my_1scribe_engine_WhisperNative_nativeCreate(JNIEnv *env, jobject, jstring modelPath) {
    const char *path = env->GetStringUTFChars(modelPath, nullptr);
    whisper_context_params params = whisper_context_default_params();
    params.use_gpu = false;
    whisper_context *ctx = whisper_init_from_file_with_params(path, params);
    env->ReleaseStringUTFChars(modelPath, path);
    if (ctx == nullptr) return 0;
    auto *created = new Session();
    created->ctx = ctx;
    return reinterpret_cast<jlong>(created);
}

JNIEXPORT void JNICALL
Java_com_martensening_my_1scribe_engine_WhisperNative_nativeFree(JNIEnv *, jobject, jlong handle) {
    Session *s = session(handle);
    if (s == nullptr) return;
    whisper_free(s->ctx);
    delete s;
}

JNIEXPORT void JNICALL
Java_com_martensening_my_1scribe_engine_WhisperNative_nativeResetAbort(JNIEnv *, jobject, jlong handle) {
    session(handle)->abort.store(false);
}

JNIEXPORT void JNICALL
Java_com_martensening_my_1scribe_engine_WhisperNative_nativeAbort(JNIEnv *, jobject, jlong handle) {
    session(handle)->abort.store(true);
}

JNIEXPORT jstring JNICALL
Java_com_martensening_my_1scribe_engine_WhisperNative_nativeLanguage(JNIEnv *env, jobject, jlong handle) {
    return env->NewStringUTF(session(handle)->language.c_str());
}

JNIEXPORT jint JNICALL
Java_com_martensening_my_1scribe_engine_WhisperNative_nativeTranscribe(
        JNIEnv *env, jobject, jlong handle, jobject samples, jint count, jstring language, jint threads,
        jobject listener) {
    Session *s = session(handle);
    const auto *pcm = static_cast<const float *>(env->GetDirectBufferAddress(samples));
    if (s == nullptr || pcm == nullptr || count <= 0) return kFailed;

    const char *requested = env->GetStringUTFChars(language, nullptr);
    std::string lang(requested);
    env->ReleaseStringUTFChars(language, requested);
    if (lang == "auto") lang = detectGermanOrEnglish(s, pcm, count, threads);
    s->language = lang;
    if (s->abort.load()) return kAborted;

    jclass listenerClass = env->GetObjectClass(listener);
    RunCallbacks callbacks{
            env, listener,
            env->GetMethodID(listenerClass, "onProgress", "(I)V"),
            env->GetMethodID(listenerClass, "onSegment", "([BJJ)V"),
            s};

    whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.n_threads = threads;
    params.language = s->language.c_str();
    params.detect_language = false;
    params.translate = false;
    params.print_progress = false;
    params.print_realtime = false;
    params.print_special = false;
    params.print_timestamps = false;
    // Long voice messages: several segments, streamed as they are decoded.
    params.single_segment = false;
    // Against hallucinated text in long pauses: skip windows without speech, suppress blank and
    // non-speech tokens, and do not feed earlier text back as prompt, which can make loops repeat.
    params.no_context = true;
    params.suppress_blank = true;
    params.suppress_nst = true;
    params.no_speech_thold = 0.6f;
    params.entropy_thold = 2.4f;
    params.logprob_thold = -1.0f;
    params.progress_callback = progressCallback;
    params.progress_callback_user_data = &callbacks;
    params.new_segment_callback = segmentCallback;
    params.new_segment_callback_user_data = &callbacks;
    params.abort_callback = abortCallback;
    params.abort_callback_user_data = s;

    const int result = whisper_full(s->ctx, params, pcm, count);
    env->DeleteLocalRef(listenerClass);
    if (s->abort.load()) return kAborted;
    if (result != 0) {
        LOGW("whisper_full failed: %d", result);
        return kFailed;
    }
    return kOk;
}

}  // extern "C"

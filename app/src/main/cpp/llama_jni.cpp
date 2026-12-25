#include <jni.h>
#include <android/log.h>
#include <atomic>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#include "llama.h"

#define LOG_TAG "NullwaveLlama"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {
std::mutex g_mutex;
llama_model* g_model = nullptr;
llama_context* g_ctx = nullptr;
std::atomic<bool> g_abort{false};
std::string g_loaded_path;

void unloadLocked() {
    if (g_ctx != nullptr) {
        llama_free(g_ctx);
        g_ctx = nullptr;
    }
    if (g_model != nullptr) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
    g_loaded_path.clear();
}
}  // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_dev_nullwave_app_data_engine_LlamaNativeBridge_nativeLoadModel(
    JNIEnv* env,
    jobject /* thiz */,
    jstring modelPath,
    jint nCtx,
    jint nThreads,
    jboolean noRepack
) {
    std::lock_guard<std::mutex> lock(g_mutex);
    const char* rawPath = env->GetStringUTFChars(modelPath, nullptr);
    if (!rawPath) return JNI_FALSE;
    std::string path(rawPath);
    env->ReleaseStringUTFChars(modelPath, rawPath);

    if (g_model != nullptr && g_loaded_path == path) {
        return JNI_TRUE;
    }

    unloadLocked();
    llama_backend_init();

    llama_model_params mparams = llama_model_default_params();
    mparams.use_mmap = true;
    mparams.use_mlock = false;
    (void)noRepack;  // Managed via GGML CPU repack configuration on supported builds

    g_model = llama_model_load_from_file(path.c_str(), mparams);
    if (!g_model) {
        LOGE("Failed to load GGUF model at %s", path.c_str());
        return JNI_FALSE;
    }

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = static_cast<uint32_t>(nCtx > 512 ? nCtx : 2048);
    cparams.n_threads = nThreads > 0 ? nThreads : 4;
    cparams.n_threads_batch = cparams.n_threads;

    g_ctx = llama_init_from_model(g_model, cparams);
    if (!g_ctx) {
        LOGE("Failed to initialize llama context");
        unloadLocked();
        return JNI_FALSE;
    }

    g_loaded_path = path;
    LOGI("Loaded GGUF model: %s (ctx=%u, threads=%d)", path.c_str(), cparams.n_ctx, cparams.n_threads);
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_dev_nullwave_app_data_engine_LlamaNativeBridge_nativeAbort(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    g_abort.store(true);
}

JNIEXPORT void JNICALL
Java_dev_nullwave_app_data_engine_LlamaNativeBridge_nativeUnload(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    g_abort.store(true);
    std::lock_guard<std::mutex> lock(g_mutex);
    unloadLocked();
}

JNIEXPORT jint JNICALL
Java_dev_nullwave_app_data_engine_LlamaNativeBridge_nativeGenerate(
    JNIEnv* env,
    jobject thiz,
    jstring promptStr,
    jfloat temperature,
    jfloat topP,
    jfloat repeatPenalty,
    jint maxTokens
) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_model || !g_ctx) {
        return -1;
    }

    g_abort.store(false);
    const char* rawPrompt = env->GetStringUTFChars(promptStr, nullptr);
    if (!rawPrompt) return -2;
    std::string prompt(rawPrompt);
    env->ReleaseStringUTFChars(promptStr, rawPrompt);

    const llama_vocab* vocab = llama_model_get_vocab(g_model);
    std::vector<llama_token> tokens(prompt.size() + 32);
    int nTokens = llama_tokenize(
        vocab,
        prompt.c_str(),
        static_cast<int32_t>(prompt.size()),
        tokens.data(),
        static_cast<int32_t>(tokens.size()),
        true,
        true
    );
    if (nTokens < 0) {
        tokens.resize(static_cast<size_t>(-nTokens));
        nTokens = llama_tokenize(
            vocab,
            prompt.c_str(),
            static_cast<int32_t>(prompt.size()),
            tokens.data(),
            static_cast<int32_t>(tokens.size()),
            true,
            true
        );
    }
    if (nTokens <= 0) return -3;
    tokens.resize(static_cast<size_t>(nTokens));

    llama_memory_clear(llama_get_memory(g_ctx), true);

    llama_batch batch = llama_batch_get_one(tokens.data(), nTokens);
    if (llama_decode(g_ctx, batch) != 0) {
        LOGE("Initial llama_decode failed");
        return -4;
    }

    llama_sampler* sampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
    llama_sampler_chain_add(sampler, llama_sampler_init_penalties(64, repeatPenalty, 0.0f, 0.0f));
    llama_sampler_chain_add(sampler, llama_sampler_init_top_p(topP, 1));
    llama_sampler_chain_add(sampler, llama_sampler_init_temp(temperature));
    llama_sampler_chain_add(sampler, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    jclass cls = env->GetObjectClass(thiz);
    jmethodID onTokenMethod = env->GetMethodID(cls, "onNativeToken", "(Ljava/lang/String;)V");

    int generated = 0;
    const int limit = maxTokens > 0 ? maxTokens : 512;
    char pieceBuf[256];

    while (generated < limit && !g_abort.load()) {
        llama_token next = llama_sampler_sample(sampler, g_ctx, -1);
        if (llama_vocab_is_eog(vocab, next)) {
            break;
        }
        int len = llama_token_to_piece(vocab, next, pieceBuf, sizeof(pieceBuf) - 1, 0, true);
        if (len > 0 && onTokenMethod != nullptr) {
            pieceBuf[len] = '\0';
            jstring jpiece = env->NewStringUTF(pieceBuf);
            if (jpiece != nullptr) {
                env->CallVoidMethod(thiz, onTokenMethod, jpiece);
                env->DeleteLocalRef(jpiece);
            }
        }
        llama_batch nextBatch = llama_batch_get_one(&next, 1);
        if (llama_decode(g_ctx, nextBatch) != 0) {
            break;
        }
        generated++;
    }

    llama_sampler_free(sampler);
    return generated;
}

}  // extern "C"

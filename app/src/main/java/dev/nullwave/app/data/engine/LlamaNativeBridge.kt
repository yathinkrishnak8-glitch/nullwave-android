package dev.nullwave.app.data.engine

/**
 * JNI wrapper for libnullwave_llama.so (compiled for arm64-v8a against llama.cpp).
 * Fails cleanly if the native shared library was not bundled into the APK.
 */
class LlamaNativeBridge {
    @Volatile
    private var tokenListener: ((String) -> Unit)? = null

    val isNativeAvailable: Boolean = nativeLoaded

    fun loadModel(path: String, contextLength: Int, threads: Int, noRepack: Boolean): Boolean {
        if (!isNativeAvailable) return false
        return nativeLoadModel(path, contextLength, threads, noRepack)
    }

    fun generate(
        prompt: String,
        temperature: Float,
        topP: Float,
        repeatPenalty: Float,
        maxTokens: Int,
        onToken: (String) -> Unit
    ): Int {
        if (!isNativeAvailable) return -100
        tokenListener = onToken
        return try {
            nativeGenerate(prompt, temperature, topP, repeatPenalty, maxTokens)
        } finally {
            tokenListener = null
        }
    }

    fun abort() {
        if (isNativeAvailable) nativeAbort()
    }

    fun unload() {
        if (isNativeAvailable) nativeUnload()
    }

    @Suppress("unused")
    fun onNativeToken(piece: String) {
        tokenListener?.invoke(piece)
    }

    private external fun nativeLoadModel(
        modelPath: String,
        nCtx: Int,
        nThreads: Int,
        noRepack: Boolean
    ): Boolean

    private external fun nativeGenerate(
        prompt: String,
        temperature: Float,
        topP: Float,
        repeatPenalty: Float,
        maxTokens: Int
    ): Int

    private external fun nativeAbort()
    private external fun nativeUnload()

    companion object {
        private val nativeLoaded: Boolean = try {
            System.loadLibrary("nullwave_llama")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }
}

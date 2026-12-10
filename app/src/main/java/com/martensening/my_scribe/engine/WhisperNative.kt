package com.martensening.my_scribe.engine

/** JNI entry points of `whisper_jni.cpp`. Use through [WhisperEngine], which keeps calls on one thread. */
internal object WhisperNative {
    /** Receives callbacks from the transcription thread while [nativeTranscribe] runs. */
    interface Listener {
        fun onProgress(percent: Int)

        /** UTF-8 text of one segment, decoded leniently on the Kotlin side. */
        fun onSegment(utf8: ByteArray, startMs: Long, endMs: Long)
    }

    const val STATUS_OK = 0
    const val STATUS_ABORTED = 1

    @Volatile private var loaded = false

    /** Loads the JNI library and lets ggml register the best CPU backend found in [nativeLibraryDir]. */
    @Synchronized
    fun load(nativeLibraryDir: String) {
        if (loaded) return
        System.loadLibrary("myscribe")
        nativeLoadBackends(nativeLibraryDir)
        loaded = true
    }

    external fun nativeLoadBackends(directory: String)
    external fun nativeCreate(modelPath: String): Long
    external fun nativeFree(handle: Long)
    external fun nativeResetAbort(handle: Long)
    external fun nativeAbort(handle: Long)
    external fun nativeLanguage(handle: Long): String
    external fun nativeTranscribe(
        handle: Long,
        samples: java.nio.FloatBuffer,
        count: Int,
        language: String,
        threads: Int,
        listener: Listener,
    ): Int
}

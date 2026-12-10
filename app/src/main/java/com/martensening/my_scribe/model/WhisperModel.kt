package com.martensening.my_scribe.model

/**
 * The Whisper models My Scribe offers, all multilingual and quantized, from the whisper.cpp model
 * repository. Size and SHA-256 are checked after every download.
 */
enum class WhisperModel(
    val id: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
) {
    BASE(
        id = "base",
        fileName = "ggml-base-q5_1.bin",
        sizeBytes = 59_707_625L,
        sha256 = "422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898",
    ),
    SMALL(
        id = "small",
        fileName = "ggml-small-q5_1.bin",
        sizeBytes = 190_085_487L,
        sha256 = "ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb",
    ),
    LARGE_TURBO(
        id = "large-v3-turbo",
        fileName = "ggml-large-v3-turbo-q5_0.bin",
        sizeBytes = 574_041_195L,
        sha256 = "394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2",
    );

    val url: String get() = "$BASE_URL/$fileName"

    companion object {
        val DEFAULT = SMALL
        private const val BASE_URL = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main"

        fun fromId(id: String?): WhisperModel = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

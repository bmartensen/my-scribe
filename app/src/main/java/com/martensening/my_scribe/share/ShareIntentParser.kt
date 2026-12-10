package com.martensening.my_scribe.share

/**
 * What an incoming share carries, read from the Intent by [ShareActivity] so that the decision below
 * stays plain Kotlin and testable without Android.
 *
 * @param streams content URIs from `EXTRA_STREAM` and the clip data, in that order
 */
data class IncomingShare(val action: String?, val mimeType: String?, val streams: List<String>)

sealed interface ShareParseResult {
    data class Audio(val uri: String, val mimeType: String?) : ShareParseResult

    /** Nothing to transcribe: wrong action, no stream, or not audio. */
    data object NoAudio : ShareParseResult
}

object ShareIntentParser {
    const val ACTION_SEND = "android.intent.action.SEND"

    private val audioExtensions = setOf("opus", "ogg", "oga", "m4a", "mp4", "aac", "mp3", "wav", "amr", "3gp", "flac", "webm")
    private val genericTypes = setOf("*/*", "application/octet-stream")

    fun parse(share: IncomingShare): ShareParseResult {
        if (share.action != ACTION_SEND) return ShareParseResult.NoAudio
        val uri = share.streams.firstOrNull { it.isNotBlank() } ?: return ShareParseResult.NoAudio
        val type = share.mimeType?.lowercase()?.substringBefore(';')?.trim()
        val accepted = when {
            type == null || type in genericTypes -> hasAudioExtension(uri)
            else -> isAudioType(type)
        }
        return if (accepted) ShareParseResult.Audio(uri, type) else ShareParseResult.NoAudio
    }

    fun isAudioType(type: String): Boolean =
        type.startsWith("audio/") || type == "application/ogg"

    private fun hasAudioExtension(uri: String): Boolean {
        val path = uri.substringBefore('?').substringBefore('#')
        val name = path.substringAfterLast('/')
        return '.' in name && name.substringAfterLast('.').lowercase() in audioExtensions
    }
}

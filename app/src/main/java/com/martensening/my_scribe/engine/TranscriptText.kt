package com.martensening.my_scribe.engine

/** Joins Whisper segments into readable text, the same way while streaming and when finished. */
object TranscriptText {
    private val whitespace = Regex("\\s+")

    /** A segment without Whisper's leading space, line breaks or runs of spaces. */
    fun clean(segment: String): String = segment.replace(whitespace, " ").trim()

    fun join(segments: List<String>): String =
        segments.map(::clean).filter { it.isNotEmpty() }.joinToString(" ")
}

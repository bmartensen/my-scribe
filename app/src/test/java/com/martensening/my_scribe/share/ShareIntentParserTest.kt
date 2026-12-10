package com.martensening.my_scribe.share

import com.martensening.my_scribe.share.ShareIntentParser.ACTION_SEND
import org.junit.Assert.assertEquals
import org.junit.Test

class ShareIntentParserTest {
    private val voiceNote = "content://com.whatsapp.provider.media/item/abc123"

    private fun parse(action: String? = ACTION_SEND, type: String? = "audio/ogg", vararg streams: String = arrayOf(voiceNote)) =
        ShareIntentParser.parse(IncomingShare(action, type, streams.toList()))

    @Test
    fun whatsAppVoiceNoteIsAccepted() {
        assertEquals(ShareParseResult.Audio(voiceNote, "audio/ogg"), parse())
    }

    @Test
    fun everyDeclaredAudioTypeIsAccepted() {
        for (type in listOf("audio/ogg", "audio/opus", "application/ogg", "audio/mpeg", "audio/mp4", "audio/x-wav", "audio/aac")) {
            assertEquals(type, ShareParseResult.Audio(voiceNote, type), parse(type = type))
        }
    }

    @Test
    fun typeParametersAndCaseAreIgnored() {
        assertEquals(ShareParseResult.Audio(voiceNote, "audio/ogg"), parse(type = "Audio/OGG; codecs=opus"))
    }

    @Test
    fun otherActionsAreRejected() {
        assertEquals(ShareParseResult.NoAudio, parse(action = "android.intent.action.SEND_MULTIPLE"))
        assertEquals(ShareParseResult.NoAudio, parse(action = "android.intent.action.VIEW"))
        assertEquals(ShareParseResult.NoAudio, parse(action = null))
    }

    @Test
    fun missingStreamIsRejected() {
        assertEquals(ShareParseResult.NoAudio, parse(streams = emptyArray()))
        assertEquals(ShareParseResult.NoAudio, parse(streams = arrayOf("")))
    }

    @Test
    fun nonAudioTypesAreRejected() {
        assertEquals(ShareParseResult.NoAudio, parse(type = "image/jpeg"))
        assertEquals(ShareParseResult.NoAudio, parse(type = "text/plain"))
        assertEquals(ShareParseResult.NoAudio, parse(type = "video/mp4"))
    }

    @Test
    fun genericTypeFallsBackToTheFileExtension() {
        val opus = "content://media/external/file/PTT-20261210-WA0001.opus"
        assertEquals(ShareParseResult.Audio(opus, "application/octet-stream"), parse(type = "application/octet-stream", streams = arrayOf(opus)))
        assertEquals(ShareParseResult.Audio("$opus?x=1", null), parse(type = null, streams = arrayOf("$opus?x=1")))
        assertEquals(ShareParseResult.NoAudio, parse(type = "*/*", streams = arrayOf("content://media/photo.jpg")))
        assertEquals(ShareParseResult.NoAudio, parse(type = null, streams = arrayOf(voiceNote)))
    }

    @Test
    fun firstUsableStreamWins() {
        val second = "content://provider/second.ogg"
        assertEquals(ShareParseResult.Audio(second, "audio/ogg"), parse(streams = arrayOf(" ", second)))
    }
}

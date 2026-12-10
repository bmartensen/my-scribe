package com.martensening.my_scribe.audio

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/** Loads the audio a transcription works on, reporting decoding progress 0..1. */
fun interface AudioSource {
    suspend fun load(onProgress: (Float) -> Unit): PcmAudio
}

/** The shared content could not be read (permission revoked, file gone). */
class AudioUnreadableException(cause: Throwable? = null) : IOException("Shared audio unreadable", cause)

/**
 * Audio shared from another app. The content URI is copied into the app cache first, because
 * MediaExtractor needs a seekable file, and the copy is deleted as soon as decoding ends, also on
 * failure or cancellation.
 */
class SharedAudioSource(private val context: Context, private val uri: Uri) : AudioSource {
    override suspend fun load(onProgress: (Float) -> Unit): PcmAudio {
        val directory = File(context.cacheDir, "shared").apply { mkdirs() }
        val copy = File(directory, "${UUID.randomUUID()}.audio")
        try {
            withContext(Dispatchers.IO) {
                try {
                    val input = context.contentResolver.openInputStream(uri) ?: throw AudioUnreadableException()
                    input.use { source -> copy.outputStream().use { source.copyTo(it, 64 * 1024) } }
                } catch (failure: SecurityException) {
                    throw AudioUnreadableException(failure)
                } catch (failure: IOException) {
                    throw failure as? AudioUnreadableException ?: AudioUnreadableException(failure)
                }
            }
            return AudioDecoder.decode(copy, onProgress)
        } finally {
            copy.delete()
        }
    }

    companion object {
        /** Removes copies left behind when the process was killed during decoding. */
        fun clearStaleCopies(context: Context) {
            File(context.cacheDir, "shared").listFiles()?.forEach { it.delete() }
        }
    }
}

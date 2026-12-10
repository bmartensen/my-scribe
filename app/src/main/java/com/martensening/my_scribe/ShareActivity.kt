package com.martensening.my_scribe

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.martensening.my_scribe.audio.AudioSource
import com.martensening.my_scribe.audio.SharedAudioSource
import com.martensening.my_scribe.engine.WhisperEngine
import com.martensening.my_scribe.share.IncomingShare
import com.martensening.my_scribe.share.ShareIntentParser
import com.martensening.my_scribe.share.ShareParseResult
import com.martensening.my_scribe.ui.NoSharedAudioException
import com.martensening.my_scribe.ui.ScribeSheet
import com.martensening.my_scribe.ui.ScribeViewModel
import com.martensening.my_scribe.ui.theme.MyScribeTheme

/**
 * Share target for voice messages. Transcription starts as soon as the sheet opens; closing the sheet
 * stops it and frees the model. The view model keeps the work across rotation.
 */
class ShareActivity : ComponentActivity() {
    private val viewModel: ScribeViewModel by viewModels {
        val app = scribeApp
        val shared = parse(intent)
        viewModelFactory {
            initializer {
                val source = if (shared != null) SharedAudioSource(app, shared) else AudioSource { throw NoSharedAudioException() }
                ScribeViewModel(
                    audioSource = source,
                    models = { onProgress -> app.models.ensure(app.settings.model.value, onProgress) },
                    engineFactory = { model -> WhisperEngine(model, app.applicationInfo.nativeLibraryDir) },
                    initialLanguage = app.settings.language.value,
                    releaseScope = app.appScope,
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            // Long messages take minutes; the screen must not turn off and pause the work.
            LaunchedEffect(state.isWorking) {
                if (state.isWorking) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            MyScribeTheme {
                ScribeSheet(
                    state = state,
                    onCopy = ::copy,
                    onLanguage = viewModel::selectLanguage,
                    onRetry = viewModel::retry,
                    onClose = ::finish,
                )
            }
        }
    }

    private fun copy(text: String) {
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), text))
    }

    private fun parse(intent: Intent): Uri? {
        val streams = buildList {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { add(it) }
            intent.clipData?.let { clip -> for (index in 0 until clip.itemCount) clip.getItemAt(index).uri?.let { add(it) } }
        }
        val result = ShareIntentParser.parse(IncomingShare(intent.action, intent.type, streams.map(Uri::toString)))
        return (result as? ShareParseResult.Audio)?.let { audio -> streams.first { it.toString() == audio.uri } }
    }
}

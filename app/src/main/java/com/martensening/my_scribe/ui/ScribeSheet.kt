package com.martensening.my_scribe.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.martensening.my_scribe.R
import com.martensening.my_scribe.engine.Language
import com.martensening.my_scribe.ui.theme.MyScribeTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The share overlay: a bottom sheet with progress, the text as it arrives, and three actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScribeSheet(
    state: ScribeUiState,
    onCopy: (String) -> Unit,
    onLanguage: (Language) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onClose() }
    }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState) {
        ScribeContent(state, onCopy, onLanguage, onRetry, close)
    }
}

@Composable
private fun ScribeContent(
    state: ScribeUiState,
    onCopy: (String) -> Unit,
    onLanguage: (Language) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, bottom = 16.dp)) {
        Column(modifier = Modifier.padding(end = 8.dp)) {
            StatusLine(state)
            Spacer(Modifier.size(8.dp))
            val progress = state.progress
            if (progress != null) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.size(16.dp))
            Transcript(state)
        }
        Spacer(Modifier.size(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.phase is Phase.Failed && state.phase.error.canRetry) {
                FilledTonalButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
            } else {
                CopyButton(text = state.text, onCopy = onCopy)
            }
            Spacer(Modifier.weight(1f))
            LanguagePills(selected = state.language, onSelect = onLanguage)
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close))
            }
        }
    }
}

@Composable
private fun StatusLine(state: ScribeUiState) {
    val phase = state.phase
    val text = when (phase) {
        Phase.Preparing -> stringResource(R.string.status_preparing)
        is Phase.Decoding -> stringResource(R.string.status_decoding)
        is Phase.DownloadingModel -> stringResource(R.string.status_downloading, (phase.progress * 100).toInt())
        is Phase.Transcribing -> stringResource(R.string.status_transcribing, phase.percent)
        Phase.Done -> when (state.detectedLanguage) {
            Language.DE -> stringResource(R.string.status_done_language, stringResource(R.string.language_german))
            Language.EN -> stringResource(R.string.status_done_language, stringResource(R.string.language_english))
            else -> stringResource(R.string.status_done)
        }
        is Phase.Failed -> stringResource(phase.error.messageRes)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (phase is Phase.Failed) {
            Icon(
                painterResource(R.drawable.ic_error), contentDescription = null,
                tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = if (phase is Phase.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Scrollable, selectable text that follows new segments while the reader is at its end. */
@Composable
private fun Transcript(state: ScribeUiState) {
    val scroll = rememberScrollState()
    var followEnd by remember { mutableStateOf(true) }
    val slack = with(LocalDensity.current) { 32.dp.roundToPx() }
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.isScrollInProgress }.collect { scrolling ->
            if (!scrolling) followEnd = scroll.value >= scroll.maxValue - slack
        }
    }
    LaunchedEffect(scroll.maxValue) {
        if (followEnd) scroll.animateScrollTo(scroll.maxValue)
    }
    Box(modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp, max = 360.dp).verticalScroll(scroll)) {
        if (state.text.isEmpty() && state.phase == Phase.Done) {
            Text(
                stringResource(R.string.result_empty),
                style = MaterialTheme.typography.bodyLarge,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            SelectionContainer {
                Text(state.text, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun CopyButton(text: String, onCopy: (String) -> Unit) {
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1_500)
            copied = false
        }
    }
    FilledTonalButton(
        onClick = { onCopy(text); copied = true },
        enabled = text.isNotEmpty(),
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
    ) {
        Icon(
            painterResource(if (copied) R.drawable.ic_check else R.drawable.ic_copy),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.IconSize),
        )
        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Text(stringResource(if (copied) R.string.action_copied else R.string.action_copy))
    }
}

private val ScribeError.canRetry: Boolean
    get() = this == ScribeError.DOWNLOAD_FAILED || this == ScribeError.NOT_ENOUGH_SPACE || this == ScribeError.TRANSCRIPTION_FAILED

private val ScribeError.messageRes: Int
    get() = when (this) {
        ScribeError.NO_AUDIO -> R.string.error_no_audio
        ScribeError.UNREADABLE -> R.string.error_unreadable
        ScribeError.UNSUPPORTED -> R.string.error_unsupported
        ScribeError.EMPTY_AUDIO -> R.string.error_empty_audio
        ScribeError.DOWNLOAD_FAILED -> R.string.error_download
        ScribeError.NOT_ENOUGH_SPACE -> R.string.error_space
        ScribeError.MODEL_DAMAGED -> R.string.error_model
        ScribeError.TRANSCRIPTION_FAILED -> R.string.error_transcription
    }

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ScribeContentPreview() {
    MyScribeTheme {
        ScribeContent(
            ScribeUiState(
                phase = Phase.Transcribing(42),
                text = "Hallo, ich wollte nur kurz Bescheid sagen, dass ich heute etwas später komme.",
            ),
            {}, {}, {}, {}
        )
    }
}

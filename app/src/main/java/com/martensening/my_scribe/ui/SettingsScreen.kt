package com.martensening.my_scribe.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.martensening.my_scribe.R
import com.martensening.my_scribe.engine.Language
import com.martensening.my_scribe.model.ModelStatus
import com.martensening.my_scribe.model.WhisperModel
import com.martensening.my_scribe.ui.theme.MyScribeTheme

/** What the settings screen shows and changes; the activity connects it to settings and models. */
data class SettingsUiState(
    val selectedModel: WhisperModel = WhisperModel.DEFAULT,
    val modelStatus: Map<WhisperModel, ModelStatus> = emptyMap(),
    val language: Language = Language.AUTO,
    val version: String = "",
)

/** The launcher screen: models, default language and About; sharing is where the work happens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onSelectModel: (WhisperModel) -> Unit,
    onDownload: (WhisperModel) -> Unit,
    onDelete: (WhisperModel) -> Unit,
    onLanguage: (Language) -> Unit,
    onOpenAbout: () -> Unit,
) {
    var deleting by rememberSaveable { mutableStateOf<WhisperModel?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_app_logo),
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                        )
                        Text(stringResource(R.string.app_name))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                stringResource(R.string.settings_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            SectionLabel(stringResource(R.string.settings_section_model))
            WhisperModel.entries.forEach { model ->
                ModelItem(
                    model = model,
                    selected = model == state.selectedModel,
                    status = state.modelStatus[model] ?: ModelStatus.NotInstalled,
                    onSelect = { onSelectModel(model) },
                    onDownload = { onDownload(model) },
                    onDelete = { deleting = model },
                )
            }
            SectionLabel(stringResource(R.string.settings_section_language))
            ListItem(
                headlineContent = { Text(stringResource(R.string.default_language)) },
                supportingContent = {
                    Column {
                        Text(stringResource(R.string.default_language_summary))
                        LanguagePills(state.language, onLanguage, Modifier.padding(top = 8.dp))
                    }
                },
                leadingContent = { Icon(painterResource(R.drawable.ic_translate), contentDescription = null) },
            )
            SectionLabel(stringResource(R.string.settings_section_info))
            ListItem(
                headlineContent = { Text(stringResource(R.string.about_title)) },
                supportingContent = { Text(stringResource(R.string.about_summary, state.version)) },
                leadingContent = { Icon(painterResource(R.drawable.ic_info), contentDescription = null) },
                trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenAbout),
            )
        }
    }
    deleting?.let { model ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_model_title)) },
            text = { Text(stringResource(R.string.delete_model_message, stringResource(model.titleRes))) },
            confirmButton = {
                TextButton(onClick = { onDelete(model); deleting = null }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun ModelItem(
    model: WhisperModel,
    selected: Boolean,
    status: ModelStatus,
    onSelect: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    val size = "${model.displayName} · ${model.sizeBytes / 1_000_000} MB"
    ListItem(
        headlineContent = { Text(stringResource(model.titleRes)) },
        supportingContent = {
            when (status) {
                is ModelStatus.Downloading -> Column {
                    Text(stringResource(R.string.model_downloading, (status.progress * 100).toInt()))
                    LinearProgressIndicator(
                        progress = { status.progress },
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                }
                ModelStatus.Installed -> Text("$size · ${stringResource(R.string.model_installed)}")
                is ModelStatus.Failed -> Text("$size · ${stringResource(R.string.model_failed)}", color = MaterialTheme.colorScheme.error)
                ModelStatus.NotInstalled -> Text(size)
            }
        },
        leadingContent = { RadioButton(selected = selected, onClick = null) },
        trailingContent = {
            when (status) {
                ModelStatus.Installed -> IconButton(onClick = onDelete) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.action_delete_model))
                }
                is ModelStatus.Downloading -> IconButton(onClick = onDelete) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_cancel_download))
                }
                else -> IconButton(onClick = onDownload) {
                    Icon(painterResource(R.drawable.ic_download), contentDescription = stringResource(R.string.action_download))
                }
            }
        },
        modifier = Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
    )
}

val WhisperModel.titleRes: Int
    get() = when (this) {
        WhisperModel.BASE -> R.string.model_base
        WhisperModel.SMALL -> R.string.model_small
        WhisperModel.LARGE_TURBO -> R.string.model_large
    }

/** Product names of the models, the same in every language. */
private val WhisperModel.displayName: String
    get() = when (this) {
        WhisperModel.BASE -> "Base"
        WhisperModel.SMALL -> "Small"
        WhisperModel.LARGE_TURBO -> "Large v3 Turbo"
    }

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    MyScribeTheme {
        SettingsScreen(
            SettingsUiState(
                modelStatus = mapOf(
                    WhisperModel.BASE to ModelStatus.NotInstalled,
                    WhisperModel.SMALL to ModelStatus.Installed,
                    WhisperModel.LARGE_TURBO to ModelStatus.Downloading(0.34f),
                ),
                version = "0.1.0",
            ),
            {}, {}, {}, {}, {}
        )
    }
}

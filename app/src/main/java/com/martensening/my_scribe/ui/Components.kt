package com.martensening.my_scribe.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.martensening.my_scribe.R
import com.martensening.my_scribe.engine.Language

/** Auto / DE / EN as compact pills, used in the overlay and in the settings. */
@Composable
fun LanguagePills(selected: Language, onSelect: (Language) -> Unit, modifier: Modifier = Modifier) {
    val languages = Language.entries
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        languages.forEachIndexed { index, language ->
            SegmentedButton(
                selected = language == selected,
                onClick = { onSelect(language) },
                shape = SegmentedButtonDefaults.itemShape(index, languages.size),
                icon = {},
                label = { Text(stringResource(language.labelRes)) },
            )
        }
    }
}

val Language.labelRes: Int
    get() = when (this) {
        Language.AUTO -> R.string.language_auto
        Language.DE -> R.string.language_de
        Language.EN -> R.string.language_en
    }

/** Section heading of the settings, as in My Audio. */
@Composable
fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp)
    )
}

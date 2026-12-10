package com.martensening.my_scribe.settings

import android.content.Context
import androidx.core.content.edit
import com.martensening.my_scribe.engine.Language
import com.martensening.my_scribe.model.WhisperModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The two choices of the settings screen, saved immediately. */
class AppSettings(context: Context) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _model = MutableStateFlow(WhisperModel.fromId(preferences.getString(KEY_MODEL, null)))
    val model: StateFlow<WhisperModel> = _model.asStateFlow()

    private val _language = MutableStateFlow(Language.fromCode(preferences.getString(KEY_LANGUAGE, null)))
    val language: StateFlow<Language> = _language.asStateFlow()

    /** Whether the first start already began downloading the default model. */
    var firstDownloadStarted: Boolean
        get() = preferences.getBoolean(KEY_FIRST_DOWNLOAD, false)
        set(value) = preferences.edit { putBoolean(KEY_FIRST_DOWNLOAD, value) }

    fun setModel(model: WhisperModel) {
        preferences.edit { putString(KEY_MODEL, model.id) }
        _model.value = model
    }

    fun setLanguage(language: Language) {
        preferences.edit { putString(KEY_LANGUAGE, language.code) }
        _language.value = language
    }

    private companion object {
        const val KEY_MODEL = "model"
        const val KEY_LANGUAGE = "language"
        const val KEY_FIRST_DOWNLOAD = "firstDownloadStarted"
    }
}

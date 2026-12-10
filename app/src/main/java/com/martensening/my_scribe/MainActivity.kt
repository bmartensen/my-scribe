package com.martensening.my_scribe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.martensening.my_scribe.ui.AboutDialog
import com.martensening.my_scribe.ui.SettingsScreen
import com.martensening.my_scribe.ui.SettingsUiState
import com.martensening.my_scribe.ui.theme.MyScribeTheme

/** Launcher screen: model management and default language. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = scribeApp
        // First start: fetch the default model right away, so the first shared message needs no wait.
        if (!app.settings.firstDownloadStarted) {
            app.settings.firstDownloadStarted = true
            val model = app.settings.model.value
            if (!app.models.isInstalled(model)) app.models.download(model)
        }
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        setContent {
            val model by app.settings.model.collectAsStateWithLifecycle()
            val language by app.settings.language.collectAsStateWithLifecycle()
            val status by app.models.status.collectAsStateWithLifecycle()
            var aboutOpen by rememberSaveable { mutableStateOf(false) }
            MyScribeTheme {
                SettingsScreen(
                    state = SettingsUiState(model, status, language, version),
                    onSelectModel = { selected ->
                        app.settings.setModel(selected)
                        if (!app.models.isInstalled(selected)) app.models.download(selected)
                    },
                    onDownload = { app.models.download(it) },
                    onDelete = { app.models.delete(it) },
                    onLanguage = app.settings::setLanguage,
                    onOpenAbout = { aboutOpen = true },
                )
                if (aboutOpen) AboutDialog(version = version, onDismiss = { aboutOpen = false })
            }
        }
    }
}

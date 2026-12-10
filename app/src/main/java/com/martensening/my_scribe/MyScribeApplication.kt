package com.martensening.my_scribe

import android.app.Application
import android.content.Context
import com.martensening.my_scribe.audio.SharedAudioSource
import com.martensening.my_scribe.model.ModelManager
import com.martensening.my_scribe.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MyScribeApplication : Application() {
    /** Work that outlives a screen: model downloads and freeing a model after the overlay closed. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings by lazy { AppSettings(this) }
    val models by lazy { ModelManager(filesDir, appScope) }

    override fun onCreate() {
        super.onCreate()
        SharedAudioSource.clearStaleCopies(this)
    }
}

val Context.scribeApp: MyScribeApplication get() = applicationContext as MyScribeApplication

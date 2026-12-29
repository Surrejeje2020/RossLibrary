package com.rosslibrary

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.IntentCompat
import com.rosslibrary.ui.App
import com.rosslibrary.ui.AppViewModel
import com.rosslibrary.ui.RossLibraryTheme

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readShared(intent)
        setContent { RossLibraryTheme { App(model) } }
    }

    /** Al ritorno dalle impostazioni, l'aggiornamento in attesa del permesso riprende. Qui parte anche la copia settimanale. */
    override fun onResume() {
        super.onResume()
        val app = application as RossLibraryApp
        app.updates.onResume()
        app.autoBackup.onOpen()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readShared(intent)
    }

    private fun readShared(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { model.sharedImage.value = it }
            ?: intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let { model.sharedText.value = it }
    }
}

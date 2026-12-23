package com.rosslibrary.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosslibrary.BuildConfig
import com.rosslibrary.update.UpdateInfo
import com.rosslibrary.update.UpdateManager
import com.rosslibrary.update.UpdateState
import java.text.DateFormat
import java.util.Date

@Composable
fun AboutScreen(updates: UpdateManager, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        HeaderBar("About", start = { IconAction(AppIcons.Back, "Back", onClose) })
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(14.dp), Arrangement.spacedBy(14.dp)) {
            ListCard {
                Column(Modifier.padding(14.dp), Arrangement.spacedBy(10.dp)) {
                    Text("RossLibrary ${BuildConfig.VERSION_NAME}", color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    if (updates.enabled) Updates(updates) else Note("Test build: updates only work in the signed version downloaded from GitHub Releases.")
                }
            }
            Note("Catalogue: OPAC SBN. Covers and missing data: Open Library. Photos are read on the phone and never sent.")
            Note("Font: Ubuntu Sans, Ubuntu Font Licence 1.0.")
        }
    }
}

@Composable
private fun Updates(updates: UpdateManager) {
    val context = LocalContext.current
    val state by updates.state.collectAsStateWithLifecycle()
    val available by updates.available.collectAsStateWithLifecycle(null)
    val lastCheck by updates.lastCheck.collectAsStateWithLifecycle(null)
    when (val s = state) {
        UpdateState.Checking -> Busy("Checking…")
        is UpdateState.Downloading -> {
            Text("Downloading version ${s.info.versionName}", color = Yaru.Text)
            val total = s.total ?: 0
            if (total > 0) {
                LinearProgressIndicator({ (s.done.toFloat() / total).coerceIn(0f, 1f) }, Modifier.fillMaxWidth(), Yaru.Accent, Yaru.Border)
                Note("${UpdateText.megabytes(s.done)} of ${UpdateText.megabytes(total)}")
            } else {
                LinearProgressIndicator(Modifier.fillMaxWidth(), Yaru.Accent, Yaru.Border)
            }
            FlatButton("Cancel", onClick = updates::cancel)
        }
        is UpdateState.Verifying -> Busy("Checking the file and its signature…")
        is UpdateState.Installing -> Busy("Installing version ${s.info.versionName}…")
        is UpdateState.NeedsPermission -> {
            Note("Needed only once: on the screen that opens, turn on “Allow from this source”, then come back.")
            PrimaryButton("Allow installation") { runCatching { context.startActivity(updates.permissionIntent()) } }
        }
        is UpdateState.NeedsConfirmation -> {
            Note("Confirm the installation in the Android dialog.")
            s.intent?.let { PrimaryButton("Confirm installation") { runCatching { context.startActivity(it) } } }
        }
        is UpdateState.Failed -> {
            Text(UpdateText.error(s.error), color = Yaru.AccentText, fontSize = 14.sp)
            val info = s.info ?: available
            PrimaryButton("Try again") { if (info != null) updates.start(info) else updates.checkNow() }
        }
        else -> {
            val info = (s as? UpdateState.Available)?.info ?: available
            if (info != null) {
                Available(info) { updates.start(info) }
            } else {
                Note(
                    if (s == UpdateState.UpToDate) "You have the latest version."
                    else lastCheck?.let { "Last checked ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it))}." } ?: "Not checked yet.",
                )
                FlatButton("Check for updates", onClick = updates::checkNow)
            }
        }
    }
}

@Composable
private fun Available(info: UpdateInfo, onUpdate: () -> Unit) {
    Text("Version ${info.versionName} is available${info.size?.let { " · ${UpdateText.megabytes(it)}" }.orEmpty()}", color = Yaru.AccentText, fontWeight = FontWeight.Medium)
    if (info.notes.isNotBlank()) Note(info.notes.trim())
    PrimaryButton("Update", onClick = onUpdate)
}

@Composable
private fun Busy(text: String) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
    CircularProgressIndicator(Modifier.size(20.dp), Yaru.Accent, strokeWidth = 2.dp)
    Text(text, color = Yaru.Text, fontSize = 15.sp)
}

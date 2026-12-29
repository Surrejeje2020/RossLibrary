package com.rosslibrary.ui

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.rosslibrary.data.AutoBackup
import com.rosslibrary.update.UpdateInfo
import com.rosslibrary.update.UpdateManager
import com.rosslibrary.update.UpdateState
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date

@Composable
fun AboutScreen(model: AppViewModel, hasBooks: Boolean, onClose: () -> Unit) {
    val updates = model.updates
    Column(Modifier.fillMaxSize()) {
        HeaderBar("About", start = { IconAction(AppIcons.Back, "Back", onClose) })
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(14.dp), Arrangement.spacedBy(14.dp)) {
            ListCard {
                Column(Modifier.padding(14.dp), Arrangement.spacedBy(10.dp)) {
                    Text("RossLibrary ${BuildConfig.VERSION_NAME}", color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    if (updates.enabled) Updates(updates) else Note("Test build: updates only work in the signed version downloaded from GitHub Releases.")
                }
            }
            BackupCard(model, hasBooks)
            Note("Catalogue: OPAC SBN. Covers: Open Library and Apple Books. Missing data: Open Library. Photos are read on the phone and never sent.")
            Note("Font: Ubuntu Sans, Ubuntu Font Licence 1.0.")
        }
    }
}

@Composable
private fun BackupCard(model: AppViewModel, hasBooks: Boolean) {
    val context = LocalContext.current
    val message by model.backupMessage.collectAsStateWithLifecycle()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(model::saveBackup) }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(model::restoreBackup) }
    val auto by model.autoBackup.state.collectAsStateWithLifecycle()
    val choose = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(model.autoBackup::enable) }
    fun pick(open: () -> Unit) = try {
        open()
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No file app found", Toast.LENGTH_LONG).show()
    }
    ListCard {
        Column(Modifier.padding(14.dp), Arrangement.spacedBy(10.dp)) {
            Text("Backup", color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Note("Your books are only on this phone. Save them to a file, for example on Google Drive, so you can bring them back.")
            message?.let { Text(it, Modifier.padding(horizontal = 4.dp), color = Yaru.AccentText, fontSize = 14.sp) }
            PrimaryButton("Save a backup", enabled = hasBooks) { pick { save.launch("RossLibrary-${LocalDate.now()}.json") } }
            // Alcune app di file non riconoscono il tipo JSON: si mostrano tutti e il contenuto si controlla dopo.
            RowDivider()
            Text("Every week, by itself", color = Yaru.Text, fontWeight = FontWeight.Medium, fontSize = 16.sp)
            val a = auto
            if (a == null) {
                Note("Choose a file once, on this phone or on Google Drive if it is offered. The app updates it every week, when you open it. On Drive it is safe even if you lose the phone.")
                FlatButton("Turn on automatic backup") { pick { choose.launch("RossLibrary-auto.json") } }
            } else {
                when (a.problem) {
                    AutoBackup.Problem.NOT_WRITTEN -> Text("The last automatic backup did not work. Try again, or choose another file.", Modifier.padding(horizontal = 4.dp), color = Yaru.AccentText, fontSize = 14.sp)
                    AutoBackup.Problem.SHRUNK -> Text("Your library is much smaller than in the last backup, so the file was not replaced. If this is right, tap “Back up now”.", Modifier.padding(horizontal = 4.dp), color = Yaru.AccentText, fontSize = 14.sp)
                    null -> Unit
                }
                Note("File: ${a.file}. " + if (a.last > 0) "Last backup: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(a.last))}." else "No backup yet.")
                FlatButton("Back up now", onClick = model.autoBackup::now)
                FlatButton("Choose another file") { pick { choose.launch("RossLibrary-auto.json") } }
                FlatButton("Turn off", onClick = model.autoBackup::disable)
            }
            RowDivider()
            FlatButton("Restore a backup") { pick { restore.launch(arrayOf("*/*")) } }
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

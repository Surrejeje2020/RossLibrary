package com.rosslibrary.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rosslibrary.data.Book
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

fun day(millis: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))

/** Il calendario lavora a mezzanotte UTC; l'app salva mezzogiorno locale, così il giorno resta quello scelto. */
private fun toPicker(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() * 86_400_000L
private fun fromPicker(utc: Long) = LocalDate.ofEpochDay(utc / 86_400_000L).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** [clear]: testo del pulsante che toglie la data, se si può togliere. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDialog(start: Long, clear: String? = null, onPick: (Long) -> Unit, onClose: () -> Unit) {
    val today = LocalDate.now().toEpochDay() * 86_400_000L
    val state = rememberDatePickerState(
        initialSelectedDateMillis = toPicker(if (start > 0) start else System.currentTimeMillis()),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today
            override fun isSelectableYear(year: Int) = year <= LocalDate.now().year
        },
    )
    DatePickerDialog(
        onClose,
        confirmButton = { TextButton({ state.selectedDateMillis?.let { onPick(fromPicker(it)) }; onClose() }) { Text("OK", color = Yaru.AccentText) } },
        dismissButton = {
            if (clear != null) TextButton({ onPick(0); onClose() }) { Text(clear, color = Yaru.Text) }
            else TextButton(onClose) { Text("Cancel", color = Yaru.Text) }
        },
    ) { DatePicker(state, showModeToggle = false, title = null) }
}

/** Quando è stato letto: serve alle statistiche. */
@Composable
fun ReadDateRow(b: Book, onDate: (Long) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    ListCard {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Change the date") { picking = true }.padding(horizontal = 14.dp, vertical = 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Text("Finished", Modifier.weight(1f), color = Yaru.Text, fontSize = 16.sp)
            Text(if (b.readAt > 0) day(b.readAt) else "When? Tap to set", color = if (b.readAt > 0) Yaru.Text else Yaru.AccentText, fontSize = 15.sp)
        }
    }
    if (picking) DayDialog(b.readAt, "Not sure", onDate) { picking = false }
}

@Composable
fun LoanCard(b: Book, onBack: () -> Unit) = ListCard {
    Column(Modifier.padding(14.dp), Arrangement.spacedBy(10.dp)) {
        Text("Lent to ${b.lentTo}", color = Yaru.AccentText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Note("Since ${day(b.lentAt)}")
        FlatButton("It’s back", onClick = onBack)
    }
}

@Composable
fun LoanScreen(book: Book, onClose: () -> Unit, onSave: (String, Long) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        HeaderBar("Lend a book", start = { IconAction(AppIcons.Back, "Back", onClose) })
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp), Arrangement.spacedBy(10.dp)) {
            Text(book.title, color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Field(name, "Who has it?") { name = it }
            FlatButton("Since ${day(date)}") { picking = true }
            PrimaryButton("Save", enabled = name.isNotBlank()) { onSave(name.trim(), date) }
            Note("The name stays in your library and its backups. It is never put in the question for Claude.")
        }
    }
    if (picking) DayDialog(date, onPick = { date = it }) { picking = false }
}

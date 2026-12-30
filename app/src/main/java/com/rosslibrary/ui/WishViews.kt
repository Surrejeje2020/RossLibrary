package com.rosslibrary.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rosslibrary.catalog.Words
import com.rosslibrary.data.Book
import java.io.File

/** Voto (solo per i libri letti) e note personali, nella pagina del libro. */
@Composable
fun MineCard(b: Book, onRating: (Int) -> Unit, onNotes: () -> Unit) = ListCard {
    if (b.read && !b.wished) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("My rating", Modifier.weight(1f), color = Yaru.Text, fontSize = 16.sp)
            Row(Modifier.selectableGroup()) {
                for (n in 1..5) {
                    // Toccare di nuovo lo stesso voto lo toglie.
                    Box(
                        Modifier.size(42.dp, 48.dp).selectable(b.rating == n, role = Role.RadioButton) { onRating(if (b.rating == n) 0 else n) }
                            .semantics { contentDescription = if (n == 1) "1 star" else "$n stars" },
                        Alignment.Center,
                    ) { Icon(if (n <= b.rating) AppIcons.StarFull else AppIcons.Star, null, Modifier.size(26.dp), tint = if (n <= b.rating) Yaru.AccentText else Yaru.TextSecondary) }
                }
            }
        }
        RowDivider()
    }
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Edit notes", onClick = onNotes).padding(horizontal = 14.dp, vertical = 12.dp), Arrangement.spacedBy(2.dp)) {
        Text("My notes", color = if (b.notes.isEmpty()) Yaru.Text else Yaru.TextSecondary, fontSize = if (b.notes.isEmpty()) 16.sp else 13.sp)
        Text(
            b.notes.ifEmpty { if (b.wished) "Who recommended it, where you saw it…" else "What you thought of it, a quote, a page…" },
            color = if (b.notes.isEmpty()) Yaru.TextSecondary else Yaru.Text, fontSize = if (b.notes.isEmpty()) 14.sp else 16.sp, maxLines = 12, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun NotesScreen(book: Book, onClose: () -> Unit, onSave: (String) -> Unit) {
    var notes by rememberSaveable { mutableStateOf(book.notes) }
    Column(Modifier.fillMaxSize()) {
        HeaderBar("My notes", start = { IconAction(AppIcons.Back, "Back", onClose) })
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp), Arrangement.spacedBy(10.dp)) {
            Text(book.title, color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Field(notes, "Notes", lines = 14) { notes = it }
            PrimaryButton("Save") { onSave(notes.trim()) }
        }
    }
}

/** I libri che sembrano da consultare: l'utente conferma in una volta sola. */
@Composable
fun ReferenceScreen(books: List<Book>, coverOf: (Book) -> File?, onClose: () -> Unit, onDone: (accepted: List<Long>, refused: List<Long>) -> Unit) {
    var refused by rememberSaveable { mutableStateOf(listOf<Long>()) }
    val (no, yes) = books.map { it.id }.partition { it in refused }
    Column(Modifier.fillMaxSize()) {
        HeaderBar("Reference books", start = { IconAction(AppIcons.Back, "Back", onClose) })
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
            item { Note("These look like books you look things up in, not books to read. Untick the ones you do want to read.", Modifier.padding(bottom = 8.dp)) }
            items(books, { it.id }) { b ->
                val on = b.id !in refused
                Row(
                    Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { refused = if (on) refused + b.id else refused - b.id }.padding(vertical = 8.dp),
                    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                ) {
                    Checkbox(on, null, Modifier.padding(start = 6.dp), colors = CheckboxDefaults.colors(checkedColor = Yaru.AccentButton))
                    Cover(b.title, b.author, coverOf(b))
                    TwoLines(b.title, joinDetails(b.author, b.dewey), Modifier.weight(1f))
                }
            }
        }
        PrimaryButton(
            if (yes.isEmpty()) "None of these" else if (yes.size == 1) "Mark 1 book as Reference" else "Mark ${yes.size} books as Reference",
            Modifier.navigationBarsPadding().padding(14.dp),
        ) { onDone(yes, no) }
    }
}

/** Scelta dei libri da cui far partire il libraio. */
@Composable
fun PickScreen(books: List<Book>, chosen: List<Long>, coverOf: (Book) -> File?, onChange: (List<Long>) -> Unit, onClose: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(books, query) {
        val words = Words.tokens(query)
        books.filter { b -> Words.fold("${b.title} ${b.author} ${b.tags}").let { t -> words.all(t::contains) } }.sortedWith(compareBy({ -it.rating }, { Words.fold(it.title) }))
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        HeaderBar("Start from these books", start = { IconAction(AppIcons.Back, "Back", onClose) })
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
            item { Field(query, "Title, author or keyword", Modifier.padding(bottom = 8.dp), search = true) { query = it } }
            if (shown.isEmpty()) item { Note("No books here.", Modifier.padding(top = 16.dp)) }
            items(shown, { it.id }) { b ->
                val on = b.id in chosen
                Row(
                    Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { onChange(if (on) chosen - b.id else chosen + b.id) }.padding(vertical = 8.dp),
                    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                ) {
                    Checkbox(on, null, Modifier.padding(start = 6.dp), colors = CheckboxDefaults.colors(checkedColor = Yaru.AccentButton))
                    Cover(b.title, b.author, coverOf(b))
                    TwoLines(b.title, joinDetails(b.author, if (b.rating > 0) "${b.rating}/5" else ""), Modifier.weight(1f))
                }
            }
        }
        PrimaryButton(if (chosen.isEmpty()) "Done" else if (chosen.size == 1) "Use 1 book" else "Use ${chosen.size} books", Modifier.navigationBarsPadding().padding(14.dp), onClick = onClose)
    }
}

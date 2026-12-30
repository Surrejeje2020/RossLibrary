package com.rosslibrary.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rosslibrary.catalog.Dewey
import com.rosslibrary.catalog.Words
import com.rosslibrary.data.Book
import java.io.File

@Composable
fun LibraryScreen(
    books: List<Book>?, wishes: List<Book>, filter: Int, onFilter: (Int) -> Unit, query: String, onQuery: (String) -> Unit, coverOf: (Book) -> File?, onAdd: () -> Unit, onPhoto: () -> Unit, onRead: (Book, Boolean) -> Unit, onBought: (Book) -> Unit,
    suggested: Int, onSuggested: () -> Unit, update: String?, backupProblem: Boolean, onAbout: () -> Unit, onStats: () -> Unit, onOpen: (Book) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        HeaderBar("Library", start = { IconAction(AppIcons.Info, "About", onAbout) }, end = {
            IconAction(AppIcons.Camera, "Photograph books", onPhoto)
            IconAction(AppIcons.Plus, "Add books", onAdd)
        }, side = 96.dp)
        if (update != null) PrimaryButton("Version $update is available", Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp), onClick = onAbout)
        if (backupProblem) FlatButton("The automatic backup needs you", Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp), icon = AppIcons.Info, onClick = onAbout)
        if (books == null) return
        if (books.isEmpty() && wishes.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(28.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                Text("Your shelves are empty", color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(
                    "Take a photo of a book, or of a whole shelf: the titles are read, looked up in the Italian library catalogue and put in order.",
                    color = Yaru.TextSecondary, fontSize = 15.sp, textAlign = TextAlign.Center,
                )
                PrimaryButton("Photograph your books", icon = AppIcons.Camera, onClick = onPhoto)
                FlatButton("Other ways to add", icon = AppIcons.Plus, onClick = onAdd)
            }
            return
        }
        val shelves = remember(books, wishes, query, filter) { if (filter == WISHLIST) shelves(wishes, query, 0) else shelves(books, query, filter) }
        LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(14.dp)) {
            item {
                Field(query, "Title, author or keyword", search = true, onChange = onQuery)
                ScrollingSegments(listOf("All", "To read", "Read", "Reference", "Wishlist"), filter, Modifier.padding(top = 12.dp), onFilter)
            }
            if (suggested > 0 && (filter == 0 || filter == REFERENCE) && query.isBlank()) item {
                FlatButton(if (suggested == 1) "1 book looks like a reference book" else "$suggested books look like reference books", Modifier.padding(top = 12.dp), icon = AppIcons.Info, onClick = onSuggested)
            }
            if (filter == 0 && query.isBlank() && books.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp).clickable(role = Role.Button, onClickLabel = "Open statistics", onClick = onStats).padding(horizontal = 4.dp, vertical = 12.dp)) {
                        Text("${books.size} books · ${books.count { it.read }} read", Modifier.weight(1f), color = Yaru.TextSecondary, fontSize = 14.sp)
                        Text("Statistics", color = Yaru.AccentText, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    }
                }
                val lent = books.filter { it.lentTo.isNotEmpty() }.sortedBy { it.lentAt }
                if (lent.isNotEmpty()) item {
                    Text("On loan", Modifier.padding(start = 4.dp, top = 6.dp, bottom = 8.dp).semantics { heading() }, color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    ListCard {
                        lent.forEachIndexed { i, b ->
                            if (i > 0) RowDivider()
                            TwoLines(b.title, "${b.lentTo} · since ${day(b.lentAt)}", Modifier.fillMaxWidth().clickable { onOpen(b) }.padding(horizontal = 14.dp, vertical = 12.dp))
                        }
                    }
                }
            }
            if (shelves.isEmpty()) item {
                if (filter == WISHLIST && wishes.isEmpty()) {
                    Column(Modifier.padding(top = 24.dp), Arrangement.spacedBy(14.dp)) {
                        Note("Books you would like to have. Search the catalogue, photograph one in a bookshop, or bring in the ones Claude suggests from the Librarian page.")
                        PrimaryButton("Add a book you want", icon = AppIcons.Plus, onClick = onAdd)
                    }
                } else if (filter == REFERENCE && query.isBlank()) {
                    Note("Dictionaries, catalogues, atlases: books you look things up in. Open a book and choose Reference.", Modifier.padding(top = 24.dp))
                } else Note("No books here.", Modifier.padding(top = 24.dp))
            }
            for ((shelf, content) in shelves) {
                item(key = "shelf-$shelf") {
                    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 8.dp, start = 4.dp, end = 4.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                        Folder()
                        Text(
                            shelf?.let { "${it}00 · ${Dewey.classes[it]}" } ?: "Not classified",
                            Modifier.weight(1f).semantics { heading() }, color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        )
                        Text("${content.size}", color = Yaru.TextSecondary, fontSize = 14.sp)
                    }
                }
                item(key = "books-$shelf") {
                    ListCard {
                        content.forEachIndexed { i, b ->
                            if (i > 0) RowDivider()
                            BookRow(b, coverOf(b), { if (b.wished) onBought(b) else onRead(b, !b.read) }) { onOpen(b) }
                        }
                    }
                }
            }
        }
    }
}

/** Le ultime due voci del filtro. */
const val REFERENCE = 3
const val WISHLIST = 4

/** Cartella di Yaru. */
@Composable
private fun Folder() = Box(Modifier.size(26.dp, 22.dp)) {
    Box(Modifier.size(12.dp, 8.dp).background(Color(0xFFA93A12), RoundedCornerShape(3.dp)))
    Box(Modifier.offset(y = 4.dp).size(26.dp, 18.dp).background(Yaru.Accent, RoundedCornerShape(3.dp)))
}

@Composable
private fun BookRow(b: Book, cover: File?, onToggle: () -> Unit, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Cover(b.title, b.author, cover)
        TwoLines(b.title, joinDetails(b.author, b.dewey.ifEmpty { if (b.pending) "looking up the shelf…" else "" }, if (b.rating > 0 && b.read) "${b.rating}/5" else "", if (b.lentTo.isNotEmpty()) "lent to ${b.lentTo}" else ""), Modifier.weight(1f))
        // "Reference" si cambia solo dalla scheda: qui un tocco per sbaglio lo farebbe diventare letto.
        val toggle = if (b.reference && !b.wished) Modifier else Modifier.clickable(role = Role.Button, onClickLabel = if (b.wished) "Move to library" else if (b.read) "Mark as to read" else "Mark as read", onClick = onToggle)
        Box(toggle.padding(horizontal = 8.dp, vertical = 12.dp)) {
            Tag(if (b.wished) "I have it" else if (b.reference) "Reference" else if (b.read) "Read" else "To read", b.read)
        }
    }
}

/** Scaffali in ordine Dewey; i libri senza codice in fondo. */
fun shelves(books: List<Book>, query: String, filter: Int): List<Pair<Int?, List<Book>>> {
    val words = Words.tokens(query)
    return books.filter { b ->
        when (filter) {
            1 -> !b.read && !b.reference
            2 -> b.read
            REFERENCE -> b.reference
            else -> true
        }
    }
        .filter { b -> Words.fold("${b.title} ${b.author} ${b.tags}").let { text -> words.all(text::contains) } }
        .sortedWith(compareBy({ it.dewey }, { Words.significant(it.author).lastOrNull().orEmpty() }, { Words.fold(it.title) }))
        .groupBy { Dewey.classOf(it.dewey) }.toList().sortedBy { it.first ?: 10 }
}

@Composable
fun DetailScreen(
    b: Book, cover: File?, onCover: () -> Unit, tab: Int, onTab: (Int) -> Unit, about: @Composable () -> Unit, onClose: () -> Unit, onRead: (Boolean) -> Unit, onReference: () -> Unit, onBought: () -> Unit, onRating: (Int) -> Unit, onNotes: () -> Unit, onReadAt: (Long) -> Unit, onLend: () -> Unit, onReturned: () -> Unit, onSimilar: () -> Unit, onEdit: () -> Unit, onShelf: () -> Unit, onEdition: () -> Unit, onFind: () -> Unit, onDelete: () -> Unit,
) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        HeaderBar("Book", start = { IconAction(AppIcons.Back, "Back", onClose) }, end = { IconAction(AppIcons.Edit, "Edit", onEdit) })
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp), Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClickLabel = "Change the cover", onClick = onCover), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                    Cover(b.title, b.author, cover, large = true)
                    Text("Change cover", Modifier.padding(bottom = 4.dp), color = Yaru.AccentText, fontSize = 13.sp)
                }
                Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                    Text(b.title, color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 21.sp)
                    if (b.author.isNotEmpty()) Text(b.author, color = Yaru.Text, fontSize = 16.sp)
                    Text(joinDetails(b.publisher, b.year), color = Yaru.TextSecondary, fontSize = 14.sp)
                }
            }
            Segments(listOf("Catalogue", "Back cover"), tab, onSelect = onTab)
            if (tab == 1) {
                about()
                return@Column
            }
            if (b.wished) PrimaryButton("I have it: move to library", icon = AppIcons.Library, onClick = onBought)
            else Segments(listOf("To read", "Read", "Reference"), if (b.reference) 2 else if (b.read) 1 else 0) { if (it == 2) onReference() else onRead(it == 1) }
            if (b.read && !b.wished) ReadDateRow(b, onReadAt)
            MineCard(b, onRating, onNotes)
            if (b.lentTo.isNotEmpty()) LoanCard(b, onReturned)
            ListCard {
                val shelf = Dewey.classOf(b.dewey)
                InfoRow("Shelf", shelf?.let { "${it}00 · ${Dewey.classes[it]}" } ?: "Not classified")
                RowDivider()
                InfoRow(
                    "Dewey number",
                    when {
                        b.dewey.isNotEmpty() -> joinDetails(b.dewey, b.deweyLabel)
                        b.pending -> "Not looked up yet: it needs a connection"
                        else -> "Not found in the catalogue"
                    },
                )
                b.isbn?.let { RowDivider(); InfoRow("ISBN", it) }
            }
            if (b.dewey.isEmpty()) PrimaryButton("Find a shelf", icon = AppIcons.Library, onClick = onShelf)
            else FlatButton("Change shelf", icon = AppIcons.Library, onClick = onShelf)
            FlatButton(if (b.publisher.isEmpty()) "Choose publisher and edition" else "Change edition", icon = AppIcons.Edit, onClick = onEdition)
            PrimaryButton("Find ebook or audiobook", icon = AppIcons.Search, onClick = onFind)
            if (!b.wished && b.lentTo.isEmpty()) FlatButton("Lend it", icon = AppIcons.Lend, onClick = onLend)
            if (!b.wished) FlatButton("Find something like this", icon = AppIcons.Chat, onClick = onSimilar)
            FlatButton(if (b.wished) "Remove from wishlist" else "Remove from library", icon = AppIcons.Trash) { confirm = true }
        }
    }
    if (confirm) {
        AlertDialog(
            { confirm = false }, containerColor = Yaru.Background,
            title = { Text("Remove this book?") },
            text = { Text("“${b.title}” will be removed from your ${if (b.wished) "wishlist" else "library"}.") },
            confirmButton = { TextButton({ confirm = false; onDelete() }) { Text("Remove", color = Yaru.AccentText) } },
            dismissButton = { TextButton({ confirm = false }) { Text("Cancel", color = Yaru.Text) } },
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) = Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
    Text(label, color = Yaru.TextSecondary, fontSize = 13.sp)
    Text(value, color = Yaru.Text, fontSize = 16.sp)
}

@Composable
fun EditScreen(heading: String, start: Book, onClose: () -> Unit, onSave: (Book) -> Unit) {
    var title by rememberSaveable { mutableStateOf(start.title) }
    var author by rememberSaveable { mutableStateOf(start.author) }
    var publisher by rememberSaveable { mutableStateOf(start.publisher) }
    var year by rememberSaveable { mutableStateOf(start.year) }
    var dewey by rememberSaveable { mutableStateOf(start.dewey) }
    val code = dewey.trim().replace(',', '.')
    val badDewey = code.isNotEmpty() && !Dewey.isValid(code)
    Column(Modifier.fillMaxSize()) {
        HeaderBar(heading, start = { IconAction(AppIcons.Back, "Back", onClose) })
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp), Arrangement.spacedBy(10.dp)) {
            Field(title, "Title") { title = it }
            Field(author, "Author") { author = it }
            Field(publisher, "Publisher") { publisher = it }
            Field(year, "Year", number = true) { year = it }
            Field(dewey, "Dewey number", number = true, error = if (badDewey) "Three digits, then a point: 853.914" else null) { dewey = it }
            Note("Leave the Dewey number empty to have it looked up in the catalogue.")
            PrimaryButton("Save", enabled = title.isNotBlank() && !badDewey) {
                val t = title.trim()
                val a = author.trim()
                val changed = t != start.title || a != start.author
                onSave(
                    start.renamed(t, a).copy(
                        publisher = publisher.trim(), year = year.trim(), dewey = code,
                        deweyLabel = if (code == start.dewey) start.deweyLabel else "",
                        pending = start.pending || changed || code.isEmpty(),
                    ),
                )
            }
        }
    }
}

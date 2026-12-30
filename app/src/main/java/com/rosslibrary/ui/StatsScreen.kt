package com.rosslibrary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rosslibrary.catalog.Dewey
import com.rosslibrary.data.Book
import com.rosslibrary.data.Stats
import java.time.LocalDate
import java.util.Locale

@Composable
fun StatsScreen(books: List<Book>, onClose: () -> Unit) {
    val s = remember(books) { Stats.of(books, LocalDate.now().year) }
    Column(Modifier.fillMaxSize()) {
        HeaderBar("Statistics", start = { IconAction(AppIcons.Back, "Back", onClose) })
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(14.dp), Arrangement.spacedBy(14.dp)) {
            val tiles = listOfNotNull(s.total to "Books", s.read to "Read", s.toRead to "To read", if (s.reference > 0) s.reference to "Reference" else null)
            // Quattro riquadri in fila stanno solo con i caratteri di misura normale.
            for (row in tiles.chunked(if (tiles.size > 3 && LocalDensity.current.fontScale > 1.05f) 2 else 4)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for ((n, label) in row) Tile("$n", label, Modifier.weight(1f)) }
            }
            Panel("Finished each year") {
                if (s.years.isEmpty()) Note("Nothing to show yet. Mark a book as read and set when you finished it.")
                val most = s.years.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
                for ((year, n) in s.years.reversed()) {
                    Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                        Text("$year", Modifier.width(42.dp), color = Yaru.TextSecondary, fontSize = 14.sp)
                        Bar(n.toFloat() / most, Modifier.weight(1f), track = false)
                        Text("$n", Modifier.width(32.dp), color = Yaru.Text, fontSize = 14.sp, textAlign = TextAlign.End)
                    }
                }
                if (s.undated > 0) Note(if (s.undated == 1) "1 read book has no date: open it to add one." else "${s.undated} read books have no date: open them to add one.")
            }
            if (s.shelves.isNotEmpty()) Panel("How much of each shelf you have read") {
                for (shelf in s.shelves) {
                    Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(5.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(nameOf(shelf), Modifier.weight(1f), color = Yaru.Text, fontSize = 15.sp)
                            Text("${shelf.read} of ${shelf.total}", color = Yaru.TextSecondary, fontSize = 14.sp)
                        }
                        Bar(shelf.read.toFloat() / shelf.total, Modifier.fillMaxWidth(), track = true)
                    }
                }
                s.favourite?.let { Note("You read most from ${nameOf(it)}.") }
                s.neglected?.let { Note("${nameOf(it)} is waiting for you: ${it.total - it.read} books to read.") }
            }
            if (s.authors.isNotEmpty() || s.average != null) Panel("Authors and ratings") {
                for ((author, n) in s.authors) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(author, Modifier.weight(1f), color = Yaru.Text, fontSize = 15.sp)
                    Text("$n books", color = Yaru.TextSecondary, fontSize = 14.sp)
                }
                s.average?.let { Note("Your average rating is ${String.format(Locale.ENGLISH, "%.1f", it)} out of 5.") }
            }
        }
    }
}

private fun nameOf(s: Stats.Shelf) = s.number?.let { "${it}00 · ${Dewey.classes[it]}" } ?: "Not classified"

@Composable
private fun Tile(value: String, label: String, modifier: Modifier) = ListCard(modifier) {
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 26.sp)
        Text(label, color = Yaru.TextSecondary, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
private fun Panel(title: String, content: @Composable () -> Unit) = ListCard {
    Column(Modifier.padding(14.dp), Arrangement.spacedBy(12.dp)) {
        Text(title, Modifier.semantics { heading() }, color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        content()
    }
}

/** Barra sottile; il numero è sempre scritto accanto. Con [track] si vede anche il totale. */
@Composable
private fun Bar(part: Float, modifier: Modifier, track: Boolean) {
    val shape = RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)
    Box(modifier.height(10.dp).then(if (track) Modifier.clip(shape).background(Yaru.Border) else Modifier)) {
        if (part > 0) Box(Modifier.fillMaxWidth(part.coerceIn(0.02f, 1f)).fillMaxHeight().clip(shape).background(Yaru.Accent))
    }
}

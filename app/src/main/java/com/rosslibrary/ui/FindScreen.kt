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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosslibrary.data.Book
import com.rosslibrary.find.Finder
import com.rosslibrary.find.Format

@Composable
fun FindScreen(model: AppViewModel, books: List<Book>, wishes: List<Book>, onOpen: (String) -> Unit) {
    val s by model.find.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        HeaderBar("Find")
        LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(14.dp)) {
            item {
                Field(s.title, "Title", search = true) { model.find(it, if (it.isEmpty()) "" else s.author) }
                Field(s.author, "Author (optional)", Modifier.padding(top = 8.dp)) { model.find(s.title, it) }
                Segments(listOf("Ebook", "Audiobook"), s.format.ordinal, Modifier.padding(top = 12.dp)) { model.find(s.title, s.author, Format.entries[it]) }
            }
            if (s.title.isBlank()) {
                if (books.isEmpty() && wishes.isEmpty()) item { Note("Type a title to see where to get it as an ebook or audiobook.", Modifier.padding(top = 18.dp)) }
                for ((heading, list) in listOf("From your wishlist" to wishes, "From your library" to books)) if (list.isNotEmpty()) item {
                    Heading(heading)
                    ListCard {
                        list.sortedBy { it.title }.forEachIndexed { i, b ->
                            if (i > 0) RowDivider()
                            TwoLines(b.title, b.author, Modifier.fillMaxWidth().clickable { model.find(b.title.substringBefore(": "), b.author) }.padding(horizontal = 14.dp, vertical = 12.dp))
                        }
                    }
                }
                return@LazyColumn
            }
            item {
                Heading("Found")
                if (s.loading) Box(Modifier.fillMaxWidth().padding(20.dp), Alignment.Center) { CircularProgressIndicator(color = Yaru.Accent) }
                for (source in s.sources) {
                    val offers = source.offers
                    when {
                        offers == null -> Note("${source.name} did not answer.", Modifier.padding(vertical = 6.dp))
                        offers.isEmpty() -> Note("Not on ${source.name}.", Modifier.padding(vertical = 6.dp))
                        else -> ListCard(Modifier.padding(bottom = 12.dp)) {
                            offers.forEachIndexed { i, o ->
                                if (i > 0) RowDivider()
                                LinkRow(o.title, joinDetails(source.name, o.detail), o.price, o.price == "Free") { onOpen(o.url) }
                            }
                        }
                    }
                }
            }
            item {
                Heading("Search on other sites")
                ListCard {
                    Finder.places("${s.title} ${s.author}".trim(), s.format).forEachIndexed { i, p ->
                        if (i > 0) RowDivider()
                        LinkRow(p.name, p.detail, p.kind, p.kind == "Free") { onOpen(p.url) }
                    }
                }
                Note("These open the site’s own search: the book may not be there.", Modifier.padding(top = 10.dp))
            }
        }
    }
}

@Composable
private fun Heading(text: String) =
    Text(text, Modifier.padding(start = 4.dp, top = 22.dp, bottom = 8.dp).semantics { heading() }, color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)

@Composable
private fun LinkRow(title: String, detail: String, tag: String, accent: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        TwoLines(title, detail, Modifier.weight(1f))
        Tag(tag, accent)
    }
}

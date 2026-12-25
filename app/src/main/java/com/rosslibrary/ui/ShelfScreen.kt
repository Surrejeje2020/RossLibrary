package com.rosslibrary.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosslibrary.catalog.Dewey
import com.rosslibrary.catalog.Shelves
import com.rosslibrary.catalog.Suggestion
import com.rosslibrary.data.Book

private const val PER_GROUP = 5

/** Proposte per un libro senza classificazione: si tocca quella che sembra giusta. */
@Composable
fun ShelfScreen(
    model: AppViewModel, book: Book, subject: String,
    onSubject: (String) -> Unit, onRetry: () -> Unit, onPick: (Dewey) -> Unit, onClose: () -> Unit,
) {
    val state by model.shelf.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableIntStateOf(-1) }
    // Lo stesso codice compare una volta sola, nel gruppo più vicino al libro.
    val same = state.sameBook.orEmpty().take(PER_GROUP)
    val author = state.sameAuthor.orEmpty().without(same).take(PER_GROUP)
    val similar = state.similar.orEmpty().without(same + author).take(if (subject.isBlank()) PER_GROUP else 2 * PER_GROUP)

    Column(Modifier.fillMaxSize().imePadding()) {
        HeaderBar("Find a shelf", start = { IconAction(AppIcons.Back, "Back", onClose) })
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(14.dp)) {
            item {
                TwoLines(book.title, book.author, Modifier.padding(horizontal = 4.dp))
                Field(subject, "Or search a subject", Modifier.padding(top = 10.dp), search = true, onChange = onSubject)
            }
            group("This book in other libraries", same, onPick) { "“${it.example.title}”" }
            group("Other books by the author", author, onPick) { example(it, withAuthor = false) }
            group(if (subject.isBlank()) "Books with a similar title" else "Books about “${subject.trim()}”", similar, onPick) { example(it, withAuthor = true) }
            item {
                when {
                    state.loading -> Row(Modifier.padding(horizontal = 4.dp, vertical = 18.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), Yaru.Accent, strokeWidth = 2.dp)
                        Text("Looking in the catalogue…", color = Yaru.Text, fontSize = 15.sp)
                    }
                    state.failed -> Column(Modifier.padding(top = 18.dp), Arrangement.spacedBy(10.dp)) {
                        Note("The catalogue did not answer to every search. Check your connection, or choose from the list below.")
                        FlatButton("Try again", onClick = onRetry)
                    }
                    same.isEmpty() && author.isEmpty() && similar.isEmpty() ->
                        Note("No suggestions. Search a subject above, or choose from the list below.", Modifier.padding(top = 18.dp))
                }
            }
            item { Heading("All shelves") }
            item {
                ListCard {
                    Dewey.classes.forEachIndexed { i, name ->
                        if (i > 0) RowDivider()
                        Text(
                            "${i}00 · $name", Modifier.fillMaxWidth().clickable(onClickLabel = if (open == i) "Close" else "Open") { open = if (open == i) -1 else i }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            color = if (open == i) Yaru.AccentText else Yaru.Text, fontWeight = FontWeight.Medium, fontSize = 16.sp,
                        )
                        if (open == i) {
                            Shelves.of(i).forEach { d ->
                                RowDivider()
                                Text(
                                    "${d.code} · ${d.label}", Modifier.fillMaxWidth().clickable { onPick(d) }.padding(start = 32.dp, end = 14.dp, top = 13.dp, bottom = 13.dp),
                                    color = Yaru.Text, fontSize = 15.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun List<Suggestion>.without(shown: List<Suggestion>) = filter { s -> shown.none { it.dewey.code == s.dewey.code } }

private fun example(s: Suggestion, withAuthor: Boolean): String {
    val by = if (withAuthor && s.example.author.isNotEmpty()) ", ${s.example.author}" else ""
    val more = if (s.books > 1) " and ${s.books - 1} more" else ""
    return "“${s.example.title}”$by$more"
}

private fun LazyListScope.group(title: String, list: List<Suggestion>, onPick: (Dewey) -> Unit, reason: (Suggestion) -> String) {
    if (list.isEmpty()) return
    item { Heading(title) }
    item {
        ListCard {
            list.forEachIndexed { i, s ->
                if (i > 0) RowDivider()
                TwoLines(joinDetails(s.dewey.code, s.dewey.label), reason(s), Modifier.fillMaxWidth().clickable { onPick(s.dewey) }.padding(horizontal = 14.dp, vertical = 12.dp))
            }
        }
    }
}

@Composable
private fun Heading(text: String) = Text(
    text, Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
    color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp,
)

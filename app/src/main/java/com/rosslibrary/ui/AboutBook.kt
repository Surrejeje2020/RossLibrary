package com.rosslibrary.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosslibrary.catalog.Tags
import com.rosslibrary.data.Book
import com.rosslibrary.ui.AppViewModel.AboutSearch

/** Quarta di copertina e parole chiave, nella pagina del libro. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutBook(model: AppViewModel, book: Book, onEdit: () -> Unit, onTag: (String) -> Unit) {
    val search by model.about.collectAsStateWithLifecycle()
    LaunchedEffect(book.id) { model.findAbout(book) }
    val loading = search == AboutSearch.LOADING
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (loading) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), Yaru.Accent, strokeWidth = 2.dp)
                Text("Looking for the back cover…", color = Yaru.Text, fontSize = 15.sp)
            }
        }
        val tags = book.tagList()
        if (tags.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { t ->
                    Box(Modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClickLabel = "Show books with this keyword") { onTag(t) }, Alignment.Center) { Tag("#$t", accent = true) }
                }
            }
        }
        if (book.blurb.isNotEmpty()) {
            ListCard {
                SelectionContainer { Text(book.blurb, Modifier.padding(14.dp), color = Yaru.Text, fontSize = 16.sp, lineHeight = 24.sp) }
            }
            if (book.blurbSource.isNotEmpty()) Note("From ${book.blurbSource}. It may be the text of another edition.")
        } else if (!loading) {
            Note(
                if (search == AboutSearch.FAILED) "Apple Books did not answer. The app tries again by itself the next time it opens."
                else "No back cover found for this book. You can write it, or paste it from a website.",
            )
        }
        FlatButton(if (book.blurb.isEmpty() && tags.isEmpty()) "Write it yourself" else "Edit text and keywords", icon = AppIcons.Edit, onClick = onEdit)
        if (!loading) FlatButton("Search again", icon = AppIcons.Search) { model.findAbout(book, again = true) }
    }
}

@Composable
fun AboutEditScreen(book: Book, onClose: () -> Unit, onSave: (String, List<String>) -> Unit) {
    var blurb by rememberSaveable { mutableStateOf(book.blurb) }
    var tags by rememberSaveable { mutableStateOf(book.tagList().joinToString(", ")) }
    Column(Modifier.fillMaxSize()) {
        HeaderBar("Back cover", start = { IconAction(AppIcons.Back, "Back", onClose) })
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp), Arrangement.spacedBy(10.dp)) {
            Text(book.title, Modifier.fillMaxWidth(), color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Field(tags, "Keywords", lines = 6) { tags = it }
            Note("Separate keywords with commas.")
            Field(blurb, "Back cover text", lines = 14) { blurb = it }
            PrimaryButton("Save") { onSave(blurb.trim(), Tags.parse(tags)) }
        }
    }
}

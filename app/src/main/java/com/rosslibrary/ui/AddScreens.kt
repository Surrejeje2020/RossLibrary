package com.rosslibrary.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosslibrary.catalog.CatalogRecord

@Composable
fun PhotoScreen(
    state: PhotoState, checking: Boolean, answers: @Composable ColumnScope.(List<Answer>) -> Unit, onClose: () -> Unit, onRetry: () -> Unit, onNewPhoto: () -> Unit,
    onToggle: (Int) -> Unit, onChange: (ReviewItem) -> Unit, onAdd: (wished: Boolean) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        HeaderBar(if (checking) "Do I have it?" else if (state.fromText) "Suggested books" else "Books in the photo", start = { IconAction(AppIcons.Close, "Close", onClose) })
        when (state) {
            PhotoState.None -> Unit
            is PhotoState.Checked -> answers(state.answers)
            is PhotoState.Working -> Centered {
                CircularProgressIndicator(color = Yaru.Accent)
                Text(state.step, color = Yaru.Text, fontSize = 16.sp)
            }
            is PhotoState.Failed -> Centered {
                Text(state.message, color = Yaru.Text, fontSize = 16.sp, textAlign = TextAlign.Center)
                if (state.fromText) {
                    PrimaryButton("OK", onClick = onClose)
                } else {
                    PrimaryButton("Take another photo", icon = AppIcons.Camera, onClick = onNewPhoto)
                    FlatButton("Try this photo again", onClick = onRetry)
                }
            }
            is PhotoState.Review -> {
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                    item {
                        Note(if (state.fromText) "Books found in the Italian catalogue are ticked. One that is not found may not exist, or not in Italian: check it before looking for it." else if (state.items.any { it.found.record != null }) "Check the titles, then add them. Tap “Change” to choose another book or the exact edition." else "The title was not recognised. Tap “Search” to look for it yourself.")
                        ListCard(Modifier.padding(top = 12.dp)) {
                            state.items.forEachIndexed { i, item ->
                                if (i > 0) RowDivider()
                                ReviewRow(item, state.fromText, { onToggle(item.id) }) { onChange(item) }
                            }
                        }
                    }
                }
                val n = state.items.count { it.selected }
                Column(Modifier.navigationBarsPadding().padding(14.dp), Arrangement.spacedBy(10.dp)) {
                    if (state.fromText) {
                        PrimaryButton("Add to wishlist", enabled = n > 0) { onAdd(true) }
                    } else {
                        PrimaryButton(if (n == 0) "Add to library" else if (n == 1) "Add 1 book" else "Add $n books", enabled = n > 0) { onAdd(false) }
                        if (n > 0) FlatButton("Add to wishlist instead") { onAdd(true) }
                        FlatButton("Take another photo", icon = AppIcons.Camera, onClick = onNewPhoto)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewRow(item: ReviewItem, fromText: Boolean, onToggle: () -> Unit, onChange: () -> Unit) {
    val r = item.found.record
    Row(
        Modifier.fillMaxWidth().then(if (r != null) Modifier.toggleable(item.selected, role = Role.Checkbox) { onToggle() } else Modifier)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        if (r != null) Checkbox(item.selected, null, colors = CheckboxDefaults.colors(checkedColor = Yaru.AccentButton))
        Column(Modifier.weight(1f)) {
            if (r != null) TwoLines(r.title, recordDetails(r)) else TwoLines(item.found.seenText, if (fromText) "Not in the Italian catalogue" else "Not recognised")
            when {
                item.owned -> Text("Already in your library", color = Yaru.AccentText, fontSize = 13.sp)
                item.wished -> Text("On your wishlist", color = Yaru.AccentText, fontSize = 13.sp)
                r != null && !item.found.sure -> Text("Not sure: read “${item.found.seenText}”", color = Yaru.AccentText, fontSize = 13.sp, maxLines = 2)
            }
        }
        TextButton(onChange) { Text(if (r != null) "Change" else "Search", color = Yaru.AccentText) }
    }
}

private fun recordDetails(r: CatalogRecord) = joinDetails(r.author, r.publisher, r.year)

@Composable
private fun Centered(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize().padding(28.dp), Alignment.Center) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), horizontalAlignment = Alignment.CenterHorizontally) { content() }
}

@Composable
fun SearchScreen(
    model: AppViewModel, query: String, choosing: Boolean, wishing: Boolean, onWishing: (Boolean) -> Unit,
    onQuery: (String) -> Unit, onPick: (CatalogRecord) -> Unit, onManual: () -> Unit, onClose: () -> Unit,
) {
    val state by model.search.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().imePadding()) {
        HeaderBar(if (choosing) "Choose the book" else "Search the catalogue", start = { IconAction(AppIcons.Back, "Back", onClose) })
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(14.dp)) {
            item {
                if (!choosing) Segments(listOf("I have it", "Wishlist"), if (wishing) 1 else 0, Modifier.padding(bottom = 10.dp)) { onWishing(it == 1) }
                Field(query, "Title, author or ISBN", search = true, onChange = onQuery)
            }
            when (val s = state) {
                SearchState.Idle -> item { Note("Italian libraries’ catalogue (OPAC SBN). Tap a book to ${if (choosing) "use it" else if (wishing) "put it on your wishlist" else "add it"}.", Modifier.padding(vertical = 14.dp)) }
                SearchState.Loading -> item { Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { CircularProgressIndicator(color = Yaru.Accent) } }
                SearchState.Failed -> item { Note("The catalogue did not answer. Check your connection and change the search to try again.", Modifier.padding(vertical = 14.dp)) }
                is SearchState.Done -> item {
                    if (s.records.isEmpty()) {
                        Note("Nothing found. The catalogue wants every word to match: try fewer words.", Modifier.padding(vertical = 14.dp))
                    } else {
                        ListCard(Modifier.padding(vertical = 14.dp)) {
                            s.records.forEachIndexed { i, r ->
                                if (i > 0) RowDivider()
                                TwoLines(r.title, recordDetails(r), Modifier.fillMaxWidth().clickable { onPick(r) }.padding(horizontal = 14.dp, vertical = 12.dp))
                            }
                        }
                    }
                }
            }
            if (!choosing) item { FlatButton("Enter it by hand", icon = AppIcons.Edit, onClick = onManual) }
        }
    }
}

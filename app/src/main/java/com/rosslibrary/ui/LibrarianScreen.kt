package com.rosslibrary.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rosslibrary.data.Book
import com.rosslibrary.find.Librarian
import java.io.File

private const val CLAUDE = "com.anthropic.claude"

/** Il libraio: prima i propri libri non letti, poi la domanda all'app Claude. */
@Composable
fun LibrarianScreen(
    books: List<Book>, wishes: List<Book>, request: String, onRequest: (String) -> Unit, chosen: List<Book>, onChoose: () -> Unit, onDrop: (Book) -> Unit,
    onPaste: (String) -> Unit, coverOf: (Book) -> File?, onOpen: (Book) -> Unit,
) {
    val context = LocalContext.current
    val own = remember(books, request, chosen) { Librarian.own(books, request, chosen) }
    fun question() = Librarian.question(books + wishes, request, chosen)
    Column(Modifier.fillMaxSize()) {
        HeaderBar("Librarian")
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(14.dp), Arrangement.spacedBy(12.dp)) {
            Text("What would you like to read next?", Modifier.semantics { heading() }, color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Field(request, "A topic, a mood, a book you loved…", lines = 5, onChange = onRequest)
            FlatButton(if (chosen.isEmpty()) "Start from books you own" else "Change the starting books", icon = AppIcons.Library, onClick = onChoose)
            if (chosen.isNotEmpty()) {
                ListCard {
                    chosen.forEachIndexed { i, b ->
                        if (i > 0) RowDivider()
                        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TwoLines(b.title, b.author, Modifier.weight(1f).padding(vertical = 10.dp))
                            IconAction(AppIcons.Close, "Remove ${b.title}") { onDrop(b) }
                        }
                    }
                }
            }
            PrimaryButton("Ask Claude", icon = AppIcons.Chat, enabled = books.isNotEmpty()) { ask(context, question()) }
            FlatButton("Copy the question") { copy(context, question()) }
            Note(
                if (books.isEmpty()) "Add some books first: the librarian starts from your library."
                else "Opens the Claude app with your request and your list of books: titles, authors, keywords, ratings, notes, what you have read and your wishlist. Nothing is sent until you press send there.",
            )
            if (books.isNotEmpty()) {
                FlatButton("Paste Claude’s answer", icon = AppIcons.Plus) { paste(context)?.let(onPaste) }
                Note("Copy the answer in Claude, then tap here: the new books are looked up in the catalogue and you choose which go on your wishlist.")
            }
            if (own.isNotEmpty()) {
                Text("On your shelves, still to read", Modifier.padding(top = 10.dp).semantics { heading() }, color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                ListCard {
                    own.forEachIndexed { i, b ->
                        if (i > 0) RowDivider()
                        Row(Modifier.fillMaxWidth().clickable { onOpen(b) }.padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                            Cover(b.title, b.author, coverOf(b))
                            TwoLines(b.title, joinDetails(b.author, b.tagList().take(3).joinToString(" ") { "#$it" }), Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** Direttamente all'app Claude; se manca o non accetta testo, la scelta passa al menu Condividi. */
private fun ask(context: Context, question: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, question)
    try {
        context.startActivity(Intent(send).setPackage(CLAUDE))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Claude app not found: choose another app", Toast.LENGTH_LONG).show()
        context.startActivity(Intent.createChooser(send, "Ask with"))
    }
}

/** Null, con un avviso, se negli appunti non c'è testo. */
private fun paste(context: Context): String? {
    val text = context.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
    if (text.isNullOrBlank()) Toast.makeText(context, "Nothing to paste: copy Claude’s answer first", Toast.LENGTH_LONG).show()
    return text?.takeIf { it.isNotBlank() }
}

private fun copy(context: Context, question: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("RossLibrary", question))
    Toast.makeText(context, "Copied. Paste it in any assistant", Toast.LENGTH_SHORT).show()
}

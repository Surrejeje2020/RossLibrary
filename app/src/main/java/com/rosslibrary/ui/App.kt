package com.rosslibrary.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosslibrary.data.Book
import com.rosslibrary.data.CoverSearch
import com.rosslibrary.data.Library
import com.rosslibrary.find.Wishes
import com.rosslibrary.photo.Crop
import java.io.File

/** Schermate sopra le due pagine principali. Il numero è l'id del libro o della riga della foto. */
private const val NONE = 0
private const val SEARCH = 1
private const val MANUAL = 2
private const val DETAIL = 3
private const val EDIT = 4
private const val ABOUT = 5
private const val SHELF = 6
private const val BACK_COVER = 7
private const val NOTES = 8
private const val PICK = 9
private const val LOAN = 10
private const val STATS = 11
private const val CROP = 12
private const val REFERENCES = 13

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun App(model: AppViewModel) {
    val context = LocalContext.current
    val everything by model.everything.collectAsStateWithLifecycle()
    val books = remember(everything) { everything?.filter { !it.wished } }
    val wishes = remember(everything) { everything.orEmpty().filter { it.wished } }
    val suggested = remember(books) { Library.suggestedReference(books.orEmpty()) }
    val message by model.message.collectAsStateWithLifecycle()
    val shared by model.sharedText.collectAsStateWithLifecycle()
    val update by model.updates.available.collectAsStateWithLifecycle(null)
    val photo by model.photo.collectAsStateWithLifecycle()

    var page by rememberSaveable { mutableIntStateOf(0) }
    var screen by rememberSaveable { mutableIntStateOf(NONE) }
    var bookId by rememberSaveable { mutableStateOf<Long?>(null) }
    var replacing by rememberSaveable { mutableStateOf<Int?>(null) }
    var detailTab by rememberSaveable { mutableStateOf(0) }
    var request by rememberSaveable { mutableStateOf("") }
    // Libri da cui parte il libraio.
    var chosen by rememberSaveable { mutableStateOf(listOf<Long>()) }
    // Il prossimo libro cercato o scritto a mano va nella lista dei desideri.
    var wishing by rememberSaveable { mutableStateOf(false) }
    var libraryFilter by rememberSaveable { mutableIntStateOf(0) }
    var libraryQuery by rememberSaveable { mutableStateOf("") }
    var choosingEdition by rememberSaveable { mutableStateOf(false) }
    var subject by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var sheet by rememberSaveable { mutableStateOf(false) }
    // Salvato: mentre la fotocamera è aperta Android può chiudere l'app.
    var checking by rememberSaveable { mutableStateOf(false) }
    val autoBackup by model.autoBackup.state.collectAsStateWithLifecycle()
    var shot by rememberSaveable { mutableStateOf<String?>(null) }
    val sharedImage by model.sharedImage.collectAsStateWithLifecycle()
    var coverSheet by rememberSaveable { mutableStateOf(false) }
    // Immagine da ritagliare per la copertina, e se arriva da un'altra app.
    var cropping by rememberSaveable { mutableStateOf("") }
    var cropShared by rememberSaveable { mutableStateOf(false) }
    var cropWhole by rememberSaveable { mutableStateOf(false) }
    // Tornando indietro ogni schermata riparte da dove era: elenchi compresi.
    val places = rememberSaveableStateHolder()

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val uri = shot
        if (taken && uri != null) model.readPhoto(Uri.parse(uri), checking)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { uri -> model.readPhoto(uri) } }
    fun crop(uri: String, whole: Boolean, fromOutside: Boolean = false) {
        cropping = uri
        cropWhole = whole
        cropShared = fromOutside
        screen = CROP
    }
    val coverCamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        shot?.let { if (taken) crop(it, whole = false) }
    }
    val coverGallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { uri -> crop(uri.toString(), whole = true) } }
    fun shoot(launch: (Uri) -> Unit) {
        val uri = newPhoto(context)
        shot = uri.toString()
        try {
            launch(uri)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No camera app found", Toast.LENGTH_LONG).show()
        }
    }
    fun openBook(b: Book, tab: Int) {
        bookId = b.id
        detailTab = tab
        places.removeState("detail")
        screen = DETAIL
    }
    /** La libreria con un altro elenco: si riparte dall'inizio. */
    fun showLibrary(text: String, filter: Int) {
        libraryQuery = text
        libraryFilter = filter
        places.removeState("page 0")
        page = 0
        screen = NONE
    }
    fun openCamera(check: Boolean) {
        checking = check
        shoot(camera::launch)
    }
    fun takePhoto() = openCamera(check = false)
    fun openSearch(text: String, item: Int? = null, edition: Boolean = false) {
        choosingEdition = edition
        query = text
        replacing = item
        model.searchCatalogue(text)
        places.removeState("search")
        screen = SEARCH
    }

    LaunchedEffect(message) {
        message?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
        model.message.value = null
    }
    // Un titolo condiviso si cerca nel catalogo; un testo lungo è una risposta di Claude.
    LaunchedEffect(shared) {
        val text = shared?.trim() ?: return@LaunchedEffect
        model.sharedText.value = null
        if (Regex("https?://\\S+").matches(text)) {
            Toast.makeText(context, "This is a link. To use a picture, hold your finger on it and share the image.", Toast.LENGTH_LONG).show()
            return@LaunchedEffect
        }
        screen = NONE
        if (text.length > 150 || Wishes.parse(text).isNotEmpty()) {
            model.readAnswer(text)
        } else {
            wishing = true
            openSearch(text)
        }
    }

    LaunchedEffect(sharedImage) {
        val uri = sharedImage ?: return@LaunchedEffect
        val target = model.coverTarget()
        if (target != null) {
            bookId = target
            detailTab = 0
            crop(uri.toString(), whole = true, fromOutside = true)
        } else {
            screen = NONE
            model.readPhoto(uri)
        }
        model.sharedImage.value = null
    }
    LaunchedEffect(photo == PhotoState.None) { if (photo == PhotoState.None) places.removeState("photo") }

    val book = everything?.firstOrNull { it.id == bookId }
    BackHandler(screen != NONE || photo != PhotoState.None || page != 0) {
        when {
            screen == EDIT || screen == SHELF || screen == BACK_COVER || screen == NOTES || screen == LOAN || screen == CROP || (screen == SEARCH && choosingEdition) -> screen = DETAIL
            screen == MANUAL -> screen = SEARCH
            screen != NONE -> screen = NONE
            photo != PhotoState.None -> model.closePhoto()
            else -> page = 0
        }
    }

    Box(Modifier.fillMaxSize().background(Yaru.Background)) {
        when {
            screen == CROP && book != null -> CropScreen(
                book, cropping, if (cropWhole) Crop() else Crop(0.1f, 0.1f, 0.9f, 0.9f),
                onOther = if (!cropShared) null else ({
                    model.endCoverSearch()
                    screen = NONE
                    model.readPhoto(Uri.parse(cropping))
                }),
                onUse = { image, part -> model.setCover(book, image, part); screen = DETAIL },
                onClose = { screen = DETAIL },
            )
            screen == SEARCH -> places.SaveableStateProvider("search") { SearchScreen(
                model, query, choosing = replacing != null || choosingEdition, wishing, { wishing = it },
                onQuery = { query = it; model.searchCatalogue(it) },
                onPick = { r ->
                    val item = replacing
                    when {
                        choosingEdition -> book?.let { model.setEdition(it, r) }
                        item != null -> model.replace(item, r)
                        else -> model.add(r, wishing)
                    }
                    screen = if (choosingEdition) DETAIL else NONE
                },
                onManual = { screen = MANUAL },
                onClose = { screen = if (choosingEdition) DETAIL else NONE },
            ) }
            screen == SHELF && book != null -> ShelfScreen(
                model, book, subject,
                onSubject = { subject = it; model.suggestShelves(book, it) },
                onRetry = { model.suggestShelves(book, subject) },
                onPick = { model.setShelf(book, it); screen = DETAIL },
                onClose = { screen = DETAIL },
            )
            screen == MANUAL -> EditScreen("Add by hand", Book(title = if (replacing == null) query else "", author = ""), onClose = { screen = SEARCH }) {
                model.add(it.copy(wished = wishing))
                screen = NONE
            }
            screen == EDIT && book != null -> EditScreen("Edit book", book, onClose = { screen = DETAIL }) {
                model.edit(it)
                screen = DETAIL
            }
            screen == BACK_COVER && book != null -> AboutEditScreen(book, onClose = { screen = DETAIL }) { blurb, tags ->
                model.setAbout(book, blurb, tags)
                screen = DETAIL
            }
            screen == NOTES && book != null -> NotesScreen(book, onClose = { screen = DETAIL }) {
                model.setNotes(book, it)
                screen = DETAIL
            }
            screen == LOAN && book != null -> LoanScreen(book, onClose = { screen = DETAIL }) { to, since ->
                model.setLoan(book, to, since)
                screen = DETAIL
            }
            screen == REFERENCES -> ReferenceScreen(suggested, model.library::coverOf, { screen = NONE }) { yes, no ->
                model.answerReference(yes, no)
                screen = NONE
            }
            screen == STATS -> StatsScreen(books.orEmpty()) { screen = NONE }
            screen == PICK -> PickScreen(books.orEmpty(), chosen, model.library::coverOf, { chosen = it }) { screen = NONE }
            screen == DETAIL && book != null -> places.SaveableStateProvider("detail") { DetailScreen(
                book, model.library.coverOf(book), { coverSheet = true }, detailTab, { detailTab = it },
                about = {
                    AboutBook(model, book, onEdit = { screen = BACK_COVER }) {
                        showLibrary(it, if (book.wished) WISHLIST else 0)
                    }
                },
                onClose = { screen = NONE },
                onRead = { model.setRead(book, it) },
                onReference = { model.setReference(book) },
                onBought = { model.bought(book) },
                onRating = { model.setRating(book, it) },
                onNotes = { screen = NOTES },
                onReadAt = { model.setReadAt(book, it) },
                onLend = { screen = LOAN },
                onReturned = { model.setLoan(book, "", 0) },
                onSimilar = {
                    chosen = listOf(book.id)
                    page = 2
                    screen = NONE
                },
                onEdit = { screen = EDIT },
                onShelf = {
                    subject = ""
                    model.suggestShelves(book)
                    screen = SHELF
                },
                onEdition = { openSearch("${book.title.substringBefore(": ")} ${book.author}".trim(), edition = true) },
                onFind = {
                    model.find(book.title.substringBefore(": "), book.author)
                    page = 1
                    screen = NONE
                },
                onDelete = {
                    screen = NONE
                    model.delete(book)
                },
            ) }
            screen == ABOUT -> AboutScreen(model, hasBooks = !everything.isNullOrEmpty()) { screen = NONE }
            photo != PhotoState.None -> places.SaveableStateProvider("photo") { PhotoScreen(
                photo, model.checking,
                answers = { list ->
                    CheckAnswers(
                        list,
                        onAdd = { r, wished -> model.add(r, wished); model.closePhoto() },
                        onBought = { model.bought(it); model.closePhoto() },
                        onSearch = {
                            wishing = true
                            model.closePhoto()
                            openSearch(it.found.isbn ?: it.found.seenText)
                        },
                        onAnother = { openCamera(check = true) },
                    )
                },
                onClose = model::closePhoto, onRetry = model::retryPhoto, onNewPhoto = { openCamera(model.checking) },
                onToggle = model::toggle, onChange = { openSearch(it.found.isbn ?: it.found.record?.let { r -> "${r.title.substringBefore(": ")} ${r.author}" } ?: it.found.seenText, it.id) },
                onAdd = { wished ->
                    model.addSelected(wished)
                    showLibrary("", if (wished) WISHLIST else 0)
                },
            ) }
            else -> Column {
                Box(Modifier.weight(1f)) { places.SaveableStateProvider("page $page") {
                    if (page == 0) {
                        LibraryScreen(books, wishes, libraryFilter, { libraryFilter = it }, libraryQuery, { libraryQuery = it }, model.library::coverOf, onAdd = { sheet = true }, onPhoto = ::takePhoto, onRead = model::setRead, onBought = model::bought, suggested = suggested.size, onSuggested = { screen = REFERENCES }, update = update?.versionName.takeIf { model.updates.enabled }, backupProblem = autoBackup?.problem != null, onStats = { screen = STATS }, onAbout = { model.backupMessage.value = null; screen = ABOUT }) {
                            openBook(it, 0)
                        }
                    } else if (page == 1) {
                        FindScreen(model, books.orEmpty(), wishes) { open(context, it) }
                    } else {
                        LibrarianScreen(
                            books.orEmpty(), wishes, request, { request = it }, books.orEmpty().filter { it.id in chosen },
                            onChoose = { screen = PICK }, onDrop = { chosen = chosen - it.id }, onPaste = model::readAnswer, model.library::coverOf,
                        ) {
                            openBook(it, 1)
                        }
                    }
                } }
                // Con la tastiera aperta la barra lascia il posto al contenuto.
                if (!WindowInsets.isImeVisible) NavBar(page) { page = it }
            }
        }
    }

    if (coverSheet && book != null) {
        CoverSheet(
            book,
            onCamera = { coverSheet = false; shoot(coverCamera::launch) },
            onGallery = { coverSheet = false; coverGallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onOnline = {
                coverSheet = false
                model.startCoverSearch(book)
                open(context, "https://www.google.com/search?tbm=isch&q=${Uri.encode(CoverSearch.query(book))}")
            },
            onAutomatic = { coverSheet = false; model.automaticCover(book) },
            onRemove = { coverSheet = false; model.removeCover(book) },
            onClose = { coverSheet = false },
        )
    }
    if (sheet) {
        ModalBottomSheet({ sheet = false }, containerColor = Yaru.Background) {
            Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 24.dp), Arrangement.spacedBy(12.dp)) {
                Text("Add books", color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Note("Photograph a cover, several spines on a shelf, or the barcode on the back.")
                PrimaryButton("Take a photo", icon = AppIcons.Camera) { sheet = false; takePhoto() }
                FlatButton("Choose a photo", icon = AppIcons.Image) {
                    sheet = false
                    gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                FlatButton("Do I have it? Check a book", icon = AppIcons.Barcode) { sheet = false; openCamera(check = true) }
                FlatButton("Search the catalogue", icon = AppIcons.Search) { sheet = false; wishing = page == 0 && libraryFilter == WISHLIST; openSearch("") }
            }
        }
    }
}

@Composable
private fun NavBar(page: Int, onPage: (Int) -> Unit) {
    Column(Modifier.background(Yaru.Surface)) {
        HorizontalDivider(color = Yaru.Border)
        Row(Modifier.navigationBarsPadding().fillMaxWidth().padding(6.dp), Arrangement.spacedBy(8.dp)) {
            NavItem("Library", AppIcons.Library, page == 0, Modifier.weight(1f)) { onPage(0) }
            NavItem("Find", AppIcons.Search, page == 1, Modifier.weight(1f)) { onPage(1) }
            NavItem("Librarian", AppIcons.Chat, page == 2, Modifier.weight(1f)) { onPage(2) }
        }
    }
}

@Composable
private fun NavItem(text: String, icon: ImageVector, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color = if (on) Yaru.AccentText else Yaru.TextSecondary
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).background(if (on) Yaru.Accent.copy(alpha = 0.15f) else Yaru.Surface)
            .selectable(on, role = Role.Tab, onClick = onClick).heightIn(min = 52.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = color)
        Text(text, color = color, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, fontSize = 15.sp)
    }
}

private fun newPhoto(context: Context): Uri {
    val dir = File(context.cacheDir, "photos").apply { mkdirs() }
    return FileProvider.getUriForFile(context, "${context.packageName}.files", File(dir, "${System.currentTimeMillis()}.jpg"))
}

private fun open(context: Context, url: String) = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
} catch (_: ActivityNotFoundException) {
    Toast.makeText(context, "No browser found", Toast.LENGTH_LONG).show()
}

package com.rosslibrary.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rosslibrary.RossLibraryApp
import com.rosslibrary.catalog.CatalogRecord
import com.rosslibrary.catalog.Dewey
import com.rosslibrary.catalog.Isbn
import com.rosslibrary.catalog.Suggestion
import com.rosslibrary.data.Book
import com.rosslibrary.find.Format
import com.rosslibrary.find.Offer
import com.rosslibrary.find.Wishes
import com.rosslibrary.photo.BookIdentifier.Companion.workKey
import com.rosslibrary.photo.Crop
import com.rosslibrary.photo.Found
import com.rosslibrary.photo.coverJpeg
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Una riga dell'elenco da confermare dopo una foto. */
data class ReviewItem(val id: Int, val found: Found, val selected: Boolean, val owned: Boolean, val wished: Boolean = false)

/** [fromText]: i libri vengono da un testo, per esempio la risposta di Claude, e vanno nella lista dei desideri. */
sealed interface PhotoState {
    val fromText: Boolean

    data object None : PhotoState { override val fromText = false }
    data class Working(val step: String, override val fromText: Boolean = false) : PhotoState
    data class Failed(val message: String, override val fromText: Boolean = false) : PhotoState
    data class Review(val items: List<ReviewItem>, override val fromText: Boolean = false) : PhotoState
    data class Checked(val answers: List<Answer>) : PhotoState { override val fromText = false }
}

/** Risposta a "ce l'ho già?". [own]: il libro in libreria o nei desideri. */
data class Answer(val found: Found, val own: Book?, val sameEdition: Boolean)

sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Done(val records: List<CatalogRecord>) : SearchState
    data object Failed : SearchState
}

/** Proposte di scaffale, dalla più vicina al libro alla più larga. Null: la ricerca non è ancora finita. */
data class ShelfState(
    val sameBook: List<Suggestion>? = null,
    val sameAuthor: List<Suggestion>? = null,
    val similar: List<Suggestion>? = null,
    val failed: Boolean = false,
) {
    val loading get() = sameBook == null || sameAuthor == null || similar == null
}

/** Esito di una fonte: null in [offers] vuol dire che non ha risposto. */
data class SourceResult(val name: String, val offers: List<Offer>?)

data class FindState(
    val title: String = "",
    val author: String = "",
    val format: Format = Format.EBOOK,
    val loading: Boolean = false,
    val sources: List<SourceResult> = emptyList(),
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val app = app as RossLibraryApp
    val library = this.app.library
    val updates = this.app.updates
    val autoBackup = this.app.autoBackup

    /** Null finché l'elenco non è stato letto. */
    val everything = library.books.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // --- Foto

    val photo = MutableStateFlow<PhotoState>(PhotoState.None)
    private var photoJob: Job? = null
    private var lastPhoto: Uri? = null

    /** Vero se la foto serve solo a sapere se il libro è già in casa. */
    var checking = false
        private set

    fun readPhoto(uri: Uri, check: Boolean = false) {
        lastPhoto = uri
        checking = check
        photoJob?.cancel()
        photoJob = viewModelScope.launch {
            photo.value = PhotoState.Working("Reading the photo…")
            photo.value = try {
                val seen = app.reader.read(uri)
                val isbns = seen.barcodes.mapNotNull(Isbn::normalize).toSet()
                if (check) {
                    // Stesso codice: la risposta è certa e non serve la rete.
                    val same = library.books.first().filter { it.isbn in isbns }.sortedBy { it.wished }.distinctBy { it.isbn }
                    if (same.isNotEmpty() && same.size == isbns.size) {
                        photo.value = PhotoState.Checked(same.map { Answer(Found(it.title, null, sure = true, isbn = it.isbn), it, sameEdition = true) })
                        return@launch
                    }
                }
                photo.value = PhotoState.Working("Looking up the catalogue…")
                val found = app.identifier.identify(seen)
                if (found.isEmpty()) {
                    PhotoState.Failed("No text found. Get closer, avoid glare, or photograph the barcode on the back.")
                } else if (check) {
                    val mine = library.books.first().sortedBy { it.wished }
                    PhotoState.Checked(found.map { f -> answer(f, mine) })
                } else {
                    val owned = known()
                    PhotoState.Review(found.mapIndexed { i, f -> item(i, f, owned) })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                PhotoState.Failed(
                    if (check) "This barcode is not in your library, but you could have another edition. The catalogue did not answer: check your connection and try again."
                    else "The catalogue did not answer. Check your connection and try again.",
                )
            } catch (_: SecurityException) {
                PhotoState.Failed("This photo can no longer be opened. Choose it again.")
            }
        }
    }

    private fun answer(f: Found, mine: List<Book>): Answer {
        val same = f.isbn?.let { isbn -> mine.firstOrNull { it.isbn == isbn } }
        val own = same ?: f.record?.let { r -> mine.firstOrNull { workKey(it.title, it.author) == workKey(r) } }
        return Answer(f, own, sameEdition = same != null)
    }

    fun retryPhoto() { lastPhoto?.let { readPhoto(it, checking) } }

    /** Libri consigliati, scritti "Titolo | Autore": si cercano nel catalogo e si scelgono come quelli di una foto. */
    fun readAnswer(text: String) {
        checking = false
        photoJob?.cancel()
        val lines = Wishes.parse(text)
        if (lines.isEmpty()) {
            photo.value = PhotoState.Failed("No list of books in this text. Copy Claude’s whole answer, down to the last lines, and paste it again.", fromText = true)
            return
        }
        photoJob = viewModelScope.launch {
            photo.value = PhotoState.Working("Looking up the catalogue…", fromText = true)
            photo.value = try {
                val found = coroutineScope {
                    lines.map { l -> async { Found("${l.title}, ${l.author}", Wishes.find(app.catalog, l), sure = true) } }.awaitAll()
                }
                val known = known()
                PhotoState.Review(found.mapIndexed { i, f -> item(i, f, known).let { it.copy(selected = it.selected && f.record != null && !it.wished) } }, fromText = true)
            } catch (_: IOException) {
                PhotoState.Failed("The catalogue did not answer. Check your connection and paste the answer again.", fromText = true)
            }
        }
    }

    /** Testo arrivato con "Condividi" da un'altra app, finché la schermata non lo prende. */
    val sharedText = MutableStateFlow<String?>(null)

    fun closePhoto() {
        photoJob?.cancel()
        photo.value = PhotoState.None
        clearPhotos()
    }

    /** Le foto servono solo al riconoscimento o al ritaglio: non restano sul telefono. */
    private fun clearPhotos() { File(app.cacheDir, "photos").listFiles()?.forEach { it.delete() } }

    // --- Copertina

    /** Immagine arrivata con "Condividi" da un'altra app, finché la schermata non la prende. */
    val sharedImage = MutableStateFlow<Uri?>(null)

    fun startCoverSearch(book: Book) = app.coverSearch.start(book.id)
    fun endCoverSearch() = app.coverSearch.end()

    /** Il libro per cui si cercava una copertina nel browser, se c'è ancora. */
    suspend fun coverTarget(): Long? = app.coverSearch.book()?.takeIf { id -> library.books.first().any { it.id == id } }

    fun setCover(book: Book, photo: Bitmap, crop: Crop) {
        app.coverSearch.end()
        viewModelScope.launch {
            message.value = try {
                library.setCover(book.id, withContext(Dispatchers.Default) { coverJpeg(photo, crop) })
                null
            } catch (_: IOException) {
                "The cover was not saved. Is the phone full?"
            }
            // Una foto da riconoscere può essere ancora aperta sotto.
            if (this@AppViewModel.photo.value == PhotoState.None) clearPhotos()
        }
    }

    fun removeCover(book: Book) { viewModelScope.launch { library.setCover(book.id, null) } }
    fun automaticCover(book: Book) { viewModelScope.launch { library.automaticCover(book.id) } }

    /** Opere già presenti: vero se sono in casa, falso se sono solo desiderate. */
    private suspend fun known(): Map<String, Boolean> =
        library.books.first().sortedBy { !it.wished }.associate { workKey(it.title, it.author) to !it.wished }

    private fun item(id: Int, f: Found, known: Map<String, Boolean>): ReviewItem {
        val has = f.record?.let { known[workKey(it)] }
        return ReviewItem(id, f, selected = f.sure && has != true, owned = has == true, wished = has == false)
    }

    fun toggle(id: Int) = review { items -> items.map { if (it.id == id && it.found.record != null) it.copy(selected = !it.selected) else it } }

    /** L'utente ha scelto un'altra scheda per una riga della foto. */
    fun replace(id: Int, record: CatalogRecord) {
        viewModelScope.launch {
            val owned = known()
            review { items ->
                items.map { if (it.id == id) item(id, it.found.copy(record = record, sure = true), owned).copy(selected = true) else it }
            }
        }
    }

    private fun review(change: (List<ReviewItem>) -> List<ReviewItem>) =
        photo.update { if (it is PhotoState.Review) it.copy(items = change(it.items)) else it }

    fun addSelected(wished: Boolean = false) {
        val items = (photo.value as? PhotoState.Review)?.items ?: return
        val books = items.filter { it.selected }.mapNotNull { i -> i.found.record?.let { toBook(it, i.found.isbn).copy(wished = wished) } }
        closePhoto()
        viewModelScope.launch { library.add(books) }
    }

    private fun toBook(r: CatalogRecord, isbn: String? = null) =
        Book(title = r.title, author = r.author, publisher = r.publisher, year = r.year, isbn = isbn ?: r.isbn, bid = r.bid)

    // --- Ricerca nel catalogo

    val search = MutableStateFlow<SearchState>(SearchState.Idle)
    private var searchJob: Job? = null

    fun searchCatalogue(text: String) {
        searchJob?.cancel()
        if (text.trim().length < 2) {
            search.value = SearchState.Idle
            return
        }
        searchJob = viewModelScope.launch {
            delay(500)
            search.value = SearchState.Loading
            search.value = try {
                val isbn = Isbn.normalize(text)
                val records = if (isbn != null) app.catalog.byIsbn(isbn) else app.catalog.byText(text.trim(), rows = 20)
                SearchState.Done(records.filter { it.printedBook }.distinctBy { listOf(workKey(it), it.publisher, it.year) })
            } catch (_: IOException) {
                SearchState.Failed
            }
        }
    }

    /** Esito dell'aggiunta di un desiderio, da mostrare all'utente. */
    val message = MutableStateFlow<String?>(null)

    fun add(record: CatalogRecord, wished: Boolean = false) = add(toBook(record).copy(wished = wished))
    fun add(book: Book) {
        viewModelScope.launch {
            if (book.wished) message.value = when (known()[workKey(book.title, book.author)]) {
                true -> "You already own this book"
                false -> "Already on your wishlist"
                null -> "Added to your wishlist"
            }
            library.add(listOf(book))
        }
    }

    fun bought(book: Book) { viewModelScope.launch { library.bought(book.id) } }
    fun setRating(book: Book, rating: Int) { viewModelScope.launch { library.setRating(book.id, rating) } }
    fun setNotes(book: Book, notes: String) { viewModelScope.launch { library.setNotes(book.id, notes) } }
    fun edit(book: Book) { viewModelScope.launch { library.edit(book) } }
    fun setRead(book: Book, read: Boolean) { viewModelScope.launch { library.setRead(book, read) } }
    fun setReference(book: Book) { viewModelScope.launch { library.setReference(book.id) } }
    fun answerReference(accepted: List<Long>, refused: List<Long>) { viewModelScope.launch { library.answerReference(accepted, refused) } }
    fun setReadAt(book: Book, date: Long) { viewModelScope.launch { library.setReadAt(book.id, date) } }
    fun setLoan(book: Book, to: String, since: Long) { viewModelScope.launch { library.setLoan(book.id, to, since) } }
    fun delete(book: Book) { viewModelScope.launch { library.delete(book) } }

    /** L'utente ha indicato l'edizione giusta di un libro già in libreria. Lo scaffale scelto resta. */
    fun setEdition(book: Book, r: CatalogRecord) =
        edit(book.renamed(r.title, r.author).copy(publisher = r.publisher, year = r.year, isbn = r.isbn, bid = r.bid, pending = true))

    // --- Scaffale scelto fra le proposte

    val shelf = MutableStateFlow(ShelfState())
    private var shelfJob: Job? = null

    /** [subject] vuoto: si parte dal libro. Altrimenti si cerca solo l'argomento scritto. */
    fun suggestShelves(book: Book, subject: String = "") {
        shelfJob?.cancel()
        val c = app.classifier
        val bySubject = subject.isNotBlank()
        shelf.value = if (bySubject) ShelfState(emptyList(), emptyList()) else ShelfState()
        shelfJob = viewModelScope.launch {
            if (bySubject) {
                delay(600)
                val found = shelves { c.similar(subject) }
                shelf.update { it.copy(similar = found) }
            } else {
                // Ogni gruppo compare appena pronto.
                launch { val found = shelves { c.sameBook(book.title, book.author) }; shelf.update { it.copy(sameBook = found) } }
                launch { val found = shelves { c.sameAuthor(book.title, book.author) }; shelf.update { it.copy(sameAuthor = found) } }
                launch { val found = shelves { c.similar(book.title, workKey(book.title, book.author)) }; shelf.update { it.copy(similar = found) } }
            }
        }
    }

    private suspend fun shelves(ask: suspend () -> List<Suggestion>): List<Suggestion> = try {
        ask()
    } catch (_: IOException) {
        shelf.update { it.copy(failed = true) }
        emptyList()
    }

    fun setShelf(book: Book, dewey: Dewey) { viewModelScope.launch { library.setDewey(book.id, dewey) } }

    // --- Quarta di copertina e parole chiave

    enum class AboutSearch { IDLE, LOADING, FAILED }

    val about = MutableStateFlow(AboutSearch.IDLE)
    private var aboutJob: Job? = null

    /** Aprendo la scheda si cerca solo se serve; [again] quando lo chiede l'utente. */
    fun findAbout(book: Book, again: Boolean = false) {
        aboutJob?.cancel()
        about.value = AboutSearch.IDLE
        if (!again && !book.aboutPending) return
        about.value = AboutSearch.LOADING
        aboutJob = viewModelScope.launch {
            about.value = if (library.findAbout(book.id, again)) AboutSearch.IDLE else AboutSearch.FAILED
        }
    }

    fun setAbout(book: Book, blurb: String, tags: List<String>) { viewModelScope.launch { library.setAbout(book, blurb, tags) } }

    // --- Copia di sicurezza

    /** Esito dell'ultima copia o dell'ultimo ripristino, da mostrare all'utente. */
    val backupMessage = MutableStateFlow<String?>(null)

    fun saveBackup(uri: Uri) = backup("The backup was not saved. Try again, or choose another place.") {
        val books = library.books.first()
        val text = library.backup(books)
        // "wt": se si sovrascrive un file più lungo non deve restare la coda di quello vecchio.
        val out = app.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("File not available")
        out.use { it.write(text.toByteArray()) }
        "Backup saved: ${count(books.size)}."
    }

    fun restoreBackup(uri: Uri) = backup("This file is not a RossLibrary backup, or it cannot be read. Your library has not changed.") {
        val input = app.contentResolver.openInputStream(uri) ?: throw IOException("File not available")
        val (restored, present) = library.restore(input.use { it.readBytes() }.decodeToString())
        "Restored: ${count(restored)}." + if (present > 0) " Already in your library: $present." else ""
    }

    private fun count(n: Int) = if (n == 1) "1 book" else "$n books"

    private fun backup(failure: String, work: suspend () -> String) {
        viewModelScope.launch {
            backupMessage.value = "Working…"
            backupMessage.value = try {
                withContext(Dispatchers.IO) { work() }
            } catch (_: IOException) {
                failure
            } catch (_: SecurityException) {
                failure
            }
        }
    }

    // --- Ebook e audiolibri

    val find = MutableStateFlow(FindState())
    private var findJob: Job? = null

    fun find(title: String, author: String, format: Format = find.value.format) {
        findJob?.cancel()
        find.value = FindState(title, author, format, loading = title.isNotBlank())
        if (title.isBlank()) return
        findJob = viewModelScope.launch {
            delay(600)
            val finder = app.finder
            val main = title.trim().substringBefore(": ")
            val free = async { if (format == Format.AUDIOBOOK) source("LibriVox") { finder.libriVox(main, author) } else null }
            val shop = async { source("Apple Books") { finder.apple(main, author, format) } }
            val results = listOfNotNull(free.await(), shop.await())
            find.update { it.copy(loading = false, sources = results) }
        }
    }

    private suspend fun source(name: String, ask: suspend () -> List<Offer>) = SourceResult(
        name,
        try {
            ask()
        } catch (_: IOException) {
            null
        },
    )
}

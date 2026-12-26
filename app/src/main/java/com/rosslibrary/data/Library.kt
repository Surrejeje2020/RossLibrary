package com.rosslibrary.data

import com.rosslibrary.catalog.AboutFinder
import com.rosslibrary.catalog.Classifier
import com.rosslibrary.catalog.Dewey
import com.rosslibrary.catalog.Tags
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** I libri salvati sul telefono. Dewey e copertina arrivano dopo, senza far aspettare chi aggiunge. */
class Library(
    private val dao: BookDao,
    private val classifier: Classifier,
    private val aboutFinder: AboutFinder,
    private val coverDir: File,
    private val scope: CoroutineScope,
) {
    val books = dao.all()
    private val classifying = Mutex()
    private val readingAbout = Mutex()
    private val aboutQueue = Mutex()

    suspend fun add(books: List<Book>) {
        dao.add(books)
        classifyPending()
    }

    suspend fun edit(book: Book) {
        dao.update(book)
        if (book.pending || book.aboutPending) classifyPending()
    }

    suspend fun setDewey(id: Long, dewey: Dewey) = dao.setDewey(id, dewey.code, dewey.label)

    /** Quarta e parole chiave scritte o corrette dall'utente: la ricerca automatica non le tocca più. */
    suspend fun setAbout(book: Book, blurb: String, tags: List<String>) =
        dao.setAbout(book.id, blurb, if (blurb == book.blurb) book.blurbSource else "", tags.joinToString("\n"))

    /** Cerca subito quarta e parole chiave di un libro. Falso: Apple non ha risposto. */
    suspend fun findAbout(id: Long, again: Boolean = false): Boolean = readingAbout.withLock {
        if (again) dao.askAbout(id)
        val b = dao.get(id)?.takeIf { it.aboutPending } ?: return true
        val a = aboutFinder.find(b.title, b.author, b.dewey, b.deweyLabel)
        // Restano il testo scritto dall'utente e, se la ricerca non trova niente, quello che c'era.
        val keep = b.blurb.isNotEmpty() && (b.blurbSource.isEmpty() || a.blurb.isEmpty())
        dao.aboutFound(
            b.id, b.title, b.author, if (keep) b.blurb else a.blurb, if (keep) b.blurbSource else a.source,
            Tags.merge(b.tagList(), a.tags).joinToString("\n"), pending = !a.complete,
        )
        a.complete
    }

    /** Un libro alla volta e senza fretta: Apple accetta circa venti richieste al minuto. */
    private suspend fun findPendingAbout() {
        for (b in dao.aboutPending()) {
            if (!findAbout(b.id)) return
            delay(ABOUT_PAUSE_MS)
        }
    }

    /** Dalla lista dei desideri alla libreria. */
    suspend fun bought(id: Long) = dao.bought(id, System.currentTimeMillis())

    suspend fun setRating(id: Long, rating: Int) = dao.setRating(id, rating)

    suspend fun setNotes(id: Long, notes: String) = dao.setNotes(id, notes)

    suspend fun setRead(book: Book, read: Boolean) = dao.setRead(book.id, read, if (read) finishedAt(book, System.currentTimeMillis()) else 0)

    suspend fun setReadAt(id: Long, readAt: Long) = dao.setRead(id, true, readAt)

    /** [to] vuoto: il libro è tornato. */
    suspend fun setLoan(id: Long, to: String, since: Long) = dao.setLoan(id, to, if (to.isEmpty()) 0 else since)

    suspend fun delete(book: Book) {
        dao.delete(book.id)
        withContext(Dispatchers.IO) { book.coverFile?.let { File(coverDir, it).delete() } }
    }

    fun coverOf(book: Book): File? = book.coverFile?.let { File(coverDir, it) }

    /** Dopo un aggiornamento dell'app la ricerca può essere migliorata: si riprova con i libri senza scaffale. */
    suspend fun retryUnclassified() = dao.retryUnclassified()

    /** Completa i libri in attesa. Senza rete restano in attesa fino al prossimo avvio o alla prossima aggiunta. */
    fun classifyPending() {
        scope.launch {
            classifying.withLock {
                for (b in dao.pending()) {
                    val r = try {
                        classifier.classify(b.title, b.author, b.isbn, b.bid)
                    } catch (_: IOException) {
                        return@withLock
                    }
                    val cover = r.cover?.let { bytes ->
                        withContext(Dispatchers.IO) {
                            coverDir.mkdirs()
                            // Nome sempre nuovo: con lo stesso nome la schermata terrebbe la copertina vecchia.
                            "${b.id}-${System.currentTimeMillis()}.jpg".also { File(coverDir, it).writeBytes(bytes) }
                        }
                    }
                    val saved = dao.classified(b.id, b.title, b.author, r.dewey?.code.orEmpty(), r.dewey?.label.orEmpty(), cover)
                    if (cover != null) {
                        val unused = if (saved > 0) b.coverFile else cover
                        withContext(Dispatchers.IO) { unused?.let { File(coverDir, it).delete() } }
                    }
                }
            }
            if (aboutQueue.tryLock()) {
                try {
                    findPendingAbout()
                } finally {
                    aboutQueue.unlock()
                }
            }
        }
    }

    companion object {
        private const val ABOUT_PAUSE_MS = 3500L
        private const val JUST_ADDED_MS = 2 * 24 * 60 * 60 * 1000L

        /** Chi segna letto un libro appena catalogato di solito l'ha letto anni prima: la data resta da dire. */
        fun finishedAt(book: Book, now: Long): Long = if (now - book.addedAt < JUST_ADDED_MS) 0 else now
    }
}

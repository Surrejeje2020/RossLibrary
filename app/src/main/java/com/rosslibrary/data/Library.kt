package com.rosslibrary.data

import com.rosslibrary.catalog.AboutFinder
import com.rosslibrary.catalog.Classifier
import com.rosslibrary.catalog.Dewey
import com.rosslibrary.catalog.Reference
import com.rosslibrary.catalog.Tags
import com.rosslibrary.catalog.runCatchingIo
import java.io.File
import java.io.IOException
import java.util.UUID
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
        if (a.complete && b.coverFile == null && !b.ownCover) appleCover(b, a.artwork)
        a.complete
    }

    /** Un libro alla volta e senza fretta: Apple accetta circa venti richieste al minuto. */
    private suspend fun findPendingAbout() {
        for (b in dao.aboutPending()) {
            if (!findAbout(b.id)) return
            delay(ABOUT_PAUSE_MS)
        }
        for (b in dao.coverless()) {
            val artwork = try {
                aboutFinder.artwork(b.title, b.author)
            } catch (_: IOException) {
                return
            }
            appleCover(b, artwork)
            delay(ABOUT_PAUSE_MS)
        }
    }

    /** Se l'immagine non arriva, il libro resta fra quelli da riprovare. */
    private suspend fun appleCover(b: Book, artwork: String) {
        val file = if (artwork.isEmpty()) null else saveCover(runCatchingIo { aboutFinder.image(artwork) } ?: return)
        dao.coverFound(b.id, b.title, b.author, file)
        dropUnused(b.id, file)
    }

    /** Nome sempre nuovo: con lo stesso nome la schermata terrebbe la copertina vecchia. */
    private suspend fun saveCover(bytes: ByteArray): String = withContext(Dispatchers.IO) {
        coverDir.mkdirs()
        "${UUID.randomUUID()}.jpg".also { File(coverDir, it).writeBytes(bytes) }
    }

    /** Cancella le copertine che il libro non usa: nel frattempo può averne avuta un'altra. */
    private suspend fun dropUnused(id: Long, vararg files: String?) {
        val used = dao.get(id)?.coverFile
        withContext(Dispatchers.IO) { files.forEach { f -> if (f != null && f != used) File(coverDir, f).delete() } }
    }

    /** Copertina scelta dall'utente; null la toglie. */
    suspend fun setCover(id: Long, image: ByteArray?) {
        val old = dao.get(id)?.coverFile
        dao.setCover(id, image?.let { saveCover(it) })
        dropUnused(id, old)
    }

    suspend fun automaticCover(id: Long) {
        val old = dao.get(id)?.coverFile
        dao.askCover(id)
        dropUnused(id, old)
        classifyPending()
    }

    /** La copia comprende le copertine scelte dall'utente; le altre si riscaricano. */
    suspend fun backup(books: List<Book>): String = withContext(Dispatchers.IO) {
        Backup.write(books) { b -> if (b.ownCover) runCatchingIo { coverOf(b)?.readBytes() } else null }
    }

    /** Aggiunge i libri di una copia che mancano. Restituisce quanti sono e quanti c'erano già. */
    suspend fun restore(text: String): Pair<Int, Int> {
        val saved = Backup.read(text)
        val missing = Backup.missing(saved.map { it.book }, dao.list()).toSet()
        val books = saved.filter { it.book in missing }.map { s -> s.cover?.let { s.book.copy(coverFile = saveCover(it), ownCover = true) } ?: s.book }
        if (books.isNotEmpty()) add(books)
        return books.size to saved.size - books.size
    }

    /** Dalla lista dei desideri alla libreria. */
    suspend fun bought(id: Long) = dao.bought(id, System.currentTimeMillis())

    suspend fun setRating(id: Long, rating: Int) = dao.setRating(id, rating)

    suspend fun setNotes(id: Long, notes: String) = dao.setNotes(id, notes)

    suspend fun setRead(book: Book, read: Boolean) = dao.setRead(
        book.id, read,
        when {
            !read -> 0
            book.reference && book.readAt > 0 -> book.readAt
            else -> finishedAt(book, System.currentTimeMillis())
        },
    )

    suspend fun setReference(id: Long) = dao.setReference(listOf(id))

    /** Risposta ai libri proposti da [suggestedReference]: quelli non accettati non si propongono più. */
    suspend fun answerReference(accepted: List<Long>, refused: List<Long>) {
        accepted.chunked(SQL_IDS).forEach { dao.setReference(it) }
        refused.chunked(SQL_IDS).forEach { dao.referenceRefused(it) }
    }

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
                    val cover = r.cover?.let { saveCover(it) }
                    dao.classified(b.id, b.title, b.author, r.dewey?.code.orEmpty(), r.dewey?.label.orEmpty(), cover)
                    dropUnused(b.id, b.coverFile, cover)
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
        /** SQLite accetta al massimo 999 valori per comando. */
        private const val SQL_IDS = 900
        private const val ABOUT_PAUSE_MS = 3500L
        private const val JUST_ADDED_MS = 2 * 24 * 60 * 60 * 1000L

        /** I libri che sembrano da consultare e su cui l'utente non ha ancora detto niente. */
        fun suggestedReference(books: List<Book>): List<Book> =
            books.filter { !it.wished && !it.read && !it.reference && !it.referenceAsked && !it.pending && Reference.looksLike(it.title, it.dewey, it.deweyLabel) }

        /** Chi segna letto un libro appena catalogato di solito l'ha letto anni prima: la data resta da dire. */
        fun finishedAt(book: Book, now: Long): Long = if (now - book.addedAt < JUST_ADDED_MS) 0 else now
    }
}

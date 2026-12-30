package com.rosslibrary.data

import com.rosslibrary.photo.BookIdentifier.Companion.workKey
import java.io.IOException
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Copia di sicurezza in JSON leggibile. Ci sono solo le copertine scelte dall'utente: le altre si riscaricano. */
object Backup {
    private const val APP = "RossLibrary"

    /** 2: anche la lista dei desideri. Le versioni che non la conoscono metterebbero i desideri fra i libri. */
    private const val FORMAT = 2

    @Serializable
    private data class FileDto(val app: String = "", val format: Int = 0, val books: List<BookDto> = emptyList())

    @Serializable
    private data class BookDto(
        val title: String,
        val author: String = "",
        val publisher: String = "",
        val year: String = "",
        val isbn: String? = null,
        val bid: String? = null,
        val dewey: String = "",
        val deweyLabel: String = "",
        val read: Boolean = false,
        val addedAt: Long = 0,
        val blurb: String = "",
        val blurbSource: String = "",
        val tags: List<String> = emptyList(),
        val wished: Boolean = false,
        val rating: Int = 0,
        val notes: String = "",
        val lentTo: String = "",
        val lentAt: Long = 0,
        val readAt: Long = 0,
        val reference: Boolean = false,
        val referenceAsked: Boolean = false,
        /** Immagine JPEG in base64. */
        val cover: String? = null,
    )

    class Saved(val book: Book, val cover: ByteArray?)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    fun write(books: List<Book>, cover: (Book) -> ByteArray? = { null }): String = json.encodeToString(
        FileDto(APP, FORMAT, books.map { BookDto(it.title, it.author, it.publisher, it.year, it.isbn, it.bid, it.dewey, it.deweyLabel, it.read, it.addedAt, it.blurb, it.blurbSource, it.tagList(), it.wished, it.rating, it.notes, it.lentTo, it.lentAt, it.readAt, it.reference, it.referenceAsked, cover(it)?.let(Base64.getEncoder()::encodeToString)) }),
    )

    /** Un file di altro tipo, rovinato o di una versione futura è una [IOException]: la libreria non viene toccata. */
    fun read(text: String): List<Saved> {
        val file = try {
            json.decodeFromString<FileDto>(text)
        } catch (e: SerializationException) {
            throw IOException("Not a RossLibrary backup", e)
        }
        if (file.app != APP) throw IOException("Not a RossLibrary backup")
        if (file.format > FORMAT) throw IOException("Backup from a newer version")
        return file.books.filter { it.title.isNotBlank() }.map {
            val book = Book(
                title = it.title, author = it.author, publisher = it.publisher, year = it.year, isbn = it.isbn, bid = it.bid,
                dewey = it.dewey, deweyLabel = it.deweyLabel, read = it.read, addedAt = it.addedAt,
                blurb = it.blurb, blurbSource = it.blurbSource, tags = it.tags.joinToString("\n"),
                aboutPending = it.blurb.isEmpty() && it.tags.isEmpty(),
                wished = it.wished, rating = it.rating.coerceIn(0, 5), notes = it.notes,
                lentTo = it.lentTo, lentAt = it.lentAt, readAt = it.readAt, reference = it.reference, referenceAsked = it.referenceAsked,
            )
            // Una copertina rovinata non deve impedire di riavere i libri.
            Saved(book, it.cover?.let { c -> runCatching { Base64.getDecoder().decode(c) }.getOrNull() })
        }
    }

    /** I libri della copia che non sono già in libreria. Quelli presenti restano come sono. */
    fun missing(backup: List<Book>, library: List<Book>): List<Book> {
        val present = library.filter { !it.wished }.map(::key).toSet()
        val works = library.map { workKey(it.title, it.author) }.toSet()
        return backup.filter { if (it.wished) workKey(it.title, it.author) !in works else key(it) !in present }
    }

    /** Due edizioni diverse della stessa opera sono due libri. */
    private fun key(b: Book) = listOf(workKey(b.title, b.author), b.isbn.orEmpty(), b.publisher, b.year)
}

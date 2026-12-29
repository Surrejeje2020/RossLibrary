package com.rosslibrary.find

import com.rosslibrary.catalog.Catalog
import com.rosslibrary.catalog.CatalogRecord
import com.rosslibrary.catalog.Words
import com.rosslibrary.data.Book
import com.rosslibrary.photo.BookIdentifier.Companion.workKey

/** Dai consigli di Claude alla lista dei desideri. */
object Wishes {
    private const val MAX = 20

    /** La riga che la domanda chiede a Claude per ogni libro nuovo. */
    const val LINE = "Titolo | Autore"

    data class Line(val title: String, val author: String)

    /** Le righe "Titolo | Autore" di una risposta, con o senza elenco puntato e grassetti. */
    fun parse(text: String): List<Line> = text.lines().mapNotNull { raw ->
        val line = raw.trim().trimStart('-', '*', '•', '>', ' ').replace(Regex("^\\d+[.)]\\s+"), "").replace("*", "").replace("`", "")
        val parts = line.split('|').map { it.trim().trim('"', '“', '”', '«', '»', '_').trim() }
        if (parts.size != 2 || parts.any { p -> p.none(Char::isLetterOrDigit) || p.length > 150 }) null else Line(parts[0], parts[1])
    }.filter { !"${it.title} | ${it.author}".endsWith(LINE) }.distinctBy { workKey(it.title, it.author) }.take(MAX)

    /**
     * La scheda del catalogo di un libro consigliato, o null se il catalogo non lo conosce. Contano anche
     * articoli e preposizioni: "Le Marlboro di Sarajevo" non deve diventare "Marlboro de Sarajevo".
     */
    suspend fun find(catalog: Catalog, wanted: Line): CatalogRecord? {
        val title = Words.significant(wanted.title.substringBefore(": "))
        val whole = Words.tokens(wanted.title.substringBefore(": "))
        val surname = Words.significant(wanted.author).lastOrNull() ?: return null
        return catalog.byText((title + surname).joinToString(" "), rows = 20).filter { r ->
            val words = Words.tokens(r.title)
            r.printedBook && title.all { w -> words.any { Words.similar(it, w) } } && Words.sameAuthor(r.author, wanted.author)
        }.minWithOrNull(compareBy({ r -> Words.tokens(r.title).let { t -> whole.count { it !in t } } }, { Words.significant(it.title.substringBefore(": ")).size }, { it.publisher.isEmpty() }, { -(it.year.toIntOrNull() ?: 0) }))
    }

    /** Che cosa inserire e che cosa cambiare quando arrivano libri nuovi. */
    data class Change(val insert: List<Book>, val update: List<Book>)

    /**
     * Un libro comprato prende il posto del desiderio, con le note già scritte.
     * Un desiderio già in casa, o già in lista, non si aggiunge.
     */
    fun merge(present: List<Book>, incoming: List<Book>): Change {
        val insert = mutableListOf<Book>()
        val update = mutableListOf<Book>()
        val wishes = present.filter { it.wished }.toMutableList()
        val known = present.map(::key).toMutableSet()
        for (b in incoming.sortedBy { it.wished }) {
            if (b.wished) {
                if (known.add(key(b))) insert += b
                continue
            }
            known += key(b)
            val wish = wishes.firstOrNull { key(it) == key(b) }
            if (wish == null) {
                insert += b
                continue
            }
            wishes -= wish
            val text = if (b.blurb.isEmpty() && b.tags.isEmpty()) wish else b
            update += b.copy(
                id = wish.id, coverFile = b.coverFile ?: wish.coverFile, ownCover = b.ownCover || wish.ownCover, notes = b.notes.ifEmpty { wish.notes },
                dewey = b.dewey.ifEmpty { wish.dewey }, deweyLabel = if (b.dewey.isEmpty()) wish.deweyLabel else b.deweyLabel,
                blurb = text.blurb, blurbSource = text.blurbSource, tags = text.tags, aboutPending = text.aboutPending,
            )
        }
        return Change(insert, update)
    }

    private fun key(b: Book) = workKey(b.title, b.author)
}

package com.rosslibrary.catalog

import com.rosslibrary.photo.BookIdentifier.Companion.workKey
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Uno scaffale proposto e il libro del catalogo da cui viene, perché l'utente possa giudicare. */
data class Suggestion(val dewey: Dewey, val example: CatalogRecord, val books: Int)

/** Il posto di un libro sugli scaffali e la sua copertina. */
class Classifier(private val catalog: Catalog, private val openLibrary: OpenLibrary) {
    data class Result(val dewey: Dewey?, val cover: ByteArray?)

    /** Molte schede non hanno il codice Dewey: si guardano anche le altre edizioni della stessa opera. */
    suspend fun classify(title: String, author: String, isbn: String?, bid: String?): Result {
        val words = (Words.significant(title.substringBefore(": ")).take(5) + Words.significant(author).takeLast(1)).distinct()
        val key = workKey(title, author)
        val sameBook = isbn?.let { catalog.byIsbn(it) }.orEmpty().map { it.bid }
        val sameWork = catalog.byText(words.joinToString(" "), rows = MAX_EDITIONS).filter { workKey(it) == key }
            .sortedByDescending { it.isbn != null }.map { it.bid }
        val bids = (listOfNotNull(bid?.takeIf { it.startsWith("IT") }) + sameBook + sameWork).distinct()
        // Spesso il codice sta solo in poche edizioni, anche oltre la ventesima: si va avanti finché due schede concordano.
        val codes = mutableListOf<List<Dewey>>()
        for (batch in bids.chunked(BATCH)) {
            codes += coroutineScope { batch.map { async { runCatchingIo { catalog.detail(it) } } }.awaitAll() }.mapNotNull { it?.dewey }
            if (codes.mapNotNull(Dewey::best).groupBy { it.code }.any { it.value.size >= 2 }) break
        }
        val fromSbn = Dewey.choose(codes)

        val works = runCatchingIo { openLibrary.byWork(title.substringBefore(": "), author) }.orEmpty()
        val dewey = fromSbn ?: works.firstNotNullOfOrNull { it.dewey }?.let { Dewey(it, 0) }
        return Result(dewey, openLibrary.cover(isbn, works.firstNotNullOfOrNull { it.coverId }))
    }

    /** Codici di questo stesso libro: tutte le edizioni, non solo il codice più usato. */
    suspend fun sameBook(title: String, author: String): List<Suggestion> = coroutineScope {
        val main = title.substringBefore(": ")
        val works = async { runCatchingIo { openLibrary.byWork(main, author) }.orEmpty() }
        val key = workKey(title, author)
        val words = (Words.significant(main).take(5) + Words.significant(author).takeLast(1)).distinct()
        val editions = catalog.byText(words.joinToString(" "), rows = MAX_EDITIONS).filter { workKey(it) == key }
        ranked(withCodes(editions, enough = MAX_EDITIONS) + codesOf(works.await()))
    }

    /** Dove le biblioteche mettono gli altri libri dell'autore. */
    suspend fun sameAuthor(title: String, author: String): List<Suggestion> {
        val name = Words.significant(author)
        if (name.isEmpty()) return emptyList()
        val key = workKey(title, author)
        return coroutineScope {
            val works = async { runCatchingIo { openLibrary.byAuthor(author) }.orEmpty().filter { workKey(it.record) != key } }
            val books = catalog.byText(name.joinToString(" "), rows = MAX_EDITIONS).filter { workKey(it) != key && Words.sameAuthor(author, it.author) }
            ranked(withCodes(books) + codesOf(works.await()))
        }
    }

    /** Libri con parole simili: il titolo di un libro, o un argomento scritto dall'utente. */
    suspend fun similar(text: String, except: String = ""): List<Suggestion> {
        val words = Words.significant(text).distinct().take(6)
        // Il catalogo vuole tutte le parole: si prova con sempre meno, tenendo le più lunghe, cioè le più precise.
        val longest = words.sortedByDescending { it.length }
        val queries = (listOf(words, longest.take(3), longest.take(2)) + longest.take(3).map(::listOf)).filter { it.isNotEmpty() }.distinctBy { it.toSet() }
        val found = mutableListOf<CatalogRecord>()
        for (q in queries) {
            found += catalog.byText(q.joinToString(" "), rows = 30).filter { workKey(it) != except }
            if (found.distinctBy { workKey(it) }.size >= BATCH) break
        }
        return ranked(withCodes(found))
    }

    private suspend fun withCodes(records: List<CatalogRecord>, enough: Int = 5): List<Pair<CatalogRecord, Dewey>> {
        // Prima un'edizione per opera, così le prime richieste coprono più libri; poi le altre.
        val printed = records.filter { it.printedBook }.distinctBy { it.bid }
        val order = printed.groupBy { workKey(it) }.values.flatMap { g -> g.mapIndexed { i, r -> i to r } }.sortedBy { it.first }.map { it.second }
        val found = mutableListOf<Pair<CatalogRecord, Dewey>>()
        for (batch in order.take(MAX_EDITIONS).chunked(BATCH)) {
            found += coroutineScope {
                batch.map { r -> async { runCatchingIo { catalog.detail(r.bid) }?.let { d -> Dewey.best(d.dewey) }?.let { r to it } } }.awaitAll()
            }.filterNotNull()
            if (found.size >= enough) break
        }
        return found
    }

    private fun codesOf(works: List<OpenLibrary.Work>) = works.flatMap { w -> w.codes.map { w.record to Dewey(it, 0) } }

    private fun ranked(found: List<Pair<CatalogRecord, Dewey>>): List<Suggestion> =
        found.groupBy { it.second.code }.values.sortedByDescending { it.size }.map { g ->
            val label = g.map { it.second.label }.maxBy { it.length }.ifEmpty { Shelves.name(g[0].second.code) }
            Suggestion(g[0].second.copy(label = label), g[0].first, g.distinctBy { workKey(it.first) }.size)
        }

    private companion object {
        const val BATCH = 10
        const val MAX_EDITIONS = 40
    }
}

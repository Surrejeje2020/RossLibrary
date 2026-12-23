package com.rosslibrary.catalog

import com.rosslibrary.photo.BookIdentifier.Companion.workKey
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Il posto di un libro sugli scaffali e la sua copertina. */
class Classifier(private val catalog: Catalog, private val openLibrary: OpenLibrary) {
    data class Result(val dewey: Dewey?, val cover: ByteArray?)

    /** Molte schede non hanno il codice Dewey: si guardano anche le altre edizioni della stessa opera. */
    suspend fun classify(title: String, author: String, isbn: String?, bid: String?): Result {
        val words = (Words.significant(title.substringBefore(": ")).take(5) + Words.significant(author).takeLast(1)).distinct()
        val key = workKey(title, author)
        val sameBook = isbn?.let { catalog.byIsbn(it) }.orEmpty().map { it.bid }
        val sameWork = catalog.byText(words.joinToString(" "), rows = 20).filter { workKey(it) == key }
            .sortedByDescending { it.isbn != null }.map { it.bid }
        val bids = (listOfNotNull(bid?.takeIf { it.startsWith("IT") }) + sameBook + sameWork).distinct().take(MAX_RECORDS)
        val details = coroutineScope { bids.map { async { runCatchingIo { catalog.detail(it) } } }.awaitAll() }
        val fromSbn = Dewey.choose(details.mapNotNull { it?.dewey })

        val works = runCatchingIo { openLibrary.byWork(title.substringBefore(": "), author) }.orEmpty()
        val dewey = fromSbn ?: works.firstNotNullOfOrNull { it.dewey }?.let { Dewey(it, 0) }
        return Result(dewey, openLibrary.cover(isbn, works.firstNotNullOfOrNull { it.coverId }))
    }

    private companion object {
        const val MAX_RECORDS = 10
    }
}

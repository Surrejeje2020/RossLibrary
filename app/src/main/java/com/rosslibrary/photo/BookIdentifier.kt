package com.rosslibrary.photo

import com.rosslibrary.catalog.Catalog
import com.rosslibrary.catalog.CatalogRecord
import com.rosslibrary.catalog.Isbn
import com.rosslibrary.catalog.Words
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Un libro visto nella foto. [record] è null quando il catalogo non ha dato una risposta credibile. */
data class Found(
    val seenText: String,
    val record: CatalogRecord?,
    /** Titolo e autore si leggono entrambi nella foto (o c'è il codice ISBN). */
    val sure: Boolean,
    val isbn: String? = null,
)

/** Dalle scritte di una foto ai libri del catalogo. Gli errori di rete escono come IOException. */
class BookIdentifier(private val catalog: Catalog, private val isbnFallback: suspend (String) -> CatalogRecord? = { null }) {

    suspend fun identify(photo: PhotoText): List<Found> {
        val lines = photo.lines
        val isbns = (photo.barcodes.mapNotNull(Isbn::normalize) + lines.flatMap { Isbn.findIn(it.text) }).distinct()
        val byIsbn = coroutineScope { isbns.map { async { it to forIsbn(it) } }.awaitAll() }
        // Il codice è una risposta esatta: il resto della foto è il testo della quarta di copertina.
        val exact = byIsbn.mapNotNull { (isbn, r) -> r?.let { Found(it.title, it, sure = true, isbn = isbn) } }
        if (exact.isNotEmpty()) return exact

        val results = Search().run(Layout.regions(lines))
        // Un ISBN letto ma sconosciuto ai cataloghi si può ancora completare a mano.
        return if (results.none { it.record != null } && isbns.isNotEmpty()) isbns.map { Found("ISBN $it", null, sure = false, isbn = it) } else results
    }

    private suspend fun forIsbn(isbn: String): CatalogRecord? {
        val best = catalog.byIsbn(isbn).maxWithOrNull(compareBy({ it.printedBook }, { it.author.isNotEmpty() }, { it.year }))
        return (best ?: isbnFallback(isbn))?.copy(isbn = isbn)
    }

    private inner class Search {
        private val cache = ConcurrentHashMap<Set<String>, List<CatalogRecord>>()

        suspend fun run(regions: List<List<TextLine>>): List<Found> {
            val found = coroutineScope { regions.map { async { region(it) } }.awaitAll() }.map { it.toMutableList() }
            // Un titolo su due righe sembra due dorsi vicini: si riprova unendo quelli non riconosciuti.
            val out = mutableListOf<List<Found>>()
            var i = 0
            while (i < regions.size) {
                val next = i + 1
                if (next < regions.size && regions[i][0].vertical && regions[next][0].vertical &&
                    !solved(found[i]) && !solved(found[next])
                ) {
                    val joined = region(regions[i] + regions[next])
                    if (solved(joined)) {
                        out += joined
                        i += 2
                        continue
                    }
                }
                out += found[i]
                i++
            }
            return out.flatten().distinctBy { it.record?.let(::workKey) ?: it.seenText }
        }

        private fun solved(f: List<Found>) = f.any { it.sure }

        /** Trova un libro, toglie le sue righe e ricomincia: così una pila di libri dà più risultati. */
        private suspend fun region(lines: List<TextLine>): List<Found> {
            // Su una copertina l'editore è una riga a sé; in una pila sta sulla riga del suo libro.
            val loosePublishers = publishersIn(lines.filter { Words.searchable(it.text).isEmpty() })
            var left = lines.filter { Words.searchable(it.text).isNotEmpty() }
            val found = mutableListOf<Found>()
            while (left.isNotEmpty() && found.size < MAX_PER_REGION) {
                val match = best(left) ?: break
                if (!match.sure && found.isNotEmpty()) break
                val used = left.filter { explains(match.record, it) }.ifEmpty { break }
                val hit = edition(match, publishersIn(used).ifEmpty { loosePublishers })
                found += Found(used.joinToString(" · ") { it.text }, hit.work(), hit.sure)
                if (!hit.sure) break
                left = left - used.toSet()
            }
            if (found.isEmpty() && left.any { l -> Words.searchable(l.text).any { it.length >= 4 } }) {
                val seen = left.sortedByDescending { it.size }.take(3).joinToString(" ") { it.text }
                found += Found(seen, null, sure = false)
            }
            return found
        }

        private fun publishersIn(lines: List<TextLine>) = Words.publishersIn(lines.flatMap { Words.tokens(it.text) })

        /** Se si legge l'editore, si cerca la sua edizione. */
        private suspend fun edition(hit: Match, publishers: List<String>): Match {
            if (!hit.sure || publishers.isEmpty()) return hit
            val book = (Words.searchable(mainTitle(hit.record.title)).take(3) + Words.searchable(hit.record.author).takeLast(1))
            fun known() = cache.values.flatten().filter { workKey(it) == workKey(hit.record) }
            fun List<CatalogRecord>.published() = any { r -> Words.tokens(r.publisher).any { it in publishers } }
            if (!known().published()) coroutineScope { publishers.take(3).map { async { ask(book + it) } }.awaitAll() }
            return known().mapNotNull { Match.of(it, hit.seen, publishers) }.filter { it.sure && it.publisherRead }.maxOrNull()?.spelledLike(hit) ?: hit
        }

        private suspend fun best(lines: List<TextLine>): Match? {
            val seen = lines.flatMap { Words.tokens(it.text) }.distinct()
            var fallback: Match? = null
            // A blocchi di tre: poche richieste quando la prima basta, poca attesa quando non basta.
            for (batch in queries(lines).chunked(3)) {
                val records = coroutineScope { batch.map { async { ask(it) } }.awaitAll() }.flatten()
                val matches = records.mapNotNull { Match.of(it, seen, emptyList()) }
                val top = matches.maxOrNull() ?: continue
                val match = matches.firstOrNull { it.authorExact }?.let(top::spelledLike) ?: top
                if (match.sure) return match
                fallback = maxOf(fallback ?: match, match)
            }
            return fallback
        }

        private suspend fun ask(words: List<String>): List<CatalogRecord> {
            val key = words.toSet()
            return cache[key] ?: catalog.byText(words.joinToString(" ")).also { cache[key] = it }
        }
    }

    /** Quanto una scheda corrisponde a ciò che si legge. */
    private class Match(
        val record: CatalogRecord,
        val sure: Boolean,
        val publisherRead: Boolean,
        val authorExact: Boolean,
        val seen: List<String>,
        private val score: Double,
    ) : Comparable<Match> {
        override fun compareTo(other: Match) = compareValuesBy(this, other, { it.sure }, { it.score }, { it.record.year })

        /**
         * Copertine e dorsi dicono quale opera è, non quale edizione: l'editore resta solo se si legge,
         * anno e ISBN sarebbero inventati.
         */
        fun work() = record.copy(publisher = if (publisherRead) record.publisher else "", year = "", isbn = null)

        /** Stessa scheda, con l'autore scritto come nell'altra se qui è un refuso ("Rowiling"). */
        fun spelledLike(other: Match): Match =
            if (authorExact || !other.authorExact || Words.significant(mainTitle(record.title)) != Words.significant(mainTitle(other.record.title))) this
            else Match(record.copy(author = other.record.author), sure, publisherRead, true, seen, score)

        companion object {
            fun of(r: CatalogRecord, seen: List<String>, publishers: List<String>): Match? {
                val authorWords = Words.significant(r.author)
                val title = mainTitle(r.title)
                // "Calvino" di Calvino non deve vincere solo perché si legge il nome dell'autore.
                val titleWords = (Words.significant(title) - authorWords.toSet()).ifEmpty { return null }
                fun read(w: String) = seen.any { Words.similar(it, w) }
                val letters = titleWords.sumOf { it.length }
                val matched = titleWords.filter(::read).sumOf { it.length }
                val cover = matched.toDouble() / letters
                val authorRead = authorWords.lastOrNull()?.let(::read) ?: false
                // Le schede allungano i titoli: "Il riposo della polpetta e altre storie intorno al cibo".
                val start = titleWords.takeWhile(::read)
                val startRead = start.size >= 2 && start.sumOf { it.length } >= 8
                val sure = authorRead && (cover >= (if (letters < 6) 1.0 else 0.75) || startRead)
                val plausible = cover == 1.0 && titleWords.size >= 2 || authorRead && cover >= 0.5
                if (!sure && !plausible) return null
                val publisher = Words.tokens(r.publisher).any { it in publishers }
                val exact = authorWords.lastOrNull() in seen
                val score = matched - 1.5 * (letters - matched) +
                    (if (publisher) 1.5 else 0.0) + (if (r.isbn != null) 0.5 else 0.0) + (if (r.printedBook) 2.0 else 0.0) +
                    // Nelle schede ci sono refusi e accenti persi: meglio quelle scritte bene.
                    (if (exact) 1.0 else 0.0) + (if (r.title.any { it > '\u007f' }) 0.4 else 0.0)
                return Match(r, sure, publisher, exact, seen, score)
            }
        }
    }

    companion object {
        private const val MAX_PER_REGION = 12
        private const val MAX_WORDS = 7

        fun mainTitle(title: String) = title.substringBefore(": ")

        /** Stessa opera, anche in edizioni diverse. */
        fun workKey(r: CatalogRecord): String = workKey(r.title, r.author)
        fun workKey(title: String, author: String): String =
            Words.significant(mainTitle(title)).joinToString(" ") + "|" + Words.significant(author).lastOrNull().orEmpty()

        /** La riga contiene parole del titolo o dell'autore trovati. */
        private fun explains(r: CatalogRecord, line: TextLine): Boolean {
            val book = Words.significant(r.title) + Words.significant(r.author)
            val words = Words.searchable(line.text)
            return words.count { w -> book.any { Words.similar(it, w) } } * 2 >= words.size
        }

        /**
         * Il catalogo vuole tutte le parole: una di troppo, o letta male, e non trova nulla.
         * Si parte dalle scritte più grandi e si prova con sempre meno parole.
         */
        fun queries(lines: List<TextLine>): List<List<String>> {
            val rows = lines.sortedByDescending { it.size }.map { Words.searchable(it.text).distinct() }.filter { it.isNotEmpty() }
            val top = rows.take(4)
            val out = mutableListOf<List<String>>()
            out += top.take(3).flatten()
            out += top.filter { it.size >= 3 }
            for (i in top.indices) for (j in i + 1 until top.size) out += top[i] + top[j]
            // Una parola letta male blocca le ricerche sopra: la si esclude una alla volta.
            val base = top.take(2).flatten().distinct().take(5)
            if (base.size >= 3) for (w in base) out += base - w
            out += top.filter { it.size == 2 }
            out += rows.drop(4).filter { it.size >= 3 }.take(8)
            if (rows.size == 1 && rows[0].size == 1) out += rows[0]
            return out.map { q -> q.distinct().take(MAX_WORDS) }.filter { it.size > 1 || rows.size == 1 }.distinctBy { it.toSet() }.take(18)
        }
    }
}

package com.rosslibrary.data

import com.rosslibrary.catalog.Dewey
import com.rosslibrary.catalog.Words
import java.time.Instant
import java.time.ZoneId

/** I numeri della libreria. I desideri non contano. */
data class Stats(
    val total: Int,
    val read: Int,
    /** Da consultare: contano nel totale, non fra i libri da leggere né negli scaffali. */
    val reference: Int,
    /** Dal più vecchio al più recente, senza buchi. */
    val years: List<Pair<Int, Int>>,
    /** Letti di cui non si sa quando. */
    val undated: Int,
    val shelves: List<Shelf>,
    val authors: List<Pair<String, Int>>,
    val average: Double?,
) {
    val toRead: Int get() = total - read - reference

    /** [number] null: libri senza scaffale. */
    data class Shelf(val number: Int?, val read: Int, val total: Int)

    /** Lo scaffale da cui si è letto di più, e quello con molti libri che si apre meno. */
    val favourite: Shelf? get() = shelves.filter { it.number != null && it.read > 0 }.maxByOrNull { it.read }
    val neglected: Shelf? get() = shelves.filter { it.number != null && it.total >= 3 && it.read * 2 < it.total && it != favourite }.minByOrNull { it.read.toDouble() / it.total }

    companion object {
        private const val YEARS = 10

        fun of(all: List<Book>, thisYear: Int, zone: ZoneId = ZoneId.systemDefault()): Stats {
            val books = all.filter { !it.wished }
            val read = books.filter { it.read }
            val byYear = read.filter { it.readAt > 0 }.groupingBy { Instant.ofEpochMilli(it.readAt).atZone(zone).year }.eachCount()
            val years = byYear.keys.minOrNull()?.let { first -> (maxOf(first, thisYear - YEARS + 1)..thisYear).map { it to (byYear[it] ?: 0) } }.orEmpty()
            val rated = read.filter { it.rating > 0 }
            return Stats(
                total = books.size, read = read.size, reference = books.count { it.reference }, years = years, undated = read.count { it.readAt == 0L },
                shelves = books.filter { !it.reference }.groupBy { Dewey.classOf(it.dewey) }.map { (n, b) -> Shelf(n, b.count { it.read }, b.size) }.sortedWith(compareBy({ it.number == null }, { -it.total })),
                authors = books.filter { it.author.isNotBlank() }.groupBy { Words.fold(it.author) }.values.filter { it.size > 1 }
                    .sortedByDescending { it.size }.take(5).map { it.first().author to it.size },
                average = if (rated.isEmpty()) null else rated.sumOf { it.rating }.toDouble() / rated.size,
            )
        }
    }
}

package com.rosslibrary

import com.rosslibrary.data.AutoBackup
import com.rosslibrary.data.AutoBackup.Decision
import com.rosslibrary.data.Backup
import com.rosslibrary.data.Book
import com.rosslibrary.data.Library
import com.rosslibrary.data.Stats
import com.rosslibrary.find.Librarian
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingTest {
    private val day = 24 * 60 * 60 * 1000L
    private fun at(year: Int) = LocalDate.of(year, 6, 1).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun book(title: String, dewey: String = "853", year: Int? = null, read: Boolean = year != null, author: String = "") =
        Book(title = title, author = author, dewey = dewey, read = read, readAt = year?.let(::at) ?: 0)

    @Test fun weeklyBackup() {
        val now = 100 * day
        assertEquals(Decision.WRITE, AutoBackup.decide(false, now, 0, 10, 0))
        assertEquals(Decision.WAIT, AutoBackup.decide(false, now, now - 6 * day, 10, 10))
        assertEquals(Decision.WRITE, AutoBackup.decide(false, now, now - 7 * day, 10, 10))
        assertEquals(Decision.WRITE, AutoBackup.decide(true, now, now - day, 10, 10))
        assertEquals("orologio spostato indietro", Decision.WRITE, AutoBackup.decide(false, now, now + 30 * day, 10, 10))
    }

    @Test fun aGoodBackupIsNotReplacedByAnEmptyLibrary() {
        val now = 100 * day
        assertEquals(Decision.SHRUNK, AutoBackup.decide(false, now, day, 4, 10))
        assertEquals(Decision.WRITE, AutoBackup.decide(true, now, day, 4, 10))
        assertEquals(Decision.SHRUNK, AutoBackup.decide(true, now, day, 0, 10))
        assertEquals(Decision.WAIT, AutoBackup.decide(false, now, 0, 0, 0))
    }

    @Test fun statistics() {
        val s = Stats.of(
            listOf(
                book("a", year = 2024, author = "Umberto Eco").copy(rating = 5), book("b", year = 2026, author = "Umberto Eco").copy(rating = 4), book("c", year = 2026), book("d", read = true),
                book("e", "949"), book("f", "940"), book("g", "900"), book("h", ""), book("desiderio", "100").copy(wished = true),
            ),
            2026, ZoneOffset.UTC,
        )
        assertEquals(listOf(8, 4, 1), listOf(s.total, s.read, s.undated))
        assertEquals(listOf(2024 to 1, 2025 to 0, 2026 to 2), s.years)
        assertEquals(listOf(Stats.Shelf(8, 4, 4), Stats.Shelf(9, 0, 3), Stats.Shelf(null, 0, 1)), s.shelves)
        assertEquals(8 to 9, s.favourite?.number to s.neglected?.number)
        assertEquals(listOf("Umberto Eco" to 2), s.authors)
        assertEquals(4.5, s.average!!, 0.001)
        assertNull(Stats.of(emptyList(), 2026).average)
        assertEquals("solo gli ultimi dieci anni", 10, Stats.of(listOf(book("z", year = 1990)), 2026, ZoneOffset.UTC).years.size)
    }

    @Test fun booksJustAddedHaveNoReadingDate() {
        val b = Book(title = "Seta", author = "", addedAt = 10 * day)
        assertEquals(0, Library.finishedAt(b, 11 * day))
        assertEquals(20 * day, Library.finishedAt(b, 20 * day))
    }

    @Test fun loansAreSavedButNotTold() {
        val b = Book(title = "Seta", author = "Alessandro Baricco", addedAt = 1, read = true, readAt = 5, lentTo = "Annalisa", lentAt = 7)
        assertEquals(b, books(Backup.write(listOf(b))).single())
        val q = Librarian.question(listOf(b), "")
        assertTrue(q.contains("in prestito"))
        assertFalse(q.contains("Annalisa"))
    }

    private fun books(text: String) = Backup.read(text).map { it.book }
}

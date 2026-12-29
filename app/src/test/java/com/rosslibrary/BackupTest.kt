package com.rosslibrary

import com.rosslibrary.data.Backup
import com.rosslibrary.data.Book
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val eco = Book(
        id = 7, title = "Il nome della rosa", author = "Umberto Eco", publisher = "Bompiani", year = "1980", isbn = "9788845246340", bid = "IT\\ICCU\\X",
        dewey = "853.914", deweyLabel = "NARRATIVA", pending = false, coverFile = "7.jpg", read = true, addedAt = 123,
    )
    private val levi = Book(title = "Se questo è un uomo", author = "Primo Levi", addedAt = 5)

    @Test fun roundTripKeepsEverythingButTheCover() {
        val back = books(Backup.write(listOf(eco, levi)))
        // id nuovo e copertina da riscaricare
        assertEquals(listOf(eco.copy(id = 0, coverFile = null, pending = true), levi), back)
    }

    @Test fun restoringTwiceAddsNothing() {
        assertTrue(Backup.missing(books(Backup.write(listOf(eco, levi))), listOf(eco, levi)).isEmpty())
        assertEquals(listOf(levi), Backup.missing(listOf(eco, levi), listOf(eco)))
        assertEquals("un'altra edizione è un altro libro", 1, Backup.missing(listOf(eco.copy(isbn = null, year = "2020")), listOf(eco)).size)
    }

    @Test fun twoEqualCopiesAreBothRestored() = assertEquals(2, Backup.missing(listOf(levi, levi), emptyList()).size)

    @Test fun otherFilesAreRefused() {
        for (bad in listOf("", "ciao", "[]", "{}", """{"app":"Altro","format":1,"books":[]}""", """{"app":"RossLibrary","format":3,"books":[]}""", Backup.write(listOf(eco)).dropLast(20))) {
            assertTrue(bad, runCatching { books(bad) }.exceptionOrNull() is IOException)
        }
    }

    private fun books(text: String) = Backup.read(text).map { it.book }
}

package com.rosslibrary

import com.rosslibrary.data.Book
import com.rosslibrary.find.Librarian
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarianTest {
    private val wars = Book(title = "Le guerre jugoslave", author = "Jože Pirjevec", tags = "storia\njugoslavia\ncroazia")
    private val bridge = Book(title = "Il ponte sulla Drina", author = "Ivo Andrić", blurb = "Un romanzo sulla Bosnia, prima della Jugoslavia.")
    private val read = Book(title = "Maschere per un massacro", author = "Paolo Rumiz", tags = "jugoslavia", read = true)
    private val seta = Book(title = "Seta", author = "Alessandro Baricco", tags = "giappone")
    private val books = listOf(seta, bridge, read, wars)

    @Test fun ownUnreadBooksOnTheTopic() {
        assertEquals(listOf(wars, bridge), Librarian.own(books, "Vorrei un romanzo sulla Jugoslavia"))
        assertEquals(listOf(seta), Librarian.own(books, "qualcosa come Baricco"))
        assertEquals(emptyList<Book>(), Librarian.own(books, "un bel libro da leggere"))
        assertEquals(emptyList<Book>(), Librarian.own(books, ""))
    }

    @Test fun questionHasRequestAndCatalogue() {
        val q = Librarian.question(books, " Un romanzo sulla Jugoslavia ")
        assertTrue(q.contains("LA MIA RICHIESTA\nUn romanzo sulla Jugoslavia\n"))
        assertTrue(q.contains("DA LEGGERE (3)"))
        assertTrue(q.contains("- Le guerre jugoslave, Jože Pirjevec [storia, jugoslavia, croazia]"))
        assertTrue(q.substringAfter("GIÀ LETTI (1)").contains("Maschere per un massacro"))
        assertFalse("le quarte non si mandano", q.contains("Bosnia"))
        assertTrue(Librarian.question(books, "").contains("Non ho un'idea precisa"))
    }
}

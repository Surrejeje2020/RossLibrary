package com.rosslibrary

import com.rosslibrary.catalog.Reference
import com.rosslibrary.data.Backup
import com.rosslibrary.data.Book
import com.rosslibrary.data.Library
import com.rosslibrary.data.Stats
import com.rosslibrary.find.Librarian
import com.rosslibrary.ui.REFERENCE
import com.rosslibrary.ui.shelves
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferenceTest {
    private val zingarelli = Book(id = 1, title = "Lo Zingarelli: vocabolario della lingua italiana", author = "Nicola Zingarelli", dewey = "453", tags = "lingua", reference = true, pending = false)
    private val seta = Book(id = 2, title = "Seta", author = "Alessandro Baricco", dewey = "853.914", tags = "lingua", pending = false)
    private val rosa = Book(id = 3, title = "Il nome della rosa", author = "Umberto Eco", dewey = "853.914", read = true, pending = false)
    private val books = listOf(zingarelli, seta, rosa)

    @Test fun recognisesReferenceBooks() {
        assertTrue(Reference.looksLike("Il nuovo Zingarelli", "453", ""))
        assertTrue(Reference.looksLike("Grande atlante geografico", "", ""))
        assertTrue(Reference.looksLike("Caravaggio: catalogo della mostra", "759.5", ""))
        assertTrue(Reference.looksLike("Garzantina", "032", ""))
        assertTrue(Reference.looksLike("Il mondo dell'arte", "703", "ARTI. DIZIONARI, ENCICLOPEDIE"))
        assertFalse("un romanzo", Reference.looksLike("L'atlante delle nuvole", "823.914", ""))
        assertFalse(Reference.looksLike("La prima guerra mondiale", "940.3", "GUERRA MONDIALE, 1914-1918"))
        assertFalse(Reference.looksLike("Seta", "853.914", ""))
    }

    @Test fun suggestsOnlyBooksNotYetDecided() {
        val b = zingarelli.copy(reference = false)
        assertEquals(listOf(b), Library.suggestedReference(listOf(b, seta)))
        val decided = listOf(zingarelli, b.copy(referenceAsked = true), b.copy(read = true), b.copy(wished = true), b.copy(pending = true))
        assertEquals(emptyList<Book>(), Library.suggestedReference(decided))
    }

    @Test fun filters() {
        fun titles(filter: Int) = shelves(books, "", filter).flatMap { it.second }.map { it.id }
        assertEquals(listOf(1L, 2L, 3L), titles(0))
        assertEquals(listOf(2L), titles(1))
        assertEquals(listOf(3L), titles(2))
        assertEquals(listOf(1L), titles(REFERENCE))
    }

    @Test fun countedOnTheirOwn() {
        val s = Stats.of(books, 2026)
        assertEquals(listOf(3, 1, 1, 1), listOf(s.total, s.read, s.toRead, s.reference))
        assertEquals(listOf(Stats.Shelf(8, 1, 2)), s.shelves)
    }

    @Test fun theLibrarianDoesNotSuggestThem() {
        assertEquals(listOf(seta), Librarian.own(books, "lingua"))
        val q = Librarian.question(books, "")
        assertTrue(q.contains("DA LEGGERE (1)"))
        assertTrue(q.substringAfter("DA CONSULTARE, NON DA LEGGERE (1)").contains("Zingarelli"))
        assertFalse(Librarian.question(listOf(seta), "").contains("DA CONSULTARE"))
    }

    @Test fun savedInTheBackup() {
        val back = Backup.read(Backup.write(listOf(zingarelli.copy(referenceAsked = true), seta))).map { it.book }
        assertEquals(listOf(true to true, false to false), back.map { it.reference to it.referenceAsked })
    }
}

package com.rosslibrary

import com.rosslibrary.data.Book
import com.rosslibrary.find.Finder
import com.rosslibrary.find.Format
import com.rosslibrary.ui.shelves
import org.junit.Assert.assertEquals
import org.junit.Test

class ShelvesTest {
    private val books = listOf(
        Book(title = "Il signore degli anelli", author = "J.R.R. Tolkien"),
        Book(title = "Il nome della rosa", author = "Umberto Eco", dewey = "853.914", read = true),
        Book(title = "Le città invisibili", author = "Italo Calvino", dewey = "853.914"),
        Book(title = "Il riposo della polpetta", author = "Massimo Montanari", dewey = "394.1209"),
    )

    @Test fun deweyOrderThenAuthor() {
        val s = shelves(books, "", 0)
        assertEquals(listOf(3, 8, null), s.map { it.first })
        assertEquals(listOf("Le città invisibili", "Il nome della rosa"), s[1].second.map { it.title })
    }

    @Test fun searchIgnoresAccentsAndFilterKeepsRead() {
        assertEquals("Le città invisibili", shelves(books, "citta calvino", 0).single().second.single().title)
        assertEquals("Il nome della rosa", shelves(books, "", 2).single().second.single().title)
    }

    @Test fun linksAreEncoded() {
        assertEquals("https://www.kobo.com/it/it/search?query=se%20questo%20%C3%A8", Finder.places("se questo è", Format.EBOOK).last().url)
    }
}

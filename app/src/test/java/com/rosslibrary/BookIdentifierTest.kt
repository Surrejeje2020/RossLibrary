package com.rosslibrary

import com.rosslibrary.catalog.Catalog
import com.rosslibrary.catalog.CatalogDetail
import com.rosslibrary.catalog.CatalogRecord
import com.rosslibrary.catalog.Words
import com.rosslibrary.photo.BookIdentifier
import com.rosslibrary.photo.PhotoText
import com.rosslibrary.photo.TextLine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookIdentifierTest {
    /** Come SBN: ogni parola cercata deve esserci nella scheda. */
    private class FakeCatalog(private val records: List<CatalogRecord>) : Catalog {
        override suspend fun byIsbn(isbn: String) = records.filter { it.isbn == isbn }
        override suspend fun byText(text: String, rows: Int) =
            records.filter { r -> Words.tokens(text).all { it in Words.tokens("${r.title} ${r.author}") } }.take(rows)
        override suspend fun detail(bid: String) = CatalogDetail(emptyList(), "")
    }

    private var n = 0
    private fun rec(title: String, author: String, publisher: String = "", isbn: String? = null) = CatalogRecord("IT${n++}", title, author, publisher, "2000", isbn)
    private val catalog = FakeCatalog(
        listOf(
            rec("Le città invisibili", "Italo Calvino", "Einaudi"),
            rec("Le città invisibili", "Italo Calvino", "Mondadori"),
            rec("Le città invisibili", "Antonietta Pistone"),
            rec("Italo Calvino", "Mario Rossi"),
            rec("Calvino", "Italo Calvino"),
            rec("Se questo è un uomo", "Primo Levi", "Einaudi"),
            rec("Il nome della rosa", "Umberto Eco", "Bompiani"),
            rec("1984", "George Orwell", "Mondadori"),
            rec("Frammenti di un discorso amoroso", "Roland Barthes", "Einaudi", "9788806219451"),
        ),
    )

    private suspend fun identify(vararg lines: TextLine, codes: List<String> = emptyList()) = BookIdentifier(catalog).identify(PhotoText(lines.toList(), codes))

    /** Riga orizzontale alta [size] alla quota [y]. */
    private fun h(text: String, y: Int, size: Int) = TextLine(text, 100, y, 900, y + size)

    /** Scritta di lato su un dorso largo 50 alla posizione [x]. */
    private fun v(text: String, x: Int, top: Int = 100, size: Int = 50) = TextLine(text, x, top, x + size, top + 600, vertical = true)

    @Test fun frontCover() = runTest {
        val f = identify(h("Italo Calvino", 100, 50), h("Le città", 200, 80), h("invisibili", 300, 80), h("OSCAR MONDADORI", 900, 30)).single()
        assertEquals("Le città invisibili" to "Mondadori", f.record!!.title to f.record.publisher)
        assertTrue(f.sure)
    }

    @Test fun editionIsNotGuessed() = runTest {
        val r = identify(h("George Orwell", 100, 50), h("1984", 200, 80)).single().record!!
        assertEquals(listOf("1984", "", "", null), listOf(r.title, r.publisher, r.year, r.isbn))
    }

    @Test fun oneMisreadWord() = runTest {
        val f = identify(h("ITALO CALVIN0", 100, 50), h("LE CITTÀ INVISIBILI", 200, 80)).single()
        assertEquals("Italo Calvino", f.record!!.author)
        assertTrue(f.sure)
    }

    @Test fun spinesFromLeftToRight() = runTest {
        val f = identify(v("Umberto Eco", 300), v("Il nome della rosa", 302, 800), v("LEVI SE QUESTO È UN UOMO", 100), v("1984 GEORGE ORWELL", 200))
        assertEquals(listOf("Se questo è un uomo", "1984", "Il nome della rosa"), f.map { it.record?.title })
        assertTrue(f.all { it.sure })
    }

    @Test fun titleOnTwoLinesOfTheSameSpine() = runTest {
        val f = identify(v("PRIMO LEVI SE", 100, size = 30), v("QUESTO È UN UOMO", 140, size = 30))
        assertEquals(listOf("Se questo è un uomo"), f.map { it.record?.title })
    }

    @Test fun stackOfBooks() = runTest {
        val f = identify(h("Umberto Eco Il nome della rosa", 100, 40), h("Orwell 1984", 200, 40), h("Primo Levi Se questo è un uomo", 300, 40))
        assertEquals(setOf("Il nome della rosa", "1984", "Se questo è un uomo"), f.map { it.record?.title }.toSet())
    }

    @Test fun stackKeepsEachPublisherWithItsBook() = runTest {
        val f = identify(h("PRIMO LEVI SE QUESTO È UN UOMO EINAUDI", 100, 40), h("Italo Calvino Le città invisibili MONDADORI", 200, 40))
        assertEquals("Mondadori", f.single { it.record!!.author == "Italo Calvino" }.record!!.publisher)
    }

    @Test fun barcodeIgnoresTheBlurb() = runTest {
        val f = identify(h("Un libro come Le città invisibili di Italo Calvino", 100, 30), codes = listOf("9788806219451")).single()
        assertEquals("Roland Barthes", f.record!!.author)
    }

    @Test fun unknownBookIsShownNotInvented() = runTest {
        val f = identify(v("RICETTARIO DELLA NONNA", 100), v("Umberto Eco Il nome della rosa", 200))
        assertNull(f[0].record)
        assertEquals("RICETTARIO DELLA NONNA", f[0].seenText)
        assertEquals("Il nome della rosa", f[1].record!!.title)
    }

    @Test fun titleWithoutAuthorIsNotSure() = runTest {
        val f = identify(h("Le città invisibili", 100, 50)).single()
        assertFalse(f.sure)
    }

    @Test fun unknownIsbnCanBeCompletedByHand() = runTest {
        assertEquals("9788845292613", identify(codes = listOf("9788845292613")).single().isbn)
    }

    @Test fun emptyPhoto() = runTest { assertTrue(identify().isEmpty()) }
}

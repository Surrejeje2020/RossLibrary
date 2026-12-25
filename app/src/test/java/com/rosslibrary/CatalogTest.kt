package com.rosslibrary

import com.rosslibrary.catalog.Dewey
import com.rosslibrary.catalog.Http
import com.rosslibrary.catalog.Isbn
import com.rosslibrary.catalog.SbnCatalog
import com.rosslibrary.catalog.SbnText
import com.rosslibrary.catalog.Words
import java.io.IOException
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CatalogTest {
    @Test fun isbn() {
        assertEquals("9788806219451", Isbn.normalize("978-88-06-21945-1"))
        assertEquals("9788806174316", Isbn.normalize("88-06-17431-2"))
        assertNull("cifra di controllo sbagliata", Isbn.normalize("9788806219452"))
        assertNull("EAN di un prodotto che non è un libro", Isbn.normalize("8001120000002"))
        assertEquals(listOf("9788806219451"), Isbn.findIn("ISBN 978-88-06-21945-1  € 12,00"))
        assertEquals("senza la scritta ISBN dieci cifre possono essere un telefono", emptyList<String>(), Isbn.findIn("Tel. 8806174312"))
    }

    @Test fun deweyFieldWithSeveralCodes() {
        val d = Dewey.parse("853.914 (19.) NARRATIVA ITALIANA. 1945-853.92 (22.) NARRATIVA ITALIANA. 2000-")
        assertEquals(listOf("853.914" to 19, "853.92" to 22), d.map { it.code to it.edition })
        assertEquals(listOf("853.91"), Dewey.parse("853.91 (18.)").map { it.code })
        assertEquals(emptyList<Dewey>(), Dewey.parse(null))
    }

    @Test fun mostUsedDeweyWins() {
        val a = listOf(Dewey("823.914", 19))
        val b = listOf(Dewey("823.912", 21))
        assertEquals("823.914", Dewey.choose(listOf(a, b, a, emptyList()))?.code)
        assertEquals("a parità vince l'edizione più recente", "823.912", Dewey.choose(listOf(a, b))?.code)
        assertNull(Dewey.choose(listOf(emptyList())))
    }

    @Test fun recordTexts() {
        assertEquals(SbnText.Title("Maschere per un massacro", "Paolo Rumiz"), SbnText.title("Maschere per un massacro /Paolo Rumiz"))
        assertEquals("L'isola di Arturo", SbnText.title("L' isola di Arturo / Elsa Morante").title)
        assertEquals(SbnText.Title("Il nome della rosa", "Umberto Eco"), SbnText.title("il nome della rosa / di Umberto Eco ; a cura di Tizio"))
        assertEquals("Primo Levi", SbnText.author("Levi, Primo <1919-1987>"))
        assertEquals("Einaudi" to "1972", SbnText.publication("Torino : Einaudi, c1972, stampa 1973"))
        assertEquals("Intra" to "2022", SbnText.publication("[Pesaro] : Intra, ©2022"))
    }

    @Test fun readingMistakes() {
        assertTrue(Words.similar("ca1vino", "calvino"))
        assertFalse(Words.similar("roma", "rosa"))
        assertFalse(Words.similar("1984", "1985"))
    }

    @Test fun sbnAnswer() = runTest {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(MockResponse(body = """{"numFound":1,"briefRecords":[{"codiceIdentificativo":"IT\\ICCU\\PUG\\0017156","isbn":"978-88-06-21945-1",
                "autorePrincipale":"Barthes, Roland","titolo":"Frammenti di un discorso amoroso / Roland Barthes ; traduzione di Renzo Guidieri",
                "pubblicazione":"Torino : Einaudi, 2023","livello":"Monografia","tipo":"Testo a stampa","note":[]}]}"""))
            server.enqueue(MockResponse(body = "<html>manutenzione</html>"))
            val sbn = SbnCatalog(Http(), server.url("/"))
            val r = sbn.byIsbn("9788806219451").single()
            assertEquals("/search.json?isbn=9788806219451&rows=5", server.takeRequest().target)
            assertEquals(listOf("Frammenti di un discorso amoroso", "Roland Barthes", "Einaudi", "2023", "9788806219451"), listOf(r.title, r.author, r.publisher, r.year, r.isbn))
            try {
                sbn.byText("x")
                fail("una pagina che non è JSON deve essere un errore di rete")
            } catch (_: IOException) {
            }
        }
    }
}

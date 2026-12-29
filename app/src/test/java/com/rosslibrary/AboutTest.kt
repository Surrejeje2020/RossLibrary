package com.rosslibrary

import com.rosslibrary.catalog.AboutFinder
import com.rosslibrary.catalog.Http
import com.rosslibrary.catalog.OpenLibrary
import com.rosslibrary.catalog.Tags
import com.rosslibrary.data.Backup
import com.rosslibrary.data.Book
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class AboutTest {
    @Test fun shelfKeywords() {
        assertEquals(listOf("narrativa francese"), Tags.fromShelf("843.914", "NARRATIVA FRANCESE, 1945-1999"))
        assertEquals(listOf("teatro", "letteratura francese"), Tags.fromShelf("842.8", ""))
        assertEquals(
            listOf("storia", "jugoslavia", "croazia", "slovenia", "bosnia-erzegovina"),
            Tags.merge(Tags.fromShelf("949.7", "STORIA. IUGOSLAVIA, CROAZIA, SLOVENIA, BOSNIA-ERZEGOVINA, MACEDONIA")),
        )
        assertEquals("i nomi inglesi degli scaffali non sono parole chiave", emptyList<String>(), Tags.fromShelf("641.815", "Cooking, home, family"))
        assertEquals(emptyList<String>(), Tags.fromShelf("", ""))
    }

    @Test fun namesInTheText() {
        val text = "Il despotico patriarca Esteban Trueba costruisce un impero. In Cile, Trueba teme l'Europa. Questo libro di Allende conquista Alba."
        assertEquals(setOf("Esteban Trueba", "Cile", "Europa", "Alba"), Tags.names(text, setOf("allende")).toSet())
    }

    @Test fun keywordsFromEverySource() {
        val t = Tags.of(
            "949.7", "STORIA. IUGOSLAVIA", listOf("Storia", "Libri", "Saggistica"), listOf("Yugoslav War, 1991-1995", "Croatia", "Open_syllabus_project"),
            "La dissoluzione di uno Stato: con Tito finisce la convivenza, e la convivenza non torna.", "Le guerre", "Joze Pirjevec",
        )
        assertEquals(listOf("storia", "jugoslavia", "guerre jugoslave", "croazia", "stato", "tito", "convivenza"), t)
        assertEquals(listOf("guerra fredda", "balcani"), Tags.parse("#Guerra fredda, balcani,, #Balcani "))
    }

    private fun server(apple: MockResponse) = MockWebServer().apply {
        dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = when (request.url.encodedPath) {
                "/search" -> apple
                "/search.json" -> MockResponse(body = """{"docs":[{"key":"/works/OL1W","title":"La casa","author_name":["Isabel Allende"],"subject":["Family"],"place":["Chile"]}]}""")
                "/works/OL1W.json" -> MockResponse(body = """{"description":{"type":"/type/text","value":"Primera *novela*"}}""")
                else -> MockResponse(code = 404)
            }
        }
        start()
    }

    private fun find(apple: MockResponse) = runBlocking {
        server(apple).use { s -> AboutFinder(Http(), OpenLibrary(Http(), s.url("/")), s.url("/")).find("La casa degli spiriti", "Isabel Allende", "863.64", "") }
    }

    @Test fun italianTextOfTheRightBook() {
        val a = find(
            MockResponse(
                body = """{"results":[
                {"trackName":"La casa degli spiriti di Isabel Allende (Analisi)","artistName":"Natalia Torres","description":"Guida alla lettura del libro"},
                {"trackName":"La casa degli spiriti (cofanetto)","artistName":"Isabel Allende","description":"Tre storie della autrice per il lettore"},
                {"trackName":"La casa degli spiriti","artistName":"Isabel Allende","description":"<b>Una saga</b><br />della famiglia &amp; del Cile","genres":["Narrativa e letteratura","Libri"]}]}""",
            ),
        )
        assertEquals("Una saga\ndella famiglia & del Cile", a.blurb)
        assertEquals("Apple Books", a.source)
        assertEquals(listOf("narrativa spagnola", "cile", "famiglia"), a.tags)
        assertTrue(a.complete)
    }

    @Test fun withoutAppleTheBookStaysPending() {
        val a = find(MockResponse(code = 403))
        assertFalse(a.complete)
        assertEquals("Primera novela" to "Open Library", a.blurb to a.source)
        assertEquals(listOf("narrativa spagnola", "cile", "famiglia"), a.tags)
    }

    @Test fun backupKeepsTextAndKeywords() {
        val b = Book(title = "Seta", author = "Alessandro Baricco", addedAt = 1, blurb = "Un viaggio", blurbSource = "Apple Books", tags = "giappone\nseta", aboutPending = false)
        assertEquals(b, books(Backup.write(listOf(b))).single())
        val old = """{"app":"RossLibrary","format":1,"books":[{"title":"Seta","author":"Alessandro Baricco"}]}"""
        assertTrue("una copia della 0.2.0 si legge ancora", books(old).single().aboutPending)
    }

    @Test fun anotherBookLosesTheOldText() {
        val b = Book(title = "Seta", author = "Alessandro Baricco", blurb = "Un viaggio", tags = "giappone", aboutPending = false)
        assertEquals("Un viaggio", b.renamed("Seta : romanzo", "A. Baricco").copy().blurb)
        assertEquals("" to true, b.renamed("Oceano mare", "Alessandro Baricco").let { it.blurb to it.aboutPending })
    }

    @Test fun live() = runBlocking {
        assumeTrue(System.getenv("LIVE") == "1")
        val http = Http()
        val f = AboutFinder(http, OpenLibrary(http))
        for ((t, a, d) in listOf(
            Triple("La casa degli spiriti", "Isabel Allende", "863.64|"), Triple("La lentezza", "Milan Kundera", "843.914|NARRATIVA FRANCESE, 1945-1999"),
            Triple("Cirano de Bergerac", "Edmond Rostand", "842.8|"), Triple("L'oggetto sublime dell'ideologia", "Slavoj Žižek", "140|"),
            Triple("Seta", "Alessandro Baricco", "853.914|"), Triple("Agostino", "Alberto Moravia", "853.914|"), Triple("Promessi sposi", "Alessandro Manzoni", "853.7|"),
            Triple("Le guerre jugoslave: 1991-1999", "Jože Pirjevec", "949.7|STORIA. IUGOSLAVIA, CROAZIA, SLOVENIA, BOSNIA-ERZEGOVINA, MACEDONIA"),
        )) {
            val r = f.find(t, a, d.substringBefore("|"), d.substringAfter("|"))
            println("LIVE $t | ${r.source} ${r.complete} | ${r.tags} | ${r.blurb.take(110).replace("\n", " ")}")
            delay(3500)
        }
    }

    private fun books(text: String) = Backup.read(text).map { it.book }
}

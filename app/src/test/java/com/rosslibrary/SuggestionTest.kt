package com.rosslibrary

import com.rosslibrary.catalog.Catalog
import com.rosslibrary.catalog.CatalogDetail
import com.rosslibrary.catalog.CatalogRecord
import com.rosslibrary.catalog.Classifier
import com.rosslibrary.catalog.Dewey
import com.rosslibrary.catalog.Http
import com.rosslibrary.catalog.OpenLibrary
import com.rosslibrary.catalog.SbnCatalog
import com.rosslibrary.catalog.Shelves
import com.rosslibrary.catalog.Words
import com.rosslibrary.photo.BookIdentifier.Companion.workKey
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class SuggestionTest {
    /** Come il catalogo vero: trova solo i libri che contengono tutte le parole. */
    private class Fake(val books: List<Pair<CatalogRecord, String>>) : Catalog {
        override suspend fun byIsbn(isbn: String) = emptyList<CatalogRecord>()
        override suspend fun byText(text: String, rows: Int) =
            books.map { it.first }.filter { r -> Words.tokens(text).all { it in Words.tokens("${r.title} ${r.author}") } }.take(rows)
        override suspend fun detail(bid: String): CatalogDetail {
            val field = books.first { it.first.bid == bid }.second
            if (field == "error") throw IOException("no")
            return CatalogDetail(Dewey.parse(field), "")
        }
    }

    private fun book(id: String, title: String, author: String, dewey: String) = CatalogRecord(id, title, author) to dewey

    private val catalog = Fake(
        listOf(
            book("1", "Il pane di casa", "Anna Rossi", ""),
            book("2", "Dolci di casa", "Anna Rossi", "641.86 (22.) DOLCI"),
            book("3", "Torte salate", "Anna Rossi", "641.8 (22.) PIATTI"),
            book("4", "Biscotti", "Anna Rossi", "641.86 (22.) DOLCI"),
            book("5", "Il pane nella storia", "Carlo Bianchi", "394.12 (21.) CIBO"),
            book("6", "Pane e guerra", "Dino Verdi", "error"),
        ),
    )
    /** Una porta chiusa: Open Library che non risponde. I test normali non usano la rete. */
    private val classifier = Classifier(catalog, OpenLibrary(Http(), "http://127.0.0.1:1/".toHttpUrl()))

    @Test fun authorsOtherBooksMostUsedFirst() = runTest {
        val s = classifier.sameAuthor("Il pane di casa", "Anna Rossi")
        assertEquals(listOf("641.86" to 2, "641.8" to 1), s.map { it.dewey.code to it.books })
        assertEquals("Dolci di casa", s[0].example.title)
    }

    @Test fun similarTitlesWithFewerAndFewerWords() = runTest {
        val s = classifier.similar("Il pane fatto bene", workKey("Il pane fatto bene", "Anna Rossi"))
        assertEquals("una scheda che non risponde non ferma le altre", listOf("394.12"), s.map { it.dewey.code })
    }

    @Test fun noAuthorNoSuggestions() = runTest { assertTrue(classifier.sameAuthor("Titolo", "").isEmpty()) }

    @Test fun codesFromOpenLibraryGetAShelfName() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(MockResponse(body = """{"docs":[{"key":"/works/1","title":"Il pane di casa","author_name":["Anna Rossi"],"ddc":["641.815"]}]}"""))
            val s = Classifier(catalog, OpenLibrary(Http(), server.url("/"))).sameBook("Il pane di casa", "Anna Rossi")
            assertEquals(listOf(Dewey("641.815", 0, "Cooking, home, family")), s.map { it.dewey })
        }
    }

    @Test fun namesakesAreNotTheAuthor() {
        assertTrue(Words.sameAuthor("J.K. Rowling", "Joanne Rowling"))
        assertTrue(Words.sameAuthor("Slavoj Zizek", "Slavoj Žižek"))
        assertFalse(Words.sameAuthor("Massimo Montanari", "Giovanni Montanari"))
        assertFalse(Words.sameAuthor("Isabel Allende", ""))
    }

    /** "La lentezza" di Kundera ha il codice solo dalla diciottesima edizione in poi. */
    @Test fun aCodeInALateEditionIsFound() = runTest {
        val editions = List(25) { book("e$it", "La lentezza", "Milan Kundera", if (it == 1) "891.8 (20.)" else if (it >= 18) "843.914 (21.) NARRATIVA FRANCESE" else "") }
        MockWebServer().use { server ->
            server.start()
            repeat(3) { server.enqueue(MockResponse(code = 404)) }
            val c = Classifier(Fake(editions), OpenLibrary(Http(), server.url("/")))
            assertEquals("843.914", c.classify("La lentezza", "Milan Kundera", null, null).dewey?.code)
        }
    }

    @Test fun everyShelfIsAValidCodeInItsClass() {
        for (h in 0..9) {
            val shelves = Shelves.of(h)
            assertTrue(shelves.size >= 9)
            shelves.forEach { assertEquals(h, Dewey.classOf(it.code)); assertTrue(it.label.isNotEmpty()) }
        }
        assertEquals("Italian literature", Shelves.name("853.914"))
        assertEquals("Journalism, publishing", Shelves.name("070.4"))
        assertEquals("Cinema, games, sport", Shelves.name("796.5"))
        assertEquals("", Shelves.name("040"))
    }

    /** Sul catalogo vero, con libri che da soli restano senza codice. */
    @Test fun live() = runBlocking {
        assumeTrue(System.getenv("LIVE") == "1")
        val http = Http()
        val c = Classifier(SbnCatalog(http), OpenLibrary(http))
        for ((t, a) in listOf("La casa degli spiriti" to "Isabel Allende", "La lentezza" to "Milan Kundera", "Cirano de Bergerac" to "Edmond Rostand", "Il signore degli anelli" to "J.R.R. Tolkien", "Norwegian wood" to "Haruki Murakami", "Harry Potter e la pietra filosofale" to "J.K. Rowling", "Il riposo della polpetta: e altre storie intorno al cibo" to "Massimo Montanari")) {
            println("LIVE auto $t ${c.classify(t, a, null, null).dewey}")
            val start = System.currentTimeMillis()
            val groups = listOf(c.sameBook(t, a), c.sameAuthor(t, a), c.similar(t, workKey(t, a)))
            println("LIVE $t ${System.currentTimeMillis() - start} ms")
            groups.forEachIndexed { i, g -> println("LIVE  $i " + g.take(5).joinToString { "${it.dewey.code} ${it.dewey.label} x${it.books} <${it.example.title}>" }) }
            assertTrue(t, groups.any { it.isNotEmpty() })
        }
        println("LIVE subject " + c.similar("storia medioevo").take(6).joinToString { "${it.dewey.code} ${it.dewey.label} <${it.example.title}>" })
    }
}

package com.rosslibrary

import com.rosslibrary.catalog.Classifier
import com.rosslibrary.catalog.Http
import com.rosslibrary.catalog.OpenLibrary
import com.rosslibrary.catalog.SbnCatalog
import com.rosslibrary.photo.BookIdentifier
import com.rosslibrary.photo.PhotoText
import com.rosslibrary.photo.TextLine
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Sul catalogo vero, che è senza documentazione e può cambiare. Si avvia con LIVE=1. */
class LiveCatalogTest {
    private val http = Http()
    private val sbn = SbnCatalog(http)

    @Test fun spines() = runBlocking {
        assumeTrue(System.getenv("LIVE") == "1")
        val spines = listOf(
            "UMBERTO ECO IL NOME DELLA ROSA BOMPIANI" to "Eco", "Italo Calvino Le città invisibili OSCAR MONDADORI" to "Calvino",
            "PRIMO LEVI SE QUESTO È UN UOMO EINAUDI" to "Levi", "George Orwell 1984" to "Orwell", "Stefan Zweig Il mondo di ieri" to "Zweig",
            "J.R.R. TOLKIEN IL SIGNORE DEGLI ANELLI BOMPIANI" to "Tolkien", "Elena Ferrante L'amica geniale edizioni e/o" to "Ferrante",
            "J.K. ROWLING HARRY POTTER E LA PIETRA FILOSOFALE SALANI" to "Rowling", "Massimo Montanari Il riposo della polpetta Laterza" to "Montanari",
            "ALICE MILLER Il bambino inascoltato" to "Miller", "Pirandello Il fu Mattia Pascal" to "Pirandello", "HARUKI MURAKAMI NORWEGIAN WOOD EINAUDI" to "Murakami",
        )
        val lines = spines.mapIndexed { i, (t, _) -> TextLine(t, i * 60, 0, i * 60 + 50, 900, vertical = true) }
        val start = System.currentTimeMillis()
        val found = BookIdentifier(sbn).identify(PhotoText(lines))
        println("LIVE identify ${System.currentTimeMillis() - start} ms")
        val classifier = Classifier(sbn, OpenLibrary(http))
        found.map { f ->
            async {
                val r = f.record
                val c = r?.let { classifier.classify(it.title, it.author, it.isbn, it.bid) }
                println("LIVE ${f.sure} | ${r?.title} | ${r?.author} | ${r?.publisher} ${r?.year} | ${r?.isbn} | ${c?.dewey} | cover ${c?.cover?.size} <- ${f.seenText}")
            }
        }.awaitAll()
        assertEquals(spines.map { it.second }, found.map { it.record?.author?.substringAfterLast(' ') })
    }
}

package com.rosslibrary

import com.rosslibrary.catalog.Http
import com.rosslibrary.catalog.SbnCatalog
import com.rosslibrary.data.Backup
import com.rosslibrary.data.Book
import com.rosslibrary.find.Librarian
import com.rosslibrary.find.Wishes
import com.rosslibrary.find.Wishes.Line
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class WishesTest {
    private val wish = Book(id = 4, title = "Il ponte sulla Drina", author = "Ivo Andrić", wished = true, notes = "da Anna", tags = "bosnia", dewey = "891.8", coverFile = "4.jpg", aboutPending = false)

    @Test fun readsTheListInAnAnswer() {
        val answer = """
            Ecco i miei consigli. **Il ponte sulla Drina** è perfetto.
            | Titolo | Autore |
            Titolo | Autore
            - **Il ponte sulla Drina** | Ivo Andrić
            2. "Maschere per un massacro" | Paolo Rumiz
            `1984 | George Orwell`
            Il ponte sulla Drina | Andrić
        """.trimIndent()
        assertEquals(
            listOf(Line("Il ponte sulla Drina", "Ivo Andrić"), Line("Maschere per un massacro", "Paolo Rumiz"), Line("1984", "George Orwell")),
            Wishes.parse(answer),
        )
        assertEquals(emptyList<Line>(), Wishes.parse("Solo parole, nessun elenco."))
        assertEquals("la domanda copiata non è una risposta", emptyList<Line>(), Wishes.parse(Librarian.question(listOf(wish), "Balcani")))
    }

    @Test fun boughtBookTakesThePlaceOfTheWish() {
        val new = Book(title = "Il ponte sulla Drina : romanzo", author = "Ivo Andric", publisher = "Mondadori")
        val c = Wishes.merge(listOf(wish), listOf(new, new.copy(publisher = "Oscar")))
        val moved = c.update.single()
        assertEquals(listOf(4L, "da Anna", "bosnia", "891.8", "4.jpg", "Mondadori", false), listOf(moved.id, moved.notes, moved.tags, moved.dewey, moved.coverFile, moved.publisher, moved.wished))
        assertEquals("la seconda copia è un libro in più", 1, c.insert.size)
    }

    @Test fun wishesAreNotRepeated() {
        val again = wish.copy(id = 0)
        assertEquals(0, Wishes.merge(listOf(wish), listOf(again)).insert.size)
        assertEquals(0, Wishes.merge(listOf(wish.copy(wished = false)), listOf(again)).insert.size)
        assertEquals(1, Wishes.merge(emptyList(), listOf(again, again)).insert.size)
    }

    @Test fun backupKeepsWishesRatingsAndNotes() {
        val read = Book(title = "Seta", author = "Alessandro Baricco", read = true, rating = 4, notes = "riga\ndue", addedAt = 1)
        val back = books(Backup.write(listOf(wish, read)))
        assertTrue(back[0].wished)
        assertEquals(read, back[1])
        assertEquals("un desiderio già comprato non torna", listOf(read), Backup.missing(back, listOf(wish.copy(wished = false))))
        assertEquals(1, Backup.missing(listOf(wish.copy(wished = false)), listOf(wish)).size)
        assertFalse(books("""{"app":"RossLibrary","format":1,"books":[{"title":"Seta"}]}""").single().wished)
    }

    @Test fun questionStartsFromChosenBooks() {
        val rumiz = Book(id = 1, title = "Maschere per un massacro", author = "Paolo Rumiz", tags = "jugoslavia\nguerra", read = true, rating = 5, notes = "Il più\nbello")
        val wars = Book(id = 2, title = "Le guerre jugoslave", author = "Jože Pirjevec", tags = "jugoslavia")
        val seta = Book(id = 3, title = "Seta", author = "Alessandro Baricco", tags = "giappone")
        val all = listOf(rumiz, wars, seta, wish)
        assertEquals(listOf(wars), Librarian.own(all, "", listOf(rumiz)))
        val q = Librarian.question(all, "", listOf(rumiz))
        assertTrue(q.contains("quanto i libri da cui parto"))
        assertTrue(q.contains("PARTI DA QUESTI LIBRI\n- Maschere per un massacro, Paolo Rumiz [jugoslavia, guerra], voto 5/5, note: Il più bello\n"))
        assertTrue(q.contains("DA LEGGERE (2)"))
        assertTrue(q.substringAfter("NON ANCORA MIEI (1)").contains("Il ponte sulla Drina"))
    }

    @Test fun live() = runBlocking {
        assumeTrue(System.getenv("LIVE") == "1")
        val c = SbnCatalog(Http())
        for (l in listOf(
            Line("Il ponte sulla Drina", "Ivo Andrić"), Line("Maschere per un massacro", "Paolo Rumiz"), Line("Venuto al mondo", "Margaret Mazzantini"),
            Line("Come il soldato ripara il grammofono", "Saša Stanišić"), Line("1984", "George Orwell"), Line("L'arte della fuga impossibile", "Mario Inesistente"),
            Line("Café Europa", "Slavenka Drakulić"), Line("Le Marlboro di Sarajevo", "Miljenko Jergović"),
        )) println("LIVE ${l.title} -> ${Wishes.find(c, l)}")
    }

    private fun books(text: String) = Backup.read(text).map { it.book }
}

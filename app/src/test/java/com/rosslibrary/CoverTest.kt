package com.rosslibrary

import com.rosslibrary.catalog.AboutFinder
import com.rosslibrary.catalog.Http
import com.rosslibrary.catalog.OpenLibrary
import com.rosslibrary.data.Backup
import com.rosslibrary.data.Book
import com.rosslibrary.data.CoverSearch
import com.rosslibrary.find.Wishes
import com.rosslibrary.photo.Crop
import com.rosslibrary.photo.Crop.Grip
import java.io.IOException
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverTest {
    private val seta = Book(title = "Seta: romanzo", author = "Alessandro Baricco", addedAt = 1)

    @Test fun cropStaysInsideThePicture() {
        assertEquals(Crop(0f, 0f, 0.9f, 0.9f), Crop(0.1f, 0.1f, 0.9f, 0.9f).drag(Grip.TOP_LEFT, -5f, -5f))
        val small = Crop(0.1f, 0.1f, 0.9f, 0.9f).drag(Grip.BOTTOM_RIGHT, -5f, -5f)
        assertEquals(0.2f, small.right, 0.001f)
        assertEquals(0.2f, small.bottom, 0.001f)
        val moved = Crop(0.2f, 0.2f, 0.6f, 0.6f).drag(Grip.WHOLE, 1f, -1f)
        assertEquals(1f, moved.right, 0.001f)
        assertEquals(0.4f, moved.right - moved.left, 0.001f)
        assertEquals(0f, moved.top, 0.001f)
    }

    private fun artwork(answer: MockResponse) = runBlocking {
        MockWebServer().use { s ->
            s.enqueue(answer)
            s.start()
            AboutFinder(Http(), OpenLibrary(Http(), s.url("/")), s.url("/")).artwork(seta.title, seta.author)
        }
    }

    @Test fun coverFromAppleBooks() {
        val item = """{"trackName":"Seta","artistName":"Alessandro Baricco","description":"Il libro che parla di un viaggio","artworkUrl100":"https://a.example/x.jpg/100x100bb.jpg"}"""
        assertEquals("https://a.example/x.jpg/600x600bb.jpg", artwork(MockResponse(body = """{"results":[$item]}""")))
        assertEquals("un altro libro non va bene", "", artwork(MockResponse(body = """{"results":[${item.replace("Alessandro Baricco", "Mario Rossi")}]}""")))
        assertTrue(runCatching { artwork(MockResponse(code = 403)) }.exceptionOrNull() is IOException)
    }

    @Test fun ownCoversAreInTheBackup() {
        val image = byteArrayOf(1, 2, -3)
        val text = Backup.write(listOf(seta, seta.copy(title = "Oceano mare"))) { if (it == seta) image else null }
        val (first, second) = Backup.read(text)
        assertArrayEquals(image, first.cover)
        assertNull(second.cover)
        val broken = Backup.read("""{"app":"RossLibrary","format":2,"books":[{"title":"Seta","cover":"%%"}]}""").single()
        assertEquals("Seta" to null, broken.book.title to broken.cover)
    }

    @Test fun aBoughtWishKeepsItsCover() {
        val wish = seta.copy(id = 7, wished = true, coverFile = "mia.jpg", ownCover = true)
        val b = Wishes.merge(listOf(wish), listOf(seta)).update.single()
        assertEquals("mia.jpg" to true, b.coverFile to b.ownCover)
    }

    @Test fun onlineSearch() {
        assertEquals("Seta Alessandro Baricco libro copertina", CoverSearch.query(seta))
        assertTrue(CoverSearch.isRecent(1_000_000, 1_060_000))
        assertFalse(CoverSearch.isRecent(1_000_000, 1_000_000 + 31 * 60 * 1000))
        assertFalse(CoverSearch.isRecent(0, System.currentTimeMillis()))
    }
}

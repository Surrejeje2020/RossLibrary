package com.rosslibrary.find

import com.rosslibrary.catalog.Http
import com.rosslibrary.catalog.Words
import java.io.IOException
import java.util.Locale
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

enum class Format { EBOOK, AUDIOBOOK }

/** Una versione trovata davvero, con il suo link. */
data class Offer(val title: String, val detail: String, val price: String, val url: String)

/** Un sito dove cercare: l'app apre la ricerca ma non sa se il libro c'è. */
data class Place(val name: String, val detail: String, val kind: String, val url: String)

class Finder(
    private val http: Http,
    private val librivox: HttpUrl = "https://librivox.org/".toHttpUrl(),
    private val itunes: HttpUrl = "https://itunes.apple.com/".toHttpUrl(),
) {
    @Serializable
    private data class LibriVoxDto(val books: List<LvBook> = emptyList())

    @Serializable
    private data class LvBook(
        val title: String = "",
        val language: String = "",
        @SerialName("url_librivox") val url: String = "",
        val totaltime: String = "",
        val authors: List<LvAuthor> = emptyList(),
    )

    @Serializable
    private data class LvAuthor(@SerialName("last_name") val last: String = "")

    @Serializable
    private data class ItunesDto(val results: List<ItunesItem> = emptyList())

    @Serializable
    private data class ItunesItem(
        val trackName: String = "",
        val collectionName: String = "",
        val artistName: String = "",
        val formattedPrice: String = "",
        val collectionPrice: Double? = null,
        val trackViewUrl: String = "",
        val collectionViewUrl: String = "",
    )

    /** Audiolibri gratuiti dei classici, letti da volontari. */
    suspend fun libriVox(title: String, author: String): List<Offer> {
        val url = librivox.newBuilder().addPathSegments("api/feed/audiobooks").addQueryParameter("title", "^$title")
            .addQueryParameter("format", "json").addQueryParameter("limit", "20")
            .addQueryParameter("fields", "{title,language,url_librivox,totaltime,authors}").build()
        val body = try {
            http.get(url)
        } catch (e: IOException) {
            // Il servizio risponde 404 quando non trova nulla.
            if (e.message?.startsWith("HTTP 404") == true) return emptyList() else throw e
        }
        return decode<LibriVoxDto>(body).books
            .filter { b -> b.url.isNotEmpty() && (author.isBlank() || b.authors.any { sameAuthor(it.last, author) }) }
            .map { Offer(it.title, "${it.language} · ${it.totaltime}", "Free", it.url) }
    }

    /** Negozio italiano di Apple Books, con il prezzo. */
    suspend fun apple(title: String, author: String, format: Format): List<Offer> {
        val url = itunes.newBuilder().addPathSegment("search").addQueryParameter("term", "$title $author".trim())
            .addQueryParameter("country", "it").addQueryParameter("limit", "10")
            .addQueryParameter("media", if (format == Format.EBOOK) "ebook" else "audiobook").build()
        val wanted = Words.significant(title)
        return decode<ItunesDto>(http.get(url)).results.mapNotNull { r ->
            val name = r.trackName.ifEmpty { r.collectionName }
            val link = r.trackViewUrl.ifEmpty { r.collectionViewUrl }
            val words = Words.tokens(name)
            val same = wanted.all { w -> words.any { Words.similar(it, w) } } && (author.isBlank() || sameAuthor(r.artistName, author))
            if (!same || link.isEmpty()) return@mapNotNull null
            val price = r.formattedPrice.ifEmpty { r.collectionPrice?.let { String.format(Locale.ITALY, "%.2f €", it) } ?: "Buy" }
            Offer(name, r.artistName, price, link)
        }
    }

    private fun sameAuthor(a: String, b: String): Boolean {
        val surname = Words.significant(b).lastOrNull() ?: return true
        return Words.tokens(a).any { Words.similar(it, surname) }
    }

    private inline fun <reified T> decode(body: String): T = try {
        json.decodeFromString<T>(body)
    } catch (e: SerializationException) {
        throw IOException("Unexpected answer", e)
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

        fun places(query: String, format: Format): List<Place> {
            fun link(base: String, name: String) = base.toHttpUrl().newBuilder().addQueryParameter(name, query).build().toString()
            val mlol = Place("MLOL", "With your library card", "Library loan", link("https://www.medialibrary.it/media/ricerca.aspx", "keywords"))
            return when (format) {
                Format.EBOOK -> listOf(
                    Place("Project Gutenberg", "Classics out of copyright", "Free", link("https://www.gutenberg.org/ebooks/search/", "query")),
                    mlol,
                    Place("Kobo", "Ebook shop", "Buy", link("https://www.kobo.com/it/it/search", "query")),
                )
                Format.AUDIOBOOK -> listOf(
                    mlol,
                    Place("Audible", "Audiobook shop", "Subscription", link("https://www.audible.it/search", "keywords")),
                    Place("Storytel", "Audiobook catalogue", "Subscription", link("https://www.storytel.com/it/search", "query")),
                )
            }
        }
    }
}

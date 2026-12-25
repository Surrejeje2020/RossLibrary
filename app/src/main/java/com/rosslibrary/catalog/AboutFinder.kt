package com.rosslibrary.catalog

import java.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/** [complete] falso: Apple non ha risposto, conviene riprovare più tardi. */
data class About(val blurb: String, val source: String, val tags: List<String>, val complete: Boolean)

/** Quarta di copertina e parole chiave: Apple Books in italiano, altrimenti Open Library. */
class AboutFinder(
    private val http: Http,
    private val openLibrary: OpenLibrary,
    private val itunes: HttpUrl = "https://itunes.apple.com/".toHttpUrl(),
) {
    @Serializable
    private data class ItunesDto(val results: List<ItunesItem> = emptyList())

    @Serializable
    private data class ItunesItem(val trackName: String = "", val artistName: String = "", val description: String = "", val genres: List<String> = emptyList())

    suspend fun find(title: String, author: String, dewey: String, deweyLabel: String): About {
        val main = title.substringBefore(": ")
        var complete = true
        val apple = try {
            apple(main, author)
        } catch (_: IOException) {
            complete = false
            null
        }
        val topics = runCatchingIo { openLibrary.topics(main, author) }
        val italian = apple?.let { plain(it.description) }.orEmpty()
        val other = if (italian.isEmpty()) topics?.let { runCatchingIo { openLibrary.description(it.key) } }?.let(::plain).orEmpty() else ""
        return About(
            blurb = italian.ifEmpty { other },
            source = if (italian.isNotEmpty()) "Apple Books" else if (other.isNotEmpty()) "Open Library" else "",
            // I nomi si cercano solo nel testo italiano: in altre lingue le maiuscole seguono altre regole.
            tags = Tags.of(dewey, deweyLabel, apple?.genres.orEmpty(), topics?.subjects.orEmpty(), italian, title, author),
            complete = complete,
        )
    }

    private suspend fun apple(title: String, author: String): ItunesItem? {
        val surname = Words.significant(author).lastOrNull().orEmpty()
        val url = itunes.newBuilder().addPathSegment("search").addQueryParameter("term", "$title $surname".trim())
            .addQueryParameter("country", "it").addQueryParameter("media", "ebook").addQueryParameter("limit", "10").build()
        val found = try {
            json.decodeFromString<ItunesDto>(http.get(url)).results
        } catch (e: SerializationException) {
            throw IOException("Unexpected answer from Apple Books", e)
        }
        val wanted = Words.significant(title)
        return found.filter { r ->
            val words = Words.tokens(r.trackName)
            // Più autori in un campo solo: "Alberto Moravia & Michael F. Moore".
            wanted.all { w -> words.any { Words.similar(it, w) } } &&
                (author.isBlank() || r.artistName.split('&', ',', ';').any { Words.sameAuthor(author, it) })
        }.sortedWith(compareByDescending<ItunesItem> { isItalian(it.description) }.thenBy { Words.significant(it.trackName).size - wanted.size })
            .firstOrNull { it.description.isNotBlank() }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

        fun isItalian(s: String): Boolean {
            val words = Words.tokens(s)
            return words.count { it in setOf("il", "che", "di", "della", "una", "per", "gli", "è", "del", "nel") } * 12 >= words.size && words.isNotEmpty()
        }

        /** Le descrizioni arrivano con tag HTML o Markdown. */
        fun plain(s: String): String = s
            .replace(Regex("(?i)<br\\s*/?>|</p>|</div>"), "\n").replace(Regex("<[^>]{1,200}>"), "")
            .replace("&nbsp;", " ").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
            .replace("*", "").replace("\r", "").replace(Regex("[ \\t\\u00a0]+"), " ").replace(Regex(" ?\\n ?"), "\n").replace(Regex("\\n{3,}"), "\n\n").trim()
    }
}

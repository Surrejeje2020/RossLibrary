package com.rosslibrary.catalog

import java.io.IOException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Riserva del catalogo SBN: ISBN che SBN non conosce, codici Dewey mancanti, copertine. */
class OpenLibrary(private val http: Http, private val base: HttpUrl = "https://openlibrary.org/".toHttpUrl()) {
    @Serializable
    private data class SearchDto(val docs: List<DocDto> = emptyList())

    @Serializable
    private data class DocDto(
        val key: String = "",
        val title: String = "",
        @SerialName("author_name") val authors: List<String> = emptyList(),
        val ddc: List<String> = emptyList(),
        @SerialName("cover_i") val cover: Long? = null,
    )

    data class Work(val record: CatalogRecord, val dewey: String?, val coverId: Long?)

    suspend fun byIsbn(isbn: String): Work? = search("isbn" to isbn).firstOrNull()

    /** Solo opere con lo stesso autore: la ricerca di Open Library è generosa. */
    suspend fun byWork(title: String, author: String): List<Work> {
        val surname = Words.significant(author).lastOrNull() ?: return emptyList()
        return search("title" to title, "author" to surname)
            .filter { w -> Words.tokens(w.record.author).any { Words.similar(it, surname) } }
    }

    private suspend fun search(vararg query: Pair<String, String>): List<Work> {
        val url = base.newBuilder().addPathSegment("search.json").apply { query.forEach { (k, v) -> addQueryParameter(k, v) } }
            .addQueryParameter("fields", "key,title,author_name,ddc,cover_i").addQueryParameter("limit", "5").build()
        val found = try {
            json.decodeFromString<SearchDto>(http.get(url))
        } catch (e: SerializationException) {
            throw IOException("Unexpected answer from Open Library", e)
        }
        return found.docs.filter { it.title.isNotEmpty() }.map { d ->
            Work(
                CatalogRecord(bid = d.key, title = d.title, author = d.authors.firstOrNull().orEmpty()),
                dewey = d.ddc.map { it.replace("/", "") }.firstOrNull(Dewey::isValid),
                coverId = d.cover,
            )
        }
    }

    suspend fun cover(isbn: String?, coverId: Long?): ByteArray? {
        for (path in listOfNotNull(isbn?.let { "isbn/$it" }, coverId?.let { "id/$it" })) {
            // Senza copertina il servizio risponde 404: si passa alla prossima.
            val url = "https://covers.openlibrary.org/b/$path-M.jpg?default=false".toHttpUrl()
            runCatchingIo { http.bytes(url) }?.takeIf { it.size > 1000 }?.let { return it }
        }
        return null
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    }
}

/** Per i dati facoltativi: se la rete manca se ne fa a meno. */
inline fun <T> runCatchingIo(block: () -> T): T? = try {
    block()
} catch (_: IOException) {
    null
}

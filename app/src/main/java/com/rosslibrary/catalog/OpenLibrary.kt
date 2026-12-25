package com.rosslibrary.catalog

import java.io.IOException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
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
        val subject: List<String> = emptyList(),
        val place: List<String> = emptyList(),
    )

    @Serializable
    private data class WorkDto(val description: JsonElement? = null)

    data class Topics(val key: String, val subjects: List<String>)

    data class Work(val record: CatalogRecord, val codes: List<String>, val coverId: Long?) {
        val dewey get() = codes.firstOrNull()
    }

    suspend fun byIsbn(isbn: String): Work? = search(5, "isbn" to isbn).firstOrNull()

    /** Solo opere con lo stesso autore: la ricerca di Open Library è generosa. */
    suspend fun byWork(title: String, author: String): List<Work> {
        val surname = Words.significant(author).lastOrNull() ?: return emptyList()
        return search(5, "title" to title, "author" to surname)
            .filter { w -> Words.tokens(w.record.author).any { Words.similar(it, surname) } }
    }

    /** Le opere più note dell'autore. */
    suspend fun byAuthor(author: String): List<Work> =
        search(40, "author" to author).filter { Words.sameAuthor(author, it.record.author) }

    private suspend fun search(limit: Int, vararg query: Pair<String, String>): List<Work> {
        val url = base.newBuilder().addPathSegment("search.json").apply { query.forEach { (k, v) -> addQueryParameter(k, v) } }
            .addQueryParameter("fields", "key,title,author_name,ddc,cover_i").addQueryParameter("limit", limit.toString()).build()
        val found = decode<SearchDto>(http.get(url))
        return found.docs.filter { it.title.isNotEmpty() }.map { d ->
            Work(
                CatalogRecord(bid = d.key, title = d.title, author = d.authors.firstOrNull().orEmpty()),
                codes = d.ddc.map { it.replace("/", "") }.filter(Dewey::isValid).distinct(),
                coverId = d.cover,
            )
        }
    }

    /** Argomenti e luoghi dell'opera. Qui si cerca in tutti i campi, così vale anche il titolo italiano di un libro straniero. */
    suspend fun topics(title: String, author: String): Topics? {
        val surname = Words.significant(author).lastOrNull() ?: return null
        val url = base.newBuilder().addPathSegment("search.json").addQueryParameter("q", "$title $surname")
            .addQueryParameter("fields", "key,title,author_name,subject,place").addQueryParameter("limit", "5").build()
        val doc = decode<SearchDto>(http.get(url)).docs.filter { d -> d.authors.any { Words.sameAuthor(author, it) } }
            .let { docs -> docs.firstOrNull { it.subject.isNotEmpty() } ?: docs.firstOrNull() } ?: return null
        return Topics(doc.key, doc.place + doc.subject)
    }

    /** [key]: "/works/OL1905255W". */
    suspend fun description(key: String): String {
        if (!key.matches(Regex("/works/\\w+"))) return ""
        val url = base.newBuilder().addPathSegments(key.trim('/') + ".json").build()
        // A volte è un testo, a volte un oggetto con dentro il testo.
        return when (val d = decode<WorkDto>(http.get(url)).description) {
            is JsonPrimitive -> d.contentOrNull.orEmpty()
            is JsonObject -> (d["value"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            else -> ""
        }
    }

    private inline fun <reified T> decode(body: String): T = try {
        json.decodeFromString<T>(body)
    } catch (e: SerializationException) {
        throw IOException("Unexpected answer from Open Library", e)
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

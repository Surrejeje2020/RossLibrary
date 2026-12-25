package com.rosslibrary.catalog

import java.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Una scheda del catalogo, già ripulita. */
data class CatalogRecord(
    val bid: String,
    val title: String,
    val author: String,
    val publisher: String = "",
    val year: String = "",
    val isbn: String? = null,
    val printedBook: Boolean = true,
)

data class CatalogDetail(val dewey: List<Dewey>, val description: String)

interface Catalog {
    suspend fun byIsbn(isbn: String): List<CatalogRecord>
    suspend fun byText(text: String, rows: Int = 10): List<CatalogRecord>
    suspend fun detail(bid: String): CatalogDetail
}

/** OPAC SBN, il catalogo delle biblioteche italiane: lo stesso servizio dell'app ufficiale. */
class SbnCatalog(
    private val http: Http,
    private val base: HttpUrl = "https://opac.sbn.it/opacmobilegw/".toHttpUrl(),
) : Catalog {
    @Serializable
    private data class SearchDto(val briefRecords: List<BriefDto> = emptyList())

    @Serializable
    private data class BriefDto(
        val codiceIdentificativo: String,
        val isbn: String? = null,
        val autorePrincipale: String? = null,
        val titolo: String? = null,
        val pubblicazione: String? = null,
        val livello: String? = null,
        val tipo: String? = null,
    )

    @Serializable
    private data class FullDto(val classificazioneDewey: String? = null, val descrizioneFisica: String? = null)

    override suspend fun byIsbn(isbn: String) = search("isbn", isbn, 5)
    override suspend fun byText(text: String, rows: Int) = search("any", text, rows)

    override suspend fun detail(bid: String): CatalogDetail {
        val url = base.newBuilder().addPathSegment("full.json").addQueryParameter("bid", bid).build()
        val d = decode<FullDto>(http.get(url))
        return CatalogDetail(Dewey.parse(d.classificazioneDewey), d.descrizioneFisica.orEmpty())
    }

    private suspend fun search(field: String, value: String, rows: Int): List<CatalogRecord> {
        val url = base.newBuilder().addPathSegment("search.json")
            .addQueryParameter(field, value).addQueryParameter("rows", rows.toString()).build()
        return decode<SearchDto>(http.get(url)).briefRecords.mapNotNull(::toRecord)
    }

    private fun toRecord(b: BriefDto): CatalogRecord? {
        val parts = SbnText.title(b.titolo.orEmpty())
        if (parts.title.isEmpty()) return null
        val (publisher, year) = SbnText.publication(b.pubblicazione.orEmpty())
        return CatalogRecord(
            bid = b.codiceIdentificativo,
            title = parts.title,
            author = b.autorePrincipale?.let(SbnText::author)?.ifEmpty { null } ?: parts.responsibility,
            publisher = publisher,
            year = year,
            isbn = b.isbn?.let(Isbn::normalize),
            printedBook = b.tipo == "Testo a stampa" && b.livello == "Monografia",
        )
    }

    private inline fun <reified T> decode(body: String): T = try {
        json.decodeFromString<T>(body)
    } catch (e: SerializationException) {
        throw IOException("Unexpected answer from the catalogue", e)
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }
    }
}

/** Le schede usano la punteggiatura bibliografica ISBD: qui diventa testo normale. */
object SbnText {
    data class Title(val title: String, val responsibility: String)

    fun title(raw: String): Title {
        // Alcune schede scrivono "titolo /Paolo Rumiz", senza lo spazio dopo la barra.
        val s = clean(raw).replace(Regex(" /(?=\\p{Lu})"), " / ")
        val main = s.substringBefore(" / ").trim(' ', ';', ':', ',')
        // Dopo la barra: "Umberto Eco ; traduzione di ...". Interessa solo il primo nome.
        val who = s.substringAfter(" / ", "").substringBefore(" ; ").substringBefore(" [").trim()
            .removePrefix("di ").removePrefix("by ")
        val title = main.replace(Regex("\\s+([:;,])"), "$1").replaceFirstChar { it.uppercase() }
        return Title(title, who)
    }

    /** "Levi, Primo <1919-1987>" → "Primo Levi". */
    fun author(raw: String): String {
        val s = clean(raw).replace(Regex("<[^>]*>"), "").trim()
        val last = s.substringBefore(",").trim()
        val first = s.substringAfter(",", "").trim()
        return if (first.isEmpty()) last else "$first $last"
    }

    /** "Torino : Einaudi, c1972, stampa 1973" → Einaudi, 1972. */
    fun publication(raw: String): Pair<String, String> {
        val s = clean(raw)
        val year = Regex("(?<!\\d)(1[4-9]|20)\\d{2}(?!\\d)").find(s.substringAfter(",", s))?.value.orEmpty()
        val publisher = s.substringAfter(" : ", "").substringBefore(",").trim(' ', ';', ':', '[', ']')
        return publisher to year
    }

    /** Asterischi e apostrofi con lo spazio ("L' isola") sono segni di ordinamento del catalogo. */
    private fun clean(s: String) = s.replace("*", "").replace(Regex("(?<=\\p{L})' (?=\\p{L})"), "'")
        .replace(Regex("[\\u0088\\u0089\\u0098\\u009C]"), "").replace(Regex("\\s+"), " ").trim()
}

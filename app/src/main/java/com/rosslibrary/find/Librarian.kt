package com.rosslibrary.find

import com.rosslibrary.catalog.Words
import com.rosslibrary.data.Book

/** Il libraio: cerca fra i libri ancora da leggere e prepara la domanda per l'app Claude. */
object Librarian {
    private const val MAX_OWN = 6
    private const val TAGS_PER_BOOK = 6

    /** Parole di una richiesta che non dicono di che cosa parla il libro. */
    private val filler = setOf(
        "vorrei", "voglio", "cerco", "cercando", "leggere", "lettura", "letto", "qualcosa", "qualche", "libro", "libri", "romanzo", "romanzi", "titolo", "titoli",
        "breve", "lungo", "bello", "bella", "belli", "nuovo", "nuovi", "prossimo", "simile", "simili", "come", "sono", "sia", "piu", "meno", "molto", "poco", "tipo",
        "genere", "tema", "parla", "parli", "parlano", "ambientato", "ambientata", "autore", "autori", "anche", "magari", "pero", "quello", "questo", "consiglia",
        "consigliami", "dammi", "trova", "trovami", "sto", "mi", "ma", "ho", "gia", "book", "books", "about", "novel", "want", "read", "something", "like", "with", "for",
    )

    /** I libri non letti che c'entrano con la richiesta, dal più vicino. Tutto sul telefono. */
    fun own(books: List<Book>, request: String): List<Book> {
        val wanted = Words.significant(request).filter { it.length > 2 && it !in filler }.distinct()
        if (wanted.isEmpty()) return emptyList()
        return books.filter { !it.read }.map { b ->
            val main = Words.tokens("${b.title} ${b.author} ${b.tags} ${b.deweyLabel}")
            val blurb = Words.tokens(b.blurb)
            b to wanted.sumOf { w -> if (main.any { related(it, w) }) 3 else if (blurb.any { related(it, w) }) 1 else 0 }
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(MAX_OWN).map { it.first }
    }

    /** Stessa radice: "jugoslave" e "Jugoslavia", "guerra" e "guerre". */
    private fun related(a: String, b: String): Boolean =
        a == b || a.commonPrefixWith(b).length >= maxOf(5, minOf(a.length, b.length) - 1)

    /** La domanda per Claude: richiesta e catalogo, niente altro. In italiano, come le parole chiave. */
    fun question(books: List<Book>, request: String): String = buildString {
        val (read, unread) = books.sortedWith(compareBy({ it.dewey }, { it.title })).partition { it.read }
        appendLine("Sei il mio libraio di fiducia. Aiutami a scegliere il prossimo libro partendo dalla mia richiesta e dal mio catalogo.")
        appendLine()
        appendLine("LA MIA RICHIESTA")
        appendLine(request.trim().ifEmpty { "Non ho un'idea precisa: consigliami tu, guardando che cosa ho in casa." })
        appendLine()
        appendLine("COME RISPONDERE")
        appendLine("1. Libri che ho già e non ho ancora letto: al massimo 3, solo se c'entrano davvero con la richiesta.")
        appendLine("2. Libri nuovi, che non sono nel mio catalogo: al massimo 5, preferibilmente pubblicati in italiano.")
        appendLine("Per ognuno scrivi titolo, autore e una o due frasi sul perché fa per me, collegandolo se puoi ad altri miei libri.")
        appendLine("Proponi solo libri che esistono: se puoi, controllali sul web, e se non sei sicuro di un titolo o di un'edizione italiana dillo.")
        appendLine("Chiudi dicendo da quale cominceresti. Se la richiesta è troppo vaga, dopo i consigli fammi una domanda sola.")
        section("DA LEGGERE", unread)
        section("GIÀ LETTI", read)
    }.trim()

    private fun StringBuilder.section(name: String, books: List<Book>) {
        appendLine()
        appendLine("$name (${books.size})")
        if (books.isEmpty()) appendLine("Nessuno")
        for (b in books) {
            append("- ").append(b.title)
            if (b.author.isNotBlank()) append(", ").append(b.author)
            b.tagList().take(TAGS_PER_BOOK).takeIf { it.isNotEmpty() }?.let { append(" [").append(it.joinToString(", ")).append("]") }
            appendLine()
        }
    }
}

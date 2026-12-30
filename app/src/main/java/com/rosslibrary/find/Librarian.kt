package com.rosslibrary.find

import com.rosslibrary.catalog.Words
import com.rosslibrary.data.Book

/** Il libraio: cerca fra i libri ancora da leggere e prepara la domanda per l'app Claude. */
object Librarian {
    private const val MAX_OWN = 6
    private const val TAGS_PER_BOOK = 6
    private const val MAX_NOTES = 300

    /** Parole di una richiesta che non dicono di che cosa parla il libro. */
    private val filler = setOf(
        "vorrei", "voglio", "cerco", "cercando", "leggere", "lettura", "letto", "qualcosa", "qualche", "libro", "libri", "romanzo", "romanzi", "titolo", "titoli",
        "breve", "lungo", "bello", "bella", "belli", "nuovo", "nuovi", "prossimo", "simile", "simili", "come", "sono", "sia", "piu", "meno", "molto", "poco", "tipo",
        "genere", "tema", "parla", "parli", "parlano", "ambientato", "ambientata", "autore", "autori", "anche", "magari", "pero", "quello", "questo", "consiglia",
        "consigliami", "dammi", "trova", "trovami", "sto", "mi", "ma", "ho", "gia", "book", "books", "about", "novel", "want", "read", "something", "like", "with", "for",
    )

    /** I libri non letti che c'entrano con la richiesta o somigliano ai libri scelti, dal più vicino. Tutto sul telefono. */
    fun own(books: List<Book>, request: String, chosen: List<Book> = emptyList()): List<Book> {
        val wanted = Words.significant(request).filter { it.length > 2 && it !in filler }.distinct()
        val tags = chosen.flatMap { it.tagList() }.map(Words::fold).toSet()
        val authors = chosen.map { Words.fold(it.author) }.filter { it.isNotEmpty() }.toSet()
        val skip = chosen.map { it.id }.toSet()
        if (wanted.isEmpty() && chosen.isEmpty()) return emptyList()
        return books.filter { !it.read && !it.reference && !it.wished && it.id !in skip }.map { b ->
            val main = Words.tokens("${b.title} ${b.author} ${b.tags} ${b.deweyLabel}")
            val blurb = Words.tokens(b.blurb)
            b to wanted.sumOf { w -> if (main.any { related(it, w) }) 3 else if (blurb.any { related(it, w) }) 1 else 0 } +
                b.tagList().count { Words.fold(it) in tags } + if (Words.fold(b.author) in authors) 2 else 0
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(MAX_OWN).map { it.first }
    }

    /** Stessa radice: "jugoslave" e "Jugoslavia", "guerra" e "guerre". */
    private fun related(a: String, b: String): Boolean =
        a == b || a.commonPrefixWith(b).length >= maxOf(5, minOf(a.length, b.length) - 1)

    /** La domanda per Claude: richiesta e catalogo, niente altro. In italiano, come le parole chiave. */
    fun question(all: List<Book>, request: String, chosen: List<Book> = emptyList()): String = buildString {
        val (wishes, owned) = all.partition { it.wished }
        val (reference, books) = owned.partition { it.reference }
        val (read, unread) = books.sortedWith(compareBy({ it.dewey }, { it.title })).partition { it.read }
        appendLine("Sei il mio libraio di fiducia. Aiutami a scegliere il prossimo libro partendo dalla mia richiesta e dal mio catalogo.")
        appendLine()
        appendLine("LA MIA RICHIESTA")
        appendLine(request.trim().ifEmpty { if (chosen.isNotEmpty()) "Qualcosa che possa piacermi quanto i libri da cui parto." else "Non ho un'idea precisa: consigliami tu, guardando che cosa ho in casa." })
        appendLine()
        if (chosen.isNotEmpty()) {
            appendLine("PARTI DA QUESTI LIBRI")
            chosen.forEach { line(it) }
            appendLine()
        }
        appendLine("COME RISPONDERE")
        appendLine("1. Libri che ho già e non ho ancora letto: al massimo 3, solo se c'entrano davvero con la richiesta.")
        appendLine("2. Libri nuovi, che non sono né nel mio catalogo né nella lista dei desideri: al massimo 5, preferibilmente pubblicati in italiano.")
        appendLine("Per ognuno scrivi titolo, autore e una o due frasi sul perché fa per me, collegandolo se puoi ad altri miei libri, ai voti e alle note.")
        appendLine("Proponi solo libri che esistono: se puoi, controllali sul web, e se non sei sicuro di un titolo o di un'edizione italiana dillo.")
        appendLine("Chiudi dicendo da quale cominceresti. Se la richiesta è troppo vaga, dopo i consigli fammi una domanda sola.")
        appendLine("In fondo a tutto ripeti solo i libri nuovi, uno per riga, senza altro testo sulla riga, in questa forma: ${Wishes.LINE}")
        section("DA LEGGERE", unread)
        section("GIÀ LETTI", read)
        if (reference.isNotEmpty()) section("DA CONSULTARE, NON DA LEGGERE", reference.sortedWith(compareBy({ it.dewey }, { it.title })))
        if (wishes.isNotEmpty()) section("LISTA DEI DESIDERI, NON ANCORA MIEI", wishes)
    }.trim()

    private fun StringBuilder.section(name: String, books: List<Book>) {
        appendLine()
        appendLine("$name (${books.size})")
        if (books.isEmpty()) appendLine("Nessuno")
        books.forEach { line(it) }
    }

    private fun StringBuilder.line(b: Book) {
        append("- ").append(b.title)
        if (b.author.isNotBlank()) append(", ").append(b.author)
        b.tagList().take(TAGS_PER_BOOK).takeIf { it.isNotEmpty() }?.let { append(" [").append(it.joinToString(", ")).append("]") }
        if (b.lentTo.isNotEmpty()) append(", in prestito a qualcuno")
        if (b.read && b.rating > 0) append(", voto ${b.rating}/5")
        if (b.notes.isNotBlank()) append(", note: ").append(b.notes.replace(Regex("\\s+"), " ").take(MAX_NOTES))
        appendLine()
    }
}

package com.rosslibrary.catalog

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.min

/** Confronto fra il testo letto da una foto e i titoli del catalogo. */
object Words {
    private val marks = Regex("\\p{M}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")

    /** Parole troppo comuni per cercare o per dire che due titoli coincidono. */
    private val stop = setOf(
        "il", "lo", "la", "le", "gli", "un", "uno", "una", "di", "del", "dello", "della", "dei", "degli", "delle",
        "da", "dal", "dalla", "in", "nel", "nella", "nei", "con", "su", "sul", "sulla", "per", "tra", "fra", "ed", "al", "alla", "ai", "alle",
        "che", "non", "si", "the", "of", "and", "an", "to", "is", "de", "et", "les", "des", "du", "der", "die", "das", "und",
    )

    /** Editori: tolti dalla ricerca del titolo, usati per scegliere l'edizione. */
    private val publishers = setOf(
        "mondadori", "oscar", "oscarmondadori", "einaudi", "feltrinelli", "adelphi", "bompiani", "garzanti", "rizzoli", "bur", "laterza", "sellerio",
        "newton", "compton", "mulino", "longanesi", "salani", "guanda", "marsilio", "minimum", "fax", "piemme", "sperling", "kupfer", "tea",
        "nord", "fazi", "iperborea", "neri", "pozza", "utet", "hoepli", "zanichelli", "bollati", "boringhieri", "cortina", "raffaello",
        "penguin", "vintage",
    )

    /** Altre parole di copertina che non fanno parte del titolo: nel catalogo azzerano i risultati. */
    private val coverNoise = publishers + setOf(
        "books", "book", "editore", "editori", "edizioni", "editrice", "libri", "tascabili", "economica", "universale",
        "supercoralli", "coralli", "classici", "romanzo", "bestseller", "bestsellers", "edizione", "traduzione", "prefazione", "introduzione",
        "cura", "autore", "isbn", "euro", "www", "com", "premio", "strega", "nobel", "novel", "copie", "milioni",
    )

    fun fold(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(marks, "").lowercase()

    fun tokens(s: String): List<String> = fold(s).split(separators).filter { it.isNotEmpty() }

    /** Parole che contano in un titolo. Se sono tutte comuni ("Il", "It") restano tutte. */
    fun significant(s: String): List<String> {
        val all = tokens(s)
        return all.filter { (it.length > 1 || it[0].isDigit()) && it !in stop }.ifEmpty { all }
    }

    /** Parole da mandare al catalogo, senza editori e diciture di copertina. */
    fun searchable(s: String): List<String> =
        tokens(s).filter { w -> w !in stop && w !in coverNoise && (w.length > 2 || (w.length == 2 && w.all(Char::isDigit))) }

    fun publishersIn(words: List<String>): List<String> = words.filter { it in publishers && it != "oscar" }.distinct()

    /** Uguali, o con i pochi errori tipici del riconoscimento ("ca1vino"). */
    fun similar(a: String, b: String): Boolean {
        if (a == b) return true
        val n = min(a.length, b.length)
        if (n < 5 || a.all(Char::isDigit) || b.all(Char::isDigit)) return false
        return distance(a, b) <= if (n >= 9) 2 else 1
    }

    /** Stesso cognome e stesso nome, anche solo con l'iniziale: "J. K. Rowling" e "Joanne Rowling". */
    fun sameAuthor(a: String, b: String): Boolean {
        val x = tokens(a)
        val y = tokens(b)
        if (x.isEmpty() || y.isEmpty() || !similar(x.last(), y.last())) return false
        if (x.size == 1 || y.size == 1) return true
        return similar(x[0], y[0]) || ((x[0].length == 1 || y[0].length == 1) && x[0][0] == y[0][0])
    }

    fun distance(a: String, b: String): Int {
        if (abs(a.length - b.length) > 2) return 3
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                cur[j] = min(min(cur[j - 1], prev[j]) + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            prev = cur
        }
        return prev[b.length]
    }
}

package com.rosslibrary.photo

import kotlin.math.max
import kotlin.math.min

/** Una riga letta nella foto, con la posizione nella foto dritta. */
data class TextLine(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    /** Scritta di lato, come sui dorsi dei libri in piedi. */
    val vertical: Boolean = false,
    val confidence: Float = 1f,
) {
    /** Altezza dei caratteri: titolo e autore sono di solito le scritte più grandi. */
    val size get() = if (vertical) right - left else bottom - top
}

/** Tutto quello che si legge in una foto. */
data class PhotoText(val lines: List<TextLine>, val barcodes: List<String> = emptyList())

object Layout {
    /** Quota di sovrapposizione fra due intervalli, rispetto al più corto. */
    private fun overlap(a1: Int, a2: Int, b1: Int, b2: Int): Float {
        val shared = min(a2, b2) - max(a1, b1)
        return if (shared <= 0) 0f else shared.toFloat() / max(1, min(a2 - a1, b2 - b1))
    }

    private fun area(l: TextLine) = (l.right - l.left).toLong() * (l.bottom - l.top)

    /** La foto viene letta in più versi: dove due letture si sovrappongono resta la più affidabile. */
    fun dropOverlaps(lines: List<TextLine>): List<TextLine> {
        val kept = mutableListOf<TextLine>()
        for (l in lines.sortedByDescending { it.confidence * it.text.count(Char::isLetterOrDigit) }) {
            val clash = kept.any { k ->
                val w = min(k.right, l.right) - max(k.left, l.left)
                val h = min(k.bottom, l.bottom) - max(k.top, l.top)
                w > 0 && h > 0 && w.toLong() * h > 0.4 * min(area(k), area(l))
            }
            if (!clash) kept += l
        }
        return kept
    }

    /** Righe sulla stessa altezza (o, sui dorsi, sulla stessa colonna) diventano una sola. */
    fun rows(lines: List<TextLine>): List<TextLine> {
        val rows = mutableListOf<MutableList<TextLine>>()
        for (l in lines.sortedByDescending { it.size }) {
            val row = rows.firstOrNull { r -> r.any { sameRow(it, l) } }
            if (row != null) row += l else rows += mutableListOf(l)
        }
        return rows.map { r ->
            TextLine(
                text = r.sortedBy { if (it.vertical) it.top else it.left }.joinToString(" ") { it.text },
                left = r.minOf { it.left }, top = r.minOf { it.top },
                right = r.maxOf { it.right }, bottom = r.maxOf { it.bottom },
                vertical = r[0].vertical, confidence = r.minOf { it.confidence },
            )
        }
    }

    private fun sameRow(a: TextLine, b: TextLine) = a.vertical == b.vertical &&
        if (a.vertical) overlap(a.left, a.right, b.left, b.right) > 0.6f else overlap(a.top, a.bottom, b.top, b.bottom) > 0.6f

    /**
     * Gruppi di righe da cercare insieme: un gruppo per ogni dorso in piedi, da sinistra a destra,
     * e uno solo per le scritte orizzontali, che possono essere una copertina o una pila di libri.
     */
    fun regions(lines: List<TextLine>): List<List<TextLine>> {
        val (vertical, horizontal) = rows(lines).partition { it.vertical }
        val spines = vertical.sortedBy { it.left + it.right }.map { listOf(it) }
        return if (horizontal.isEmpty()) spines else spines + listOf(horizontal.sortedBy { it.top })
    }
}

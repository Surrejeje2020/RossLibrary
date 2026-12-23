package com.rosslibrary.catalog

object Isbn {
    private val candidate = Regex("(?<![0-9])(?:97[89][- ]?)?(?:[0-9][- ]?){9}[0-9Xx](?![0-9])")

    /** ISBN valido in forma a 13 cifre, oppure null. Gli EAN che non sono libri vengono scartati. */
    fun normalize(raw: String): String? {
        val s = raw.filter { it.isDigit() || it == 'x' || it == 'X' }.uppercase()
        return when (s.length) {
            13 -> s.takeIf { (it.startsWith("978") || it.startsWith("979")) && 'X' !in it && check13(it.take(12)) == it.last() }
            10 -> s.takeIf { valid10(it) }?.let { "978" + it.take(9) }?.let { it + check13(it) }
            else -> null
        }
    }

    /** ISBN stampati nel testo. Quelli a 10 cifre valgono solo accanto alla scritta ISBN: i numeri di telefono hanno la stessa forma. */
    fun findIn(text: String): List<String> = candidate.findAll(text).mapNotNull { m ->
        val isbn = normalize(m.value) ?: return@mapNotNull null
        val digits = m.value.count { it.isLetterOrDigit() }
        isbn.takeIf { digits == 13 || text.contains("isbn", ignoreCase = true) }
    }.distinct().toList()

    private fun check13(first12: String): Char {
        val sum = first12.mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 1 else 3 }.sum()
        return '0' + (10 - sum % 10) % 10
    }

    private fun valid10(s: String): Boolean {
        if ('X' in s.dropLast(1)) return false
        return s.mapIndexed { i, c -> (if (c == 'X') 10 else c - '0') * (10 - i) }.sum() % 11 == 0
    }
}

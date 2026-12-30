package com.rosslibrary.catalog

/** Riconosce le opere di consultazione: dizionari, enciclopedie, atlanti, cataloghi. È solo un suggerimento. */
object Reference {
    private val titles = setOf(
        "dizionario", "dizionari", "vocabolario", "vocabolari", "enciclopedia", "enciclopedie", "atlante", "atlanti", "catalogo", "cataloghi", "glossario", "prontuario",
        "dictionary", "encyclopedia", "encyclopaedia", "atlas", "catalogue", "catalog", "glossary", "thesaurus",
    )
    private val labels = listOf("dizionari", "enciclopedi", "vocabolari", "atlanti", "cataloghi")

    /** 03x enciclopedie generali, 403-483 dizionari di lingua, 912 atlanti e carte. */
    private val codes = Regex("(03\\d|4[0-8]3|912)(\\..*)?")

    /** Romanzi e racconti possono chiamarsi "Atlante" o "Dizionario": di letteratura vale solo 80x, le opere generali. */
    fun looksLike(title: String, dewey: String, label: String): Boolean {
        if (dewey.startsWith("8") && !dewey.startsWith("80")) return false
        return codes.matches(dewey) || Words.tokens(title).any { it in titles } || Words.fold(label).let { l -> labels.any(l::contains) }
    }
}

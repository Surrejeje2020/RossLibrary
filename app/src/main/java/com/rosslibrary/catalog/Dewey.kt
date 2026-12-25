package com.rosslibrary.catalog

/** Un codice Dewey con l'edizione della classificazione da cui viene, se nota. */
data class Dewey(val code: String, val edition: Int, val label: String = "") {
    companion object {
        /** "853.914 (19.) NARRATIVA ITALIANA. 1945-": il campo può contenere più codici attaccati. */
        private val sbn = Regex("(\\d{3}(?:\\.\\d+)?)\\s*\\((\\d+)\\.?\\)\\s*(.*?)(?=\\s*\\d{3}(?:\\.\\d+)?\\s*\\(\\d+\\.?\\)|$)", RegexOption.DOT_MATCHES_ALL)
        private val code = Regex("\\d{3}(\\.\\d+)?")

        fun parse(field: String?): List<Dewey> = field.orEmpty().let { f ->
            sbn.findAll(f).map { Dewey(it.groupValues[1], it.groupValues[2].toInt(), it.groupValues[3].trim(' ', '.', ';')) }.toList()
        }

        fun isValid(s: String) = code.matches(s)

        /** Fra i codici di una scheda, quello dell'edizione Dewey più recente. */
        fun best(codes: List<Dewey>): Dewey? = codes.maxWithOrNull(compareBy({ it.edition }, { it.code.length }))

        /**
         * Schede diverse della stessa opera possono avere codici diversi: vince il più usato,
         * a parità l'edizione Dewey più recente, poi il codice più preciso.
         */
        fun choose(perRecord: List<List<Dewey>>): Dewey? {
            val best = perRecord.mapNotNull(::best)
            return best.groupBy { it.code }.values
                .maxWithOrNull(compareBy({ it.size }, { g -> g.maxOf { it.edition } }, { it[0].code.length }))
                ?.maxByOrNull { it.label.length }
        }

        /** Le dieci classi principali, cioè gli scaffali della libreria. */
        val classes = listOf(
            "Computing, general works", "Philosophy, psychology", "Religion", "Social sciences", "Language",
            "Science", "Medicine, technology", "Arts, leisure", "Literature", "History, geography",
        )

        fun classOf(code: String): Int? = code.takeIf(::isValid)?.let { it[0] - '0' }
    }
}

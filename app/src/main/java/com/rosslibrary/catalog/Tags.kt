package com.rosslibrary.catalog

import java.util.Locale

/** Le parole chiave di un libro, in italiano, ricavate da scaffale, generi, argomenti e quarta di copertina. */
object Tags {
    private const val MAX = 12

    fun of(dewey: String, deweyLabel: String, genres: List<String>, subjects: List<String>, blurb: String, title: String, author: String): List<String> {
        val known = (Words.tokens(title) + Words.tokens(author)).toSet()
        return merge(
            fromShelf(dewey, deweyLabel),
            genres.map { it.lowercase() }.filter { it !in plainGenres }.take(2),
            subjects.flatMap(::translate).distinct().take(4),
            names(blurb, known).take(5),
            frequent(blurb, known).take(3),
        ).take(MAX)
    }

    /** Senza doppioni: "narrativa" non serve accanto a "narrativa francese". */
    fun merge(vararg lists: List<String>): List<String> {
        val out = mutableListOf<String>()
        for (t in lists.toList().flatten().map(::clean)) {
            if (t.isNotEmpty() && out.none { Words.fold(it) == Words.fold(t) || Words.tokens(it).containsAll(Words.tokens(t)) }) out += t
        }
        return out
    }

    /** Quello che l'utente scrive: virgole, cancelletti e spazi non contano. */
    fun parse(text: String): List<String> = text.split(',', '\n', '#', ';').map(::clean).filter { it.isNotEmpty() }.distinctBy(Words::fold)

    private fun clean(s: String) = s.trim(' ', '.', ',', ';', ':', '#', '-', '(', ')', '[', ']').replace(Regex("\\s+"), " ").lowercase()
        .replace("iugoslav", "jugoslav")

    /** "STORIA. IUGOSLAVIA, CROAZIA" → storia, jugoslavia, croazia. La narrativa si legge dal codice. */
    fun fromShelf(dewey: String, label: String): List<String> {
        if (!Dewey.isValid(dewey)) return emptyList()
        if (dewey[0] == '8' && dewey[1] in '1'..'8') {
            val language = listOf("americana", "inglese", "tedesca", "francese", "italiana", "spagnola", "latina", "greca")[dewey[1] - '1']
            return when (dewey[2]) {
                '1' -> listOf("poesia", "letteratura $language")
                '2' -> listOf("teatro", "letteratura $language")
                '3' -> listOf("narrativa $language")
                else -> listOf("letteratura $language")
            }
        }
        // I nomi inglesi degli scaffali dell'app non sono parole chiave.
        if (label == Shelves.name(dewey)) return emptyList()
        return label.split('.', ',', ';', '(', ')', ':').map { it.trim() }.filter { p -> p.length > 2 && p.none(Char::isDigit) }.take(5)
    }

    private val plainGenres = setOf("libri", "saggistica", "narrativa e letteratura", "narrativa letteraria", "ebook", "professionali e tecnici", "istruzione", "arte e intrattenimento")

    /** Argomenti inglesi di Open Library. Quelli non in elenco si scartano: sono troppi e spesso inutili. */
    private val english: Map<String, String> = (
        "history=storia|politics=politica|politics and government=politica|philosophy=filosofia|psychology=psicologia|psychoanalysis=psicoanalisi|" +
            "religion=religione|christianity=cristianesimo|catholic church=chiesa cattolica|islam=islam|judaism=ebraismo|jews=ebrei|buddhism=buddismo|" +
            "sociology=sociologia|economics=economia|capitalism=capitalismo|communism=comunismo|socialism=socialismo|fascism=fascismo|nationalism=nazionalismo|" +
            "democracy=democrazia|ideology=ideologia|totalitarianism=totalitarismo|law=diritto|education=educazione|anthropology=antropologia|" +
            "food habits=alimentazione|food=cibo|cooking=cucina|cookery=cucina|wine=vino|science=scienza|mathematics=matematica|physics=fisica|biology=biologia|" +
            "evolution=evoluzione|medicine=medicina|astronomy=astronomia|nature=natura|animals=animali|environment=ambiente|climatic changes=clima|" +
            "art=arte|painting=pittura|music=musica|cinema=cinema|motion pictures=cinema|architecture=architettura|photography=fotografia|theater=teatro|" +
            "poetry=poesia|biography=biografia|autobiography=autobiografia|personal narratives=memorie|correspondence=lettere|travel=viaggi|" +
            "world war=guerra mondiale|holocaust=shoah|concentration camps=campi di concentramento|concentration camp=campi di concentramento|auschwitz=auschwitz|" +
            "war=guerra|yugoslav war=guerre jugoslave|kosovo war=kosovo|cold war=guerra fredda|civil war=guerra civile|revolution=rivoluzione|revolutions=rivoluzione|" +
            "refugees=rifugiati|emigration and immigration=migrazioni|slavery=schiavitù|racism=razzismo|colonialism=colonialismo|imperialism=imperialismo|" +
            "women=donne|feminism=femminismo|family=famiglia|families=famiglia|family life=famiglia|friendship=amicizia|love=amore|love stories=amore|marriage=matrimonio|" +
            "man-woman relationships=amore|coming of age=formazione|bildungsromans=formazione|children=infanzia|childhood=infanzia|adolescence=adolescenza|death=morte|" +
            "memory=memoria|exile=esilio|time travel=viaggi nel tempo|magic=magia|magical realism=realismo magico|magic realism=realismo magico|fantasy=fantasy|fantasy fiction=fantasy|" +
            "science fiction=fantascienza|horror=horror|mystery=giallo|detective and mystery stories=giallo|crime=crimine|spy stories=spionaggio|historical fiction=romanzo storico|" +
            "dystopias=distopia|satire=satira|humor=umorismo|fairy tales=fiabe|mythology=mitologia|yugoslavia=jugoslavia|former yugoslav republics=jugoslavia|" +
            "soviet union=unione sovietica|balkan peninsula=balcani|balkans=balcani|europe=europa|africa=africa|latin america=america latina|middle east=medio oriente|middle ages=medioevo"
        ).split("|").associate { it.substringBefore("=") to it.substringAfter("=") }

    private val countries: Map<String, String> by lazy {
        Locale.getISOCountries().associate { c ->
            val l = Locale.Builder().setRegion(c).build()
            l.getDisplayCountry(Locale.ENGLISH).lowercase() to l.getDisplayCountry(Locale.ITALIAN).lowercase()
        }
    }

    private fun translate(subject: String): List<String> {
        val s = subject.lowercase()
        if (s.startsWith("world war, 1939")) return listOf("seconda guerra mondiale")
        if (s.startsWith("world war, 1914")) return listOf("prima guerra mondiale")
        return (listOf(s) + s.split(",", "--", "(", ")", "/", " in ")).map { it.trim() }.mapNotNull { english[it] ?: countries[it] }.distinct()
    }

    private val sentenceEnd = Regex("[.!?…:;«»\"“”()\\n\\[\\]—–]+")
    private val elision = Regex("^\\p{L}{1,6}['’](?=\\p{Lu})")

    /** I nomi propri citati nella quarta: maiuscole che non dipendono dall'inizio della frase. */
    fun names(text: String, known: Set<String> = emptySet()): List<String> {
        val found = LinkedHashMap<String, Int>()
        for (sentence in text.split(sentenceEnd)) {
            var run = mutableListOf<String>()
            fun close() {
                if (run.isNotEmpty()) run.joinToString(" ").let { found[it] = (found[it] ?: 0) + 1 }
                run = mutableListOf()
            }
            sentence.trim().split(Regex("\\s+")).forEachIndexed { i, raw ->
                val word = raw.replace(elision, "").trim { !it.isLetterOrDigit() }
                val folded = Words.fold(word)
                val name = word.length > 2 && word[0].isUpperCase() && word.any { it.isLowerCase() } && (i > 0 || raw != word && elision.containsMatchIn(raw)) &&
                    folded !in known && folded !in notNames && Words.publishersIn(listOf(folded)).isEmpty()
                if (name) run += word
                if (!name || raw.endsWith(",")) close()
            }
            close()
        }
        // "Trueba" da solo è già detto da "Esteban Trueba".
        return found.entries.sortedByDescending { it.value }.map { it.key }
            .filter { n -> n.length <= 40 && found.keys.none { it != n && it.split(" ").containsAll(n.split(" ")) } }
    }

    /** Parole che la quarta ripete: spesso sono il tema del libro. */
    private fun frequent(text: String, known: Set<String>): List<String> =
        Regex("\\p{L}+").findAll(text).map { it.value }.filter { it.length >= 6 && it[0].isLowerCase() }
            .filter { w -> Words.fold(w).let { it !in known && it !in commonWords } && !w.endsWith("mente") }
            .groupBy { it.lowercase() }.entries.filter { it.value.size >= 2 }.sortedByDescending { it.value.size }.map { it.key }

    private val notNames = setOf(
        "con", "per", "una", "uno", "del", "della", "nel", "nella", "che", "non", "questo", "questa", "libro", "romanzo", "premio", "autore", "autrice", "edizione",
        "traduzione", "prefazione", "introduzione", "ebook", "gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre",
        "novembre", "dicembre", "dio", "altro", "altri", "meno", "niente", "natale", "serie", "prime", "original", "classici", "esa", "the", "new", "york", "times", "corriere", "sera", "repubblica", "stampa", "sole", "ore",
    )

    private val commonWords = setOf(
        "questo", "questa", "questi", "queste", "quello", "quella", "quelli", "quelle", "essere", "essersi", "ancora", "sempre", "proprio", "propria", "propri", "proprie",
        "quando", "quanto", "quanti", "quale", "quali", "perche", "mentre", "attraverso", "contro", "dentro", "dietro", "durante", "invece", "anche", "ovvero", "oppure",
        "nostro", "nostra", "nostri", "nostre", "vostro", "vostra", "altro", "altra", "altri", "altre", "stesso", "stessa", "stessi", "stesse", "grande", "grandi",
        "piccolo", "piccola", "primo", "prima", "ultimo", "ultima", "alcuni", "alcune", "ognuno", "ciascuno", "qualcosa", "qualche", "nessuno", "nessuna", "niente",
        "libro", "libri", "romanzo", "romanzi", "autore", "autrice", "lettore", "lettori", "pagine", "pagina", "racconta", "racconto", "scrittore", "scrittrice", "opera", "opere",
        "edizione", "capolavoro", "successo", "sembra", "diventa", "divenuto", "viene", "vengono", "avrebbe", "sarebbe", "potrebbe", "possono", "devono", "vogliono", "sapere",
        "appena", "almeno", "insieme", "intorno", "accanto", "davanti", "dunque", "finche", "poiche", "affinche", "sebbene", "tuttavia", "infatti", "soprattutto", "persino",
        "tutto", "tutta", "tutti", "tutte", "senza", "secondo", "seconda", "verso", "molto", "molti", "molte", "troppo", "tanto", "tanti", "nuovo", "nuova", "nuovi", "nuove",
        "maniera", "volta", "volte", "giorno", "giorni", "momento", "sempre", "adesso", "allora", "all'interno", "interno", "parole", "parola", "mondo", "persone", "persona",
        "interne", "interni", "storico", "storica", "volume", "volumi", "meglio", "peggio", "davvero", "narrazione", "capitolo", "capitoli", "raccolta", "decide", "riesce", "ritrova", "scopre", "comincia", "continua", "rimane", "attuale", "diversi", "diverse", "vecchio", "vecchia", "giovane", "giovani", "uomini",
    )
}

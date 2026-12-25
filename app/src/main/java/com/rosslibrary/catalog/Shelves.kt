package com.rosslibrary.catalog

/** Le cento divisioni Dewey, per scegliere uno scaffale a mano quando il catalogo non aiuta. */
object Shelves {
    private val divisions = listOf(
        "Computing, information|Bibliographies|Libraries|Encyclopedias|Magazines, serials|Associations, museums|Journalism, publishing|Quotations|Manuscripts, rare books",
        "Philosophy|Metaphysics|Knowledge, mind|Paranormal, occult|Schools of thought|Psychology|Logic|Ethics|Ancient and Eastern philosophy|Modern Western philosophy",
        "Religion|Philosophy of religion|Bible|Christianity|Christian practice|Church and orders|Church and society|History of Christianity|Christian denominations|Other religions, mythology",
        "Society, culture|Statistics|Politics|Economics|Law|Public administration, military|Social problems, crime|Education|Commerce, transport|Customs, folklore",
        "Language|Linguistics|English|German|French|Italian|Spanish, Portuguese|Latin|Greek|Other languages",
        "Science|Mathematics|Astronomy|Physics|Chemistry|Earth sciences|Fossils, prehistoric life|Biology, evolution|Plants|Animals",
        "Technology|Medicine, health|Engineering|Agriculture, gardening, pets|Cooking, home, family|Management, business|Chemical engineering|Manufacturing|Products for specific uses|Building",
        "Arts|Landscape, city planning|Architecture|Sculpture, ceramics|Drawing, comics, crafts|Painting|Prints|Photography|Music|Cinema, games, sport",
        "Literature|American literature in English|English literature|German literature|French literature|Italian literature|Spanish, Portuguese literature|Latin literature|Greek literature|Other literatures",
        "History|Geography, travel|Biography, genealogy|Ancient history|History of Europe|History of Asia|History of Africa|History of North America|History of South America|History of other areas",
    ).mapIndexed { hundred, names ->
        names.split("|").mapIndexed { i, name ->
            // Fra le opere generali la divisione 040 non è assegnata.
            val ten = if (hundred == 0 && i >= 4) i + 1 else i
            Dewey("$hundred${ten}0", 0, name)
        }
    }

    fun of(hundred: Int): List<Dewey> = divisions[hundred]

    /** Il nome dello scaffale di un codice, quando il catalogo non lo dice. */
    fun name(code: String): String = divisions[code[0] - '0'].firstOrNull { it.code[1] == code[1] }?.label.orEmpty()
}

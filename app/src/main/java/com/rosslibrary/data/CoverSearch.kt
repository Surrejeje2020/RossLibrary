package com.rosslibrary.data

import android.content.Context
import androidx.core.content.edit

/**
 * Il libro di cui si sta cercando la copertina nel browser. Sta nelle preferenze perché l'immagine condivisa
 * può arrivare in una nuova finestra dell'app, o dopo che Android l'ha chiusa.
 */
class CoverSearch(context: Context) {
    private val prefs = context.getSharedPreferences("cover_search", Context.MODE_PRIVATE)

    fun start(bookId: Long) = prefs.edit { putLong(BOOK, bookId); putLong(SINCE, System.currentTimeMillis()) }

    fun end() = prefs.edit { clear() }

    /** Null se non si cercava niente, o se è passato tanto da far pensare a una foto qualunque. */
    fun book(): Long? = if (isRecent(prefs.getLong(SINCE, 0), System.currentTimeMillis())) prefs.getLong(BOOK, 0) else null

    companion object {
        private const val BOOK = "book"
        private const val SINCE = "since"
        private const val LIMIT = 30 * 60 * 1000L

        fun isRecent(since: Long, now: Long) = now - since in 0..LIMIT

        /** Immagini su Google. La parola in più allontana foto di autori e film. */
        fun query(b: Book) = "${b.title.substringBefore(": ")} ${b.author} libro copertina".replace(Regex(" +"), " ")
    }
}

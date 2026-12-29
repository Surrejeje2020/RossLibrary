package com.rosslibrary.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.edit
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Copia settimanale in un file scelto una volta dall'utente, anche su Google Drive. Parte quando l'app si apre:
 * se l'app resta chiusa la libreria non cambia, quindi non serve lavoro in sottofondo.
 */
class AutoBackup(private val context: Context, private val library: () -> Library, private val scope: CoroutineScope) {
    enum class Problem { NOT_WRITTEN, SHRUNK }

    /** [last] zero: non è ancora riuscita nessuna copia. */
    data class State(val file: String, val last: Long, val problem: Problem?)

    private val prefs = context.getSharedPreferences("auto_backup", Context.MODE_PRIVATE)
    private val running = Mutex()
    private val current = MutableStateFlow(load())
    val state: StateFlow<State?> = current.asStateFlow()

    fun enable(uri: Uri) {
        scope.launch(Dispatchers.IO) {
            running.withLock {
                val kept = try {
                    context.contentResolver.takePersistableUriPermission(uri, FLAGS)
                    true
                } catch (_: SecurityException) {
                    false
                }
                val old = prefs.getString(URI, null)
                if (old != null && old != uri.toString()) release(old)
                prefs.edit { clear(); putString(URI, uri.toString()); putString(FILE, nameOf(uri)) }
                if (kept) write() else problem(Problem.NOT_WRITTEN)
            }
        }
    }

    fun disable() {
        prefs.getString(URI, null)?.let(::release)
        prefs.edit { clear() }
        current.value = null
    }

    fun onOpen() = run(force = false)

    /** Chiesta dall'utente: vale anche se la libreria si è molto ridotta. */
    fun now() = run(force = true)

    private fun run(force: Boolean) {
        if (current.value == null) return
        scope.launch(Dispatchers.IO) { running.withLock { if (current.value != null) write(force) } }
    }

    private suspend fun write(force: Boolean = false) {
        val books = library().books.first()
        when (decide(force, System.currentTimeMillis(), prefs.getLong(LAST, 0), books.size, prefs.getInt(COUNT, 0))) {
            Decision.WAIT -> return
            Decision.SHRUNK -> return problem(Problem.SHRUNK)
            Decision.WRITE -> Unit
        }
        val done = try {
            val text = library().backup(books)
            val out = context.contentResolver.openOutputStream(Uri.parse(prefs.getString(URI, "")), "wt") ?: throw IOException("File not available")
            out.use { it.write(text.toByteArray()) }
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            // Così rispondono alcune app di file quando il file è stato cancellato.
            false
        }
        if (!done) return problem(Problem.NOT_WRITTEN)
        prefs.edit { putLong(LAST, System.currentTimeMillis()); putInt(COUNT, books.size); remove(PROBLEM) }
        current.value = load()
    }

    private fun problem(p: Problem) {
        prefs.edit { putString(PROBLEM, p.name) }
        current.value = load()
    }

    private fun load(): State? = prefs.getString(URI, null)?.let {
        State(prefs.getString(FILE, null).orEmpty(), prefs.getLong(LAST, 0), Problem.entries.firstOrNull { p -> p.name == prefs.getString(PROBLEM, null) })
    }

    private fun release(uri: String) = try {
        context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), FLAGS)
    } catch (_: SecurityException) {
        // Il permesso non c'era più.
    }

    private fun nameOf(uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull() ?: "your file"

    enum class Decision { WAIT, WRITE, SHRUNK }

    companion object {
        private const val FLAGS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        private const val URI = "uri"
        private const val FILE = "file"
        private const val LAST = "last"
        private const val COUNT = "count"
        private const val PROBLEM = "problem"
        private const val WEEK = 7 * 24 * 60 * 60 * 1000L

        /** Il file è uno solo e viene sostituito: una libreria vuota o dimezzata non deve cancellare una copia buona. */
        fun decide(force: Boolean, now: Long, last: Long, books: Int, lastBooks: Int): Decision = when {
            books == 0 -> if (lastBooks > 0) Decision.SHRUNK else Decision.WAIT
            force -> Decision.WRITE
            // Un orologio spostato indietro non deve bloccare le copie.
            last > 0 && now - last in 0 until WEEK -> Decision.WAIT
            books * 2 < lastBooks -> Decision.SHRUNK
            else -> Decision.WRITE
        }
    }
}

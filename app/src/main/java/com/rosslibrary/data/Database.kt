package com.rosslibrary.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import com.rosslibrary.find.Wishes
import com.rosslibrary.photo.BookIdentifier.Companion.workKey
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "books")
data class Book(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String,
    val publisher: String = "",
    val year: String = "",
    val isbn: String? = null,
    /** Scheda del catalogo SBN da cui viene il libro. */
    val bid: String? = null,
    val dewey: String = "",
    val deweyLabel: String = "",
    /** Vero finché il codice Dewey e la copertina non sono stati cercati, per esempio senza rete. */
    val pending: Boolean = true,
    val coverFile: String? = null,
    /** Copertina scelta o tolta dall'utente: la ricerca automatica non la tocca. */
    @ColumnInfo(defaultValue = "0") val ownCover: Boolean = false,
    /** Vero finché non si è cercata la copertina anche su Apple Books. */
    @ColumnInfo(defaultValue = "1") val coverPending: Boolean = true,
    val read: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    /** Quarta di copertina e da dove viene; senza provenienza l'ha scritta l'utente. */
    @ColumnInfo(defaultValue = "") val blurb: String = "",
    @ColumnInfo(defaultValue = "") val blurbSource: String = "",
    /** Parole chiave, una per riga. */
    @ColumnInfo(defaultValue = "") val tags: String = "",
    /** Vero finché quarta e parole chiave non sono state cercate. */
    @ColumnInfo(defaultValue = "1") val aboutPending: Boolean = true,
    /** Nella lista dei desideri: il libro non è ancora in casa. */
    @ColumnInfo(defaultValue = "0") val wished: Boolean = false,
    /** Da 1 a 5; zero: nessun voto. */
    @ColumnInfo(defaultValue = "0") val rating: Int = 0,
    @ColumnInfo(defaultValue = "") val notes: String = "",
    /** A chi è prestato; vuoto se è in casa. */
    @ColumnInfo(defaultValue = "") val lentTo: String = "",
    @ColumnInfo(defaultValue = "0") val lentAt: Long = 0,
    /** Quando è stato finito; zero se non si sa. */
    @ColumnInfo(defaultValue = "0") val readAt: Long = 0,
    /** Da consultare, come un dizionario: né letto né da leggere. */
    @ColumnInfo(defaultValue = "0") val reference: Boolean = false,
    /** L'utente ha già detto se è da consultare: non si propone più. */
    @ColumnInfo(defaultValue = "0") val referenceAsked: Boolean = false,
) {
    fun tagList(): List<String> = tags.split('\n').filter { it.isNotEmpty() }

    /** Se il titolo corretto è di un'altra opera, quarta e parole chiave di prima non valgono più. */
    fun renamed(title: String, author: String): Book {
        val b = copy(title = title, author = author)
        return if (workKey(title, author) == workKey(this.title, this.author)) b else b.copy(blurb = "", blurbSource = "", tags = "", aboutPending = true, coverPending = true)
    }
}

@Dao
interface BookDao {
    @Query("SELECT * FROM books")
    fun all(): Flow<List<Book>>

    @Query("SELECT * FROM books")
    suspend fun list(): List<Book>

    @Query("SELECT * FROM books WHERE pending = 1")
    suspend fun pending(): List<Book>

    /** Rimette in attesa i libri rimasti senza scaffale. */
    @Query("UPDATE books SET pending = 1 WHERE dewey = ''")
    suspend fun retryUnclassified()

    @Insert
    suspend fun insert(books: List<Book>)

    @Update
    suspend fun update(book: Book)

    @Transaction
    suspend fun add(incoming: List<Book>) {
        val change = Wishes.merge(list(), incoming)
        insert(change.insert)
        change.update.forEach { update(it) }
    }

    @Query("UPDATE books SET wished = 0, addedAt = :now WHERE id = :id")
    suspend fun bought(id: Long, now: Long)

    @Query("UPDATE books SET rating = :rating WHERE id = :id")
    suspend fun setRating(id: Long, rating: Int)

    @Query("UPDATE books SET notes = :notes WHERE id = :id")
    suspend fun setNotes(id: Long, notes: String)

    @Query("UPDATE books SET read = :read, readAt = :readAt, reference = 0, referenceAsked = 1 WHERE id = :id")
    suspend fun setRead(id: Long, read: Boolean, readAt: Long)

    /** La data di lettura resta: serve se l'utente ci ripensa. */
    @Query("UPDATE books SET reference = 1, referenceAsked = 1, read = 0 WHERE id IN (:ids)")
    suspend fun setReference(ids: List<Long>)

    @Query("UPDATE books SET referenceAsked = 1 WHERE id IN (:ids)")
    suspend fun referenceRefused(ids: List<Long>)

    @Query("UPDATE books SET lentTo = :to, lentAt = :since WHERE id = :id")
    suspend fun setLoan(id: Long, to: String, since: Long)

    /**
     * Un codice scelto dall'utente non viene mai sostituito da quello del catalogo, e una copertina già
     * trovata resta se quella nuova manca. Zero righe: nel frattempo il libro è cambiato o è stato tolto.
     */
    @Query(
        "UPDATE books SET dewey = CASE WHEN dewey = '' THEN :dewey ELSE dewey END, " +
            "deweyLabel = CASE WHEN dewey = '' OR dewey = :dewey THEN :label ELSE deweyLabel END, " +
            "coverFile = CASE WHEN ownCover = 1 THEN coverFile ELSE COALESCE(:cover, coverFile) END, pending = 0 WHERE id = :id AND title = :title AND author = :author",
    )
    suspend fun classified(id: Long, title: String, author: String, dewey: String, label: String, cover: String?): Int

    @Query("UPDATE books SET coverFile = :file, ownCover = 1 WHERE id = :id")
    suspend fun setCover(id: Long, file: String?)

    /** Torna alla ricerca automatica della copertina. */
    @Query("UPDATE books SET coverFile = NULL, ownCover = 0, coverPending = 1, pending = 1 WHERE id = :id")
    suspend fun askCover(id: Long)

    /** Copertina di Apple Books: solo se il libro non ne ha un'altra. */
    @Query(
        "UPDATE books SET coverFile = CASE WHEN ownCover = 0 AND coverFile IS NULL THEN :file ELSE coverFile END, coverPending = 0 " +
            "WHERE id = :id AND title = :title AND author = :author",
    )
    suspend fun coverFound(id: Long, title: String, author: String, file: String?)

    @Query("SELECT * FROM books WHERE coverFile IS NULL AND ownCover = 0 AND coverPending = 1 AND aboutPending = 0 AND pending = 0 ORDER BY addedAt DESC")
    suspend fun coverless(): List<Book>

    @Query("UPDATE books SET dewey = :dewey, deweyLabel = :label WHERE id = :id")
    suspend fun setDewey(id: Long, dewey: String, label: String)

    /** Prima i libri già classificati: lo scaffale dà le parole chiave migliori. */
    @Query("SELECT * FROM books WHERE aboutPending = 1 AND pending = 0 ORDER BY addedAt DESC")
    suspend fun aboutPending(): List<Book>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun get(id: Long): Book?

    /** Vale solo se nel frattempo l'utente non ha scritto niente di suo. */
    @Query("UPDATE books SET blurb = :blurb, blurbSource = :source, tags = :tags, aboutPending = :pending WHERE id = :id AND aboutPending = 1 AND title = :title AND author = :author")
    suspend fun aboutFound(id: Long, title: String, author: String, blurb: String, source: String, tags: String, pending: Boolean)

    @Query("UPDATE books SET blurb = :blurb, blurbSource = :source, tags = :tags, aboutPending = 0 WHERE id = :id")
    suspend fun setAbout(id: Long, blurb: String, source: String, tags: String)

    @Query("UPDATE books SET aboutPending = 1 WHERE id = :id")
    suspend fun askAbout(id: Long)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [Book::class], version = 6, autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6)])
abstract class LibraryDatabase : RoomDatabase() {
    abstract fun books(): BookDao

    companion object {
        fun open(context: Context) = Room.databaseBuilder(context, LibraryDatabase::class.java, "library.db").build()
    }
}

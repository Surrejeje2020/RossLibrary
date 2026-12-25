package com.rosslibrary.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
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
    val read: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
)

@Dao
interface BookDao {
    @Query("SELECT * FROM books")
    fun all(): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE pending = 1")
    suspend fun pending(): List<Book>

    /** Rimette in attesa i libri rimasti senza scaffale. */
    @Query("UPDATE books SET pending = 1 WHERE dewey = ''")
    suspend fun retryUnclassified()

    @Insert
    suspend fun insert(books: List<Book>)

    @Update
    suspend fun update(book: Book)

    @Query("UPDATE books SET read = :read WHERE id = :id")
    suspend fun setRead(id: Long, read: Boolean)

    /**
     * Un codice scelto dall'utente non viene mai sostituito da quello del catalogo, e una copertina già
     * trovata resta se quella nuova manca. Zero righe: nel frattempo il libro è cambiato o è stato tolto.
     */
    @Query(
        "UPDATE books SET dewey = CASE WHEN dewey = '' THEN :dewey ELSE dewey END, " +
            "deweyLabel = CASE WHEN dewey = '' OR dewey = :dewey THEN :label ELSE deweyLabel END, " +
            "coverFile = COALESCE(:cover, coverFile), pending = 0 WHERE id = :id AND title = :title AND author = :author",
    )
    suspend fun classified(id: Long, title: String, author: String, dewey: String, label: String, cover: String?): Int

    @Query("UPDATE books SET dewey = :dewey, deweyLabel = :label WHERE id = :id")
    suspend fun setDewey(id: Long, dewey: String, label: String)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [Book::class], version = 1)
abstract class LibraryDatabase : RoomDatabase() {
    abstract fun books(): BookDao

    companion object {
        fun open(context: Context) = Room.databaseBuilder(context, LibraryDatabase::class.java, "library.db").build()
    }
}

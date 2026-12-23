package com.rosslibrary

import android.app.Application
import com.rosslibrary.catalog.Classifier
import com.rosslibrary.catalog.Http
import com.rosslibrary.catalog.OpenLibrary
import com.rosslibrary.catalog.SbnCatalog
import com.rosslibrary.data.Library
import com.rosslibrary.data.LibraryDatabase
import com.rosslibrary.find.Finder
import com.rosslibrary.photo.BookIdentifier
import com.rosslibrary.photo.PhotoReader
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class RossLibraryApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val http = Http()
    private val openLibrary = OpenLibrary(http)

    val catalog = SbnCatalog(http)
    val reader by lazy { PhotoReader(this) }
    val identifier = BookIdentifier(catalog) { isbn -> openLibrary.byIsbn(isbn)?.record }
    val finder = Finder(http)
    val library by lazy {
        Library(LibraryDatabase.open(this).books(), Classifier(catalog, openLibrary), File(filesDir, "covers"), scope)
    }

    override fun onCreate() {
        super.onCreate()
        library.classifyPending()
    }
}

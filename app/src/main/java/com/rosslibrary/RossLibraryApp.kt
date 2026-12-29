package com.rosslibrary

import android.app.Application
import com.rosslibrary.catalog.Classifier
import com.rosslibrary.catalog.Http
import com.rosslibrary.catalog.OpenLibrary
import com.rosslibrary.catalog.SbnCatalog
import androidx.core.content.edit
import com.rosslibrary.catalog.AboutFinder
import com.rosslibrary.data.AutoBackup
import com.rosslibrary.data.CoverSearch
import com.rosslibrary.data.Library
import com.rosslibrary.data.LibraryDatabase
import com.rosslibrary.find.Finder
import com.rosslibrary.photo.BookIdentifier
import com.rosslibrary.photo.PhotoReader
import com.rosslibrary.update.UpdateManager
import com.rosslibrary.update.UpdateStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

class RossLibraryApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val http = Http()
    private val openLibrary = OpenLibrary(http)

    val catalog = SbnCatalog(http)
    val reader by lazy { PhotoReader(this) }
    val identifier = BookIdentifier(catalog) { isbn -> openLibrary.byIsbn(isbn)?.record }
    val finder = Finder(http)
    val classifier = Classifier(catalog, openLibrary)
    val library by lazy {
        Library(LibraryDatabase.open(this).books(), classifier, AboutFinder(http, openLibrary), File(filesDir, "covers"), scope)
    }

    val coverSearch by lazy { CoverSearch(this) }
    val autoBackup by lazy { AutoBackup(this, { library }, scope) }

    val updates by lazy { UpdateManager(this, OkHttpClient(), Json { ignoreUnknownKeys = true }, UpdateStore(this)) }

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            val prefs = getSharedPreferences("library", MODE_PRIVATE)
            if (prefs.getInt("classified_by", 0) != BuildConfig.VERSION_CODE) {
                library.retryUnclassified()
                prefs.edit { putInt("classified_by", BuildConfig.VERSION_CODE) }
            }
            library.classifyPending()
        }
        updates.onAppStart()
    }
}

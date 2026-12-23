package com.rosslibrary.update

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Ultimo controllo e ultima versione nota, conservati fra un avvio e l'altro. */
class UpdateStore(context: Context) {
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val check = MutableStateFlow(prefs.getLong(CHECK, 0).takeIf { it > 0 })
    private val latest = MutableStateFlow(prefs.getString(LATEST, null))

    val updateLastCheck: StateFlow<Long?> = check
    val updateLatestJson: StateFlow<String?> = latest

    /** [latestJson] null: nessuna release pubblicata. */
    fun setUpdateCheck(at: Long, latestJson: String?) {
        prefs.edit { putLong(CHECK, at).putString(LATEST, latestJson) }
        check.value = at
        latest.value = latestJson
    }

    private companion object {
        const val CHECK = "last_check"
        const val LATEST = "latest_json"
    }
}

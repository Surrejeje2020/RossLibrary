package com.rosslibrary.ui

import com.rosslibrary.update.UpdateError

/** Testi degli errori di aggiornamento. */
object UpdateText {
    fun error(e: UpdateError): String = when (e) {
        UpdateError.NETWORK -> "Download interrupted or no network. Try again: it resumes where it stopped."
        UpdateError.NO_SPACE -> "Not enough storage on the phone. Free up some space and try again."
        UpdateError.HASH -> "The downloaded file does not match the published hash: it was deleted and will not be installed."
        UpdateError.SIGNATURE -> "The APK is signed with a different key from the installed app: Android would reject the update."
        UpdateError.INVALID -> "The information about the new version is not valid."
        UpdateError.INSTALL -> "Installation failed."
        UpdateError.CANCELLED -> "Installation cancelled."
        UpdateError.UNSUPPORTED -> "The new version is not compatible with this phone."
    }

    /** 66 861 546 → "63.8 MB". */
    fun megabytes(bytes: Long): String = String.format(java.util.Locale.ENGLISH, "%.1f MB", bytes / 1_048_576.0)
}

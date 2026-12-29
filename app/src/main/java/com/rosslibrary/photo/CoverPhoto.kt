package com.rosslibrary.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

/** Apre una foto già dritta e con il lato lungo entro [maxSide]. L'immagine si può modificare. */
fun loadPhoto(context: Context, uri: Uri, maxSide: Int): Bitmap {
    val resolver = context.contentResolver
    fun open() = resolver.openInputStream(uri) ?: throw IOException("Photo not available")
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, size) }
    val options = BitmapFactory.Options().apply {
        inSampleSize = 1
        inMutable = true
        while (max(size.outWidth, size.outHeight) / inSampleSize > maxSide) inSampleSize *= 2
    }
    val bitmap = open().use { BitmapFactory.decodeStream(it, null, options) } ?: throw IOException("Photo not readable")
    return turned(bitmap, open().use { ExifInterface(it).rotationDegrees })
}

fun turned(bitmap: Bitmap, degrees: Int): Bitmap {
    if (degrees % 360 == 0) return bitmap
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees.toFloat()) }, true).also { if (it !== bitmap) bitmap.recycle() }
}

/** Ritaglio in frazioni dell'immagine, da 0 a 1. */
data class Crop(val left: Float = 0f, val top: Float = 0f, val right: Float = 1f, val bottom: Float = 1f) {
    enum class Grip { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, WHOLE }

    /** Sposta un angolo, o tutto il riquadro. Non esce dall'immagine e non si chiude. */
    fun drag(grip: Grip, dx: Float, dy: Float): Crop {
        if (grip == Grip.WHOLE) {
            val x = dx.coerceIn(-left, 1f - right)
            val y = dy.coerceIn(-top, 1f - bottom)
            return Crop(left + x, top + y, right + x, bottom + y)
        }
        val atLeft = grip == Grip.TOP_LEFT || grip == Grip.BOTTOM_LEFT
        val atTop = grip == Grip.TOP_LEFT || grip == Grip.TOP_RIGHT
        return Crop(
            if (atLeft) (left + dx).coerceIn(0f, right - MIN) else left,
            if (atTop) (top + dy).coerceIn(0f, bottom - MIN) else top,
            if (atLeft) right else (right + dx).coerceIn(left + MIN, 1f),
            if (atTop) bottom else (bottom + dy).coerceIn(top + MIN, 1f),
        )
    }

    companion object {
        const val MIN = 0.1f
    }
}

/** Il ritaglio come JPEG piccolo: basta per la scheda e pesa poco nella copia di sicurezza. */
fun coverJpeg(photo: Bitmap, crop: Crop): ByteArray {
    val from = Rect(
        (crop.left * photo.width).roundToInt(), (crop.top * photo.height).roundToInt(),
        (crop.right * photo.width).roundToInt(), (crop.bottom * photo.height).roundToInt(),
    )
    val scale = (COVER_SIDE.toFloat() / max(from.width(), from.height())).coerceAtMost(1f)
    val to = Rect(0, 0, (from.width() * scale).roundToInt().coerceAtLeast(1), (from.height() * scale).roundToInt().coerceAtLeast(1))
    val small = Bitmap.createBitmap(to.width(), to.height(), Bitmap.Config.ARGB_8888)
    Canvas(small).apply {
        // Il JPEG non ha la trasparenza: senza sfondo diventerebbe nera.
        drawColor(Color.WHITE)
        drawBitmap(photo, from, to, Paint(Paint.FILTER_BITMAP_FLAG))
    }
    return ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
}

private const val COVER_SIDE = 640

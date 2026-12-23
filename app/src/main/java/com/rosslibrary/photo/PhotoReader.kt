package com.rosslibrary.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Legge scritte e codici a barre sul telefono: la foto non viene inviata a nessuno. */
class PhotoReader(private val context: Context) {

    suspend fun read(uri: Uri): PhotoText = withContext(Dispatchers.Default) {
        val photo = load(uri)
        val ocr = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val codes = BarcodeScanning.getClient(BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_EAN_13).build())
        try {
            val barcodes = codes.process(InputImage.fromBitmap(photo, 0)).await().mapNotNull { it.rawValue }
            // I titoli sui dorsi sono girati: si legge la foto dritta e ruotata nei due versi.
            val lines = listOf(0, 90, 270).flatMap { rotation ->
                ocr.process(InputImage.fromBitmap(photo, rotation)).await().textBlocks.flatMap { it.lines }
                    .filter { abs(it.angle) <= MAX_TILT && it.boundingBox != null }
                    .map { l ->
                        val b = toPhoto(l.boundingBox!!, rotation, photo.width, photo.height)
                        TextLine(l.text, b.left, b.top, b.right, b.bottom, vertical = rotation != 0, confidence = l.confidence)
                    }
            }
            PhotoText(Layout.dropOverlaps(lines), barcodes)
        } finally {
            ocr.close()
            codes.close()
            photo.recycle()
        }
    }

    /** Dalle coordinate della foto ruotata in senso orario a quelle della foto dritta. */
    private fun toPhoto(b: Rect, rotation: Int, w: Int, h: Int) = when (rotation) {
        90 -> Rect(b.top, h - b.right, b.bottom, h - b.left)
        270 -> Rect(w - b.bottom, b.left, w - b.top, b.right)
        else -> b
    }

    private fun load(uri: Uri): Bitmap {
        val resolver = context.contentResolver
        fun open() = resolver.openInputStream(uri) ?: throw IOException("Photo not available")
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, size) }
        val options = BitmapFactory.Options().apply {
            inSampleSize = 1
            while (max(size.outWidth, size.outHeight) / inSampleSize > MAX_SIDE) inSampleSize *= 2
        }
        val bitmap = open().use { BitmapFactory.decodeStream(it, null, options) } ?: throw IOException("Photo not readable")
        val degrees = open().use { ExifInterface(it).rotationDegrees }
        if (degrees == 0) return bitmap
        val turned = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees.toFloat()) }, true)
        if (turned !== bitmap) bitmap.recycle()
        return turned
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(IOException(it.message, it)) }
        addOnCanceledListener { cont.cancel() }
    }

    private companion object {
        const val MAX_SIDE = 4200
        const val MAX_TILT = 30f
    }
}

package com.rosslibrary.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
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
            val first = ocr.lines(photo)
            // Il riconoscitore legge anche le scritte di lato, ma in un solo verso per foto. Coprendo quelle
            // già lette, una seconda lettura trova i dorsi scritti nel verso opposto.
            val second = if (first.any { it.isVertical }) ocr.lines(cover(photo, first)) else emptyList()
            val lines = (first + second).map { l ->
                val b = l.boundingBox!!
                TextLine(l.text, b.left, b.top, b.right, b.bottom, l.isVertical, l.confidence)
            }
            PhotoText(Layout.dropOverlaps(lines), barcodes)
        } finally {
            ocr.close()
            codes.close()
            photo.recycle()
        }
    }

    private suspend fun TextRecognizer.lines(image: Bitmap): List<Text.Line> =
        process(InputImage.fromBitmap(image, 0)).await().textBlocks.flatMap { it.lines }
            .filter { it.confidence >= MIN_CONFIDENCE && it.boundingBox != null }

    private val Text.Line.isVertical get() = abs(angle) in 45f..135f

    /** Copre le righe già lette. La foto originale non serve più: si disegna su quella, senza copiarla. */
    private fun cover(photo: Bitmap, lines: List<Text.Line>): Bitmap {
        val canvas = Canvas(photo)
        val paint = Paint().apply { color = Color.GRAY }
        for (l in lines) {
            val corners = l.cornerPoints ?: continue
            val path = Path()
            corners.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x.toFloat(), p.y.toFloat()) else path.lineTo(p.x.toFloat(), p.y.toFloat()) }
            path.close()
            canvas.drawPath(path, paint)
        }
        return photo
    }

    private fun load(uri: Uri): Bitmap {
        val resolver = context.contentResolver
        fun open() = resolver.openInputStream(uri) ?: throw IOException("Photo not available")
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, size) }
        val options = BitmapFactory.Options().apply {
            inSampleSize = 1
            inMutable = true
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
        const val MIN_CONFIDENCE = 0.5f
    }
}

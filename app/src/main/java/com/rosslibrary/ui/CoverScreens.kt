package com.rosslibrary.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rosslibrary.data.Book
import com.rosslibrary.photo.Crop
import com.rosslibrary.photo.loadPhoto
import com.rosslibrary.photo.turned
import java.io.IOException
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Che cosa fare con la copertina di un libro. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverSheet(book: Book, onCamera: () -> Unit, onGallery: () -> Unit, onOnline: () -> Unit, onAutomatic: () -> Unit, onRemove: () -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Yaru.Background) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 24.dp), Arrangement.spacedBy(12.dp)) {
            Text("Cover", color = Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            PrimaryButton("Take a photo", icon = AppIcons.Camera, onClick = onCamera)
            FlatButton("Choose a photo", icon = AppIcons.Image, onClick = onGallery)
            FlatButton("Search online", icon = AppIcons.Search, onClick = onOnline)
            Note("In the browser open the right picture, hold your finger on it, then share the image with RossLibrary.")
            if (book.ownCover) FlatButton("Use the automatic cover", icon = AppIcons.Library, onClick = onAutomatic)
            if (book.coverFile != null) FlatButton("Remove the cover", icon = AppIcons.Trash, onClick = onRemove)
        }
    }
}

private val cropSaver = listSaver<Crop, Float>({ listOf(it.left, it.top, it.right, it.bottom) }, { Crop(it[0], it[1], it[2], it[3]) })

/** Ritaglio della copertina. [onOther]: l'immagine arriva da un'altra app e potrebbe non essere per questo libro. */
@Composable
fun CropScreen(book: Book, uri: String, start: Crop, onOther: (() -> Unit)?, onUse: (Bitmap, Crop) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var turns by rememberSaveable(uri) { mutableIntStateOf(0) }
    var crop by rememberSaveable(uri, stateSaver = cropSaver) { mutableStateOf(start) }
    var failed by remember(uri) { mutableStateOf(false) }
    val photo by produceState<Bitmap?>(null, uri, turns) {
        value = try {
            withContext(Dispatchers.IO) { turned(loadPhoto(context, Uri.parse(uri), PHOTO_SIDE), turns * 90) }
        } catch (_: IOException) {
            failed = true
            null
        } catch (_: SecurityException) {
            failed = true
            null
        }
    }
    Column(Modifier.fillMaxSize()) {
        HeaderBar("Cover", start = { IconAction(AppIcons.Close, "Cancel", onClose) }, end = {
            IconAction(AppIcons.Rotate, "Rotate") {
                crop = start
                turns = (turns + 1) % 4
            }
        })
        val shown = photo
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            when {
                failed -> Text("This picture cannot be opened. Try another one.", Modifier.padding(28.dp), color = Yaru.Text, fontSize = 16.sp, textAlign = TextAlign.Center)
                shown == null -> CircularProgressIndicator(color = Yaru.Accent)
                else -> CropArea(shown, { crop }) { crop = it }
            }
        }
        Column(Modifier.navigationBarsPadding().padding(14.dp), Arrangement.spacedBy(10.dp)) {
            Note("Drag the corners to the edges of the cover. For “${book.title}”.")
            PrimaryButton("Use this cover", enabled = shown != null) { shown?.let { onUse(it, crop) } }
            if (onOther != null) FlatButton("Not for this book: add it to the library", onClick = onOther)
        }
    }
}

/** [crop] si legge solo mentre si disegna: trascinando non si ricompone la schermata. */
@Composable
private fun CropArea(photo: Bitmap, crop: () -> Crop, onCrop: (Crop) -> Unit) {
    val image = remember(photo) { photo.asImageBitmap() }
    val accent = Yaru.Accent
    // Margine: gli angoli restano lontani dai bordi dello schermo, dove Android ha i suoi gesti.
    Canvas(
        Modifier.fillMaxSize().padding(28.dp).semantics { contentDescription = "Cover to crop" }.pointerInput(photo) {
            var grip = Crop.Grip.WHOLE
            detectDragGestures(onDragStart = { at ->
                val area = fit(photo, Size(size.width.toFloat(), size.height.toFloat()))
                val r = onScreen(crop(), area)
                val corners = mapOf(Crop.Grip.TOP_LEFT to r.topLeft, Crop.Grip.TOP_RIGHT to r.topRight, Crop.Grip.BOTTOM_LEFT to r.bottomLeft, Crop.Grip.BOTTOM_RIGHT to r.bottomRight)
                val near = corners.minBy { (it.value - at).getDistance() }
                grip = if ((near.value - at).getDistance() < 48.dp.toPx() || !r.contains(at)) near.key else Crop.Grip.WHOLE
            }) { change, by ->
                change.consume()
                val area = fit(photo, Size(size.width.toFloat(), size.height.toFloat()))
                onCrop(crop().drag(grip, by.x / area.width, by.y / area.height))
            }
        },
    ) {
        val area = fit(photo, size)
        drawImage(image, dstOffset = IntOffset(area.left.toInt(), area.top.toInt()), dstSize = IntSize(area.width.toInt(), area.height.toInt()))
        val r = onScreen(crop(), area)
        val shade = Color.Black.copy(alpha = 0.6f)
        drawRect(shade, area.topLeft, Size(area.width, r.top - area.top))
        drawRect(shade, Offset(area.left, r.bottom), Size(area.width, area.bottom - r.bottom))
        drawRect(shade, Offset(area.left, r.top), Size(r.left - area.left, r.height))
        drawRect(shade, Offset(r.right, r.top), Size(area.right - r.right, r.height))
        drawRect(Color.White, r.topLeft, r.size, style = Stroke(2.dp.toPx()))
        for (c in listOf(r.topLeft, r.topRight, r.bottomLeft, r.bottomRight)) {
            drawCircle(Color.White, 11.dp.toPx(), c)
            drawCircle(accent, 9.dp.toPx(), c)
        }
    }
}

private fun fit(photo: Bitmap, space: Size): Rect {
    val scale = min(space.width / photo.width, space.height / photo.height)
    val w = photo.width * scale
    val h = photo.height * scale
    return Rect(Offset((space.width - w) / 2, (space.height - h) / 2), Size(w, h))
}

private fun onScreen(c: Crop, area: Rect) =
    Rect(area.left + c.left * area.width, area.top + c.top * area.height, area.left + c.right * area.width, area.top + c.bottom * area.height)

private const val PHOTO_SIDE = 2000

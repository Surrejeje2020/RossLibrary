package com.rosslibrary.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Icone lineari semplici (stile GNOME), viewBox 24×24, come in RossWeather. */
object AppIcons {
    private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0"

    private fun line(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            for (p in paths) {
                addPath(
                    pathData = addPathNodes(p),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Back = line("back", "M15 18l-6-6 6-6")
    val Close = line("close", "M6 6l12 12M18 6L6 18")
    val Search = line("search", circle(11f, 11f, 7f), "M20 20l-4-4")
    val Info = line("info", circle(12f, 12f, 9f), "M12 11v5.5M12 7.5v.01")
    val Plus = line("plus", "M12 5v14M5 12h14")
    val Camera = line("camera", "M4 7.5h3.5L9.5 5h5l2 2.5H20a1 1 0 0 1 1 1V18a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V8.5a1 1 0 0 1 1-1z", circle(12f, 13f, 3.5f))
    val Image = line("image", "M4 5h16v14H4zM4 16l4.5-4.5 4 4 2.5-2.5 5 4.5", circle(15.5f, 9f, 1.2f))
    val Edit = line("edit", "M4 20l1-4L16.5 4.5l3 3L8 19l-4 1z")
    val Trash = line("trash", "M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3")
    val Rotate = line("rotate", "M20 12a8 8 0 1 1-2.6-5.9L20 8.5M20 3.5v5h-5")
    val Barcode = line("barcode", "M4 6v12M8 6v12M11.5 6v12M16 6v12M20 6v12")
    val Lend = line("lend", "M4 12h15M13 6l6 6-6 6")
    val Chat = line("chat", "M4 5h16v11h-8l-4.5 4V16H4z")
    private const val STAR = "M12 3.5l2.6 5.4 5.9.8-4.3 4.1 1.1 5.9L12 16.8l-5.3 2.9 1.1-5.9L3.5 9.7l5.9-.8z"
    val Star = line("star", STAR)
    val StarFull: ImageVector = ImageVector.Builder("star-full", 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(STAR), fill = SolidColor(Color.Black)).build()
    val Library = line("library", "M4 4h4v15H4zM8 7h4v12H8zM13.5 7.8l3.8-1.2 3.6 11.4-3.8 1.2zM3 22h18")
}

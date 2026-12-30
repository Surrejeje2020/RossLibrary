package com.rosslibrary.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val CardShape = RoundedCornerShape(12.dp)
private val ControlShape = RoundedCornerShape(10.dp)

/** Barra del titolo di Yaru: titolo al centro, un comando per lato. */
@Composable
fun HeaderBar(title: String, start: (@Composable () -> Unit)? = null, end: (@Composable () -> Unit)? = null, side: Dp = 48.dp) {
    Column(Modifier.background(Yaru.Surface)) {
        Row(Modifier.statusBarsPadding().fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(side), Alignment.CenterStart) { start?.invoke() }
            Text(
                title, Modifier.weight(1f).semantics { heading() }, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Yaru.Text,
            )
            Row(Modifier.width(side), Arrangement.End) { end?.invoke() }
        }
        HorizontalDivider(color = Yaru.Border)
    }
}

@Composable
fun IconAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(ControlShape).clickable(role = Role.Button, onClick = onClick), Alignment.Center) {
        Icon(icon, label, Modifier.size(22.dp), tint = Yaru.Text)
    }
}

/** Elenco GNOME: righe in un riquadro arrotondato, separate da una linea. */
@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(CardShape).background(Yaru.Surface).border(1.dp, Yaru.Border, CardShape), content = content)
}

@Composable
fun RowDivider() = HorizontalDivider(color = Yaru.Border)

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) =
    AppButton(text, if (enabled) Yaru.AccentButton else Yaru.Border, if (enabled) Yaru.OnAccent else Yaru.TextSecondary, modifier, icon, enabled, onClick)

@Composable
fun FlatButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) =
    AppButton(text, Yaru.Border, Yaru.Text, modifier, icon, true, onClick)

@Composable
private fun AppButton(text: String, back: Color, fore: Color, modifier: Modifier, icon: ImageVector?, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(ControlShape).background(back).clickable(enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 50.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, null, Modifier.size(20.dp), tint = fore) }
        Text(text, color = fore, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun Segments(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(modifier.fillMaxWidth().clip(ControlShape).background(Yaru.Border).padding(3.dp).selectableGroup()) {
        options.forEachIndexed { i, text ->
            val on = i == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (on) Yaru.Surface else Color.Transparent)
                    .selectable(on, role = Role.Tab) { onSelect(i) }.heightIn(min = 44.dp),
                Alignment.Center,
            ) { Text(text, color = Yaru.Text, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, fontSize = 15.sp) }
        }
    }
}

/** Come [Segments], ma ogni voce è larga quanto il suo testo: se non ci stanno tutte la riga scorre di lato. */
@Composable
fun ScrollingSegments(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val scroll = rememberScrollState()
    // La voce scelta resta in vista anche quando la sceglie l'app.
    LaunchedEffect(selected, scroll.maxValue) {
        if (scroll.maxValue in 1 until Int.MAX_VALUE) scroll.animateScrollTo(scroll.maxValue * selected / options.lastIndex)
    }
    BoxWithConstraints(modifier.fillMaxWidth().clip(ControlShape).background(Yaru.Border)) {
        Row(Modifier.horizontalScroll(scroll).widthIn(min = maxWidth).padding(3.dp).selectableGroup(), Arrangement.SpaceBetween) {
            options.forEachIndexed { i, text ->
                val on = i == selected
                Box(
                    Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) Yaru.Surface else Color.Transparent)
                        .selectable(on, role = Role.Tab) { onSelect(i) }.heightIn(min = 44.dp).padding(horizontal = 9.dp),
                    Alignment.Center,
                ) { Text(text, color = Yaru.Text, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, fontSize = 15.sp, maxLines = 1) }
            }
        }
    }
}

@Composable
fun Tag(text: String, accent: Boolean) {
    Text(
        text,
        Modifier.clip(RoundedCornerShape(20.dp)).background(if (accent) Yaru.Accent.copy(alpha = 0.15f) else Yaru.Border).padding(horizontal = 10.dp, vertical = 4.dp),
        color = if (accent) Yaru.AccentText else Yaru.Text, fontSize = 13.sp, maxLines = 1,
    )
}

@Composable
fun Field(
    value: String, label: String, modifier: Modifier = Modifier, search: Boolean = false, number: Boolean = false,
    error: String? = null, lines: Int = 1, onChange: (String) -> Unit,
) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth(), singleLine = lines == 1, maxLines = lines, shape = ControlShape, label = { Text(label) }, isError = error != null,
        supportingText = error?.let { { Text(it) } },
        leadingIcon = if (search) { { Icon(AppIcons.Search, null, Modifier.size(20.dp), tint = Yaru.TextSecondary) } } else null,
        trailingIcon = if (search && value.isNotEmpty()) { { IconAction(AppIcons.Close, "Clear") { onChange("") } } } else null,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text,
            imeAction = if (search) ImeAction.Search else if (lines > 1) ImeAction.Default else ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Yaru.Surface, unfocusedContainerColor = Yaru.Surface, errorContainerColor = Yaru.Surface,
            unfocusedBorderColor = Yaru.Border, focusedLabelColor = Yaru.AccentText,
        ),
    )
}

private val coverColors = listOf(0xFF772953, 0xFF0E8420, 0xFF335280, 0xFFA13905, 0xFF4B6169, 0xFF7764D8).map { Color(it) }

/** Copertina, oppure una rilegatura in tela con titolo e autore. */
@Composable
fun Cover(title: String, author: String, file: File?, large: Boolean = false) {
    val image by produceState<ImageBitmap?>(null, file) {
        value = file?.let { withContext(Dispatchers.IO) { BitmapFactory.decodeFile(it.path)?.asImageBitmap() } }
    }
    val shape = RoundedCornerShape(4.dp)
    val size = if (large) Modifier.size(92.dp, 132.dp) else Modifier.size(42.dp, 60.dp)
    val shown = image
    val scale = LocalDensity.current.fontScale
    if (shown != null) {
        Image(shown, null, size.clip(shape), contentScale = ContentScale.Crop)
    } else {
        val gold = Color(0xFFF7E3B5)
        // Misure fisse: il disegno deve stare nella copertina anche con i caratteri di sistema ingranditi.
        fun fixed(points: Float) = (points / scale).sp
        val main = title.substringBefore(": ")
        // Il titolo è già scritto accanto: per chi ascolta lo schermo sarebbe un doppione.
        Box(size.clip(shape).background(coverColors[(title.length + author.length) % coverColors.size]).clearAndSetSemantics {}) {
            Box(Modifier.fillMaxHeight().width(if (large) 7.dp else 3.dp).background(Color.Black.copy(alpha = 0.22f)))
            Column(
                Modifier.fillMaxSize().padding(start = if (large) 13.dp else 6.dp, top = if (large) 7.dp else 3.dp, end = if (large) 6.dp else 3.dp, bottom = if (large) 7.dp else 3.dp)
                    .border(if (large) 1.dp else 0.5.dp, gold.copy(alpha = 0.7f)).padding(if (large) 6.dp else 1.5.dp),
                Arrangement.SpaceBetween, Alignment.CenterHorizontally,
            ) {
                val longest = main.split(' ').maxOf { it.length }
                val points = if (large) (if (longest > 10) 9f else if (longest > 9) 10f else if (longest > 8 || main.length > 40) 11f else 13f) else if (longest > 8) 4.8f else if (longest > 7) 5.7f else 6.5f
                Text(
                    main, color = gold, fontWeight = FontWeight.Bold, fontSize = fixed(points), lineHeight = fixed(points * 1.15f), textAlign = TextAlign.Center,
                    maxLines = 5, overflow = TextOverflow.Ellipsis,
                )
                if (large && author.isNotEmpty()) Text(author, color = gold, fontSize = fixed(9f), lineHeight = fixed(10.5f), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun TwoLines(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, color = Yaru.Text, fontWeight = FontWeight.Medium, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (detail.isNotEmpty()) Text(detail, color = Yaru.TextSecondary, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier) = Text(text, modifier.padding(horizontal = 4.dp), color = Yaru.TextSecondary, fontSize = 14.sp)

fun joinDetails(vararg parts: String) = parts.filter { it.isNotBlank() }.joinToString(" · ")

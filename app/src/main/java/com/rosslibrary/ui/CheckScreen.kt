package com.rosslibrary.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rosslibrary.catalog.CatalogRecord
import com.rosslibrary.data.Book

/** Le risposte a "ce l'ho già?". */
@Composable
fun ColumnScope.CheckAnswers(
    answers: List<Answer>, onAdd: (CatalogRecord, wished: Boolean) -> Unit, onBought: (Book) -> Unit, onSearch: (Answer) -> Unit, onAnother: () -> Unit,
) {
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp), Arrangement.spacedBy(12.dp)) {
        for (a in answers) ListCard {
            Column(Modifier.padding(14.dp), Arrangement.spacedBy(10.dp)) {
                val own = a.own
                val r = a.found.record
                Text(
                    when {
                        own != null && !own.wished -> "Yes, you have it"
                        own != null -> "No, but it is on your wishlist"
                        r != null -> "No, you don’t have it"
                        else -> "I can’t tell"
                    },
                    color = if (own != null) Yaru.AccentText else Yaru.Text, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                )
                TwoLines(own?.title ?: r?.title ?: a.found.seenText, joinDetails(own?.author ?: r?.author.orEmpty(), own?.publisher ?: r?.publisher.orEmpty(), own?.year ?: r?.year.orEmpty()))
                when {
                    own != null && !own.wished -> {
                        if (!a.sameEdition) Note("Yours may be a different edition from this one.")
                        if (own.lentTo.isNotEmpty()) Note("You lent it to ${own.lentTo} on ${day(own.lentAt)}.")
                    }
                    own != null -> PrimaryButton("I’m getting it: move to library") { onBought(own) }
                    r != null -> {
                        if (!a.found.sure) Note("Not sure about the title: read “${a.found.seenText}”.")
                        Note("If you have it under another title, for example in another language, the app cannot tell.")
                        PrimaryButton("Add to wishlist") { onAdd(r, true) }
                        FlatButton("Add to library") { onAdd(r, false) }
                    }
                    else -> {
                        Note("The title was not recognised. Photograph the barcode on the back, or look for it yourself.")
                        FlatButton("Search the catalogue", icon = AppIcons.Search) { onSearch(a) }
                    }
                }
            }
        }
    }
    PrimaryButton("Check another book", Modifier.navigationBarsPadding().padding(14.dp), icon = AppIcons.Camera, onClick = onAnother)
}

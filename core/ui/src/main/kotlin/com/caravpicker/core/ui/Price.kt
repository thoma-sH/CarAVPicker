package com.caravpicker.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import java.text.NumberFormat
import java.util.Locale

// Making a NumberFormat is slow, and every row of a list shows a price, so one is made and reused.
private val dollars = NumberFormat.getCurrencyInstance(Locale.US)

fun formatPrice(priceCents: Int): String = dollars.format(priceCents / 100.0)

/**
 * A price in amber. [each] marks a speaker or tweeter priced per driver instead of per pair, and
 * [perFoot] marks wire sold by the foot.
 */
@Composable
fun PriceText(
    priceCents: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    each: Boolean = false,
    perFoot: Boolean = false,
) {
    val text = when {
        perFoot -> stringResource(R.string.price_per_foot, formatPrice(priceCents))
        each -> stringResource(R.string.price_each, formatPrice(priceCents))
        else -> formatPrice(priceCents)
    }
    Text(
        text = text,
        modifier = modifier,
        style = style.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.primary,
    )
}

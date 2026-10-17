package com.caravpicker.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import java.text.NumberFormat
import java.util.Locale

fun formatPrice(priceCents: Int): String =
    NumberFormat.getCurrencyInstance(Locale.US).format(priceCents / 100.0)

/** A price in amber. [each] marks a speaker or tweeter priced per driver instead of per pair. */
@Composable
fun PriceText(
    priceCents: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    each: Boolean = false,
) {
    Text(
        text = if (each) stringResource(R.string.price_each, formatPrice(priceCents)) else formatPrice(priceCents),
        modifier = modifier,
        style = style.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.primary,
    )
}

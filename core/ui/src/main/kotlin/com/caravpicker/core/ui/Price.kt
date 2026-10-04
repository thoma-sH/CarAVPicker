package com.caravpicker.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import java.text.NumberFormat
import java.util.Locale

fun formatPrice(priceCents: Int): String =
    NumberFormat.getCurrencyInstance(Locale.US).format(priceCents / 100.0)

/** Whole dollars rounded to the nearest $10, for estimates like "$580". */
fun formatRoughPrice(priceCents: Int): String =
    NumberFormat.getCurrencyInstance(Locale.US)
        .apply { maximumFractionDigits = 0 }
        .format((priceCents + 500) / 1000 * 10)

@Composable
fun PriceText(
    priceCents: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
) {
    Text(
        text = formatPrice(priceCents),
        modifier = modifier,
        style = style.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.primary,
    )
}

package com.caravpicker.core.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.caravpicker.core.domain.StoreRating
import java.text.NumberFormat
import java.util.Locale

/** "4.8", always one decimal so a column of ratings lines up. */
fun formatStars(stars: Double): String = String.format(Locale.US, "%.1f", stars)

fun formatCount(count: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(count)

/** An amber star, then [text]. Sized to sit beside body text. */
@Composable
fun StarLabel(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodySmall,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(R.drawable.ic_star),
            contentDescription = null,
            modifier = Modifier.padding(end = 3.dp).size(14.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = text,
            style = style.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "4.8 (262)" for a parts list row. */
@Composable
fun RatingText(rating: StoreRating, modifier: Modifier = Modifier) {
    StarLabel("${formatStars(rating.stars)} (${formatCount(rating.count)})", modifier)
}

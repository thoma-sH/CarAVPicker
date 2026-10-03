package com.caravpicker.core.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.caravpicker.core.domain.Fit

@Composable
fun FitBadge(fit: Fit, modifier: Modifier = Modifier) {
    val color = fit.color()
    Text(
        text = stringResource(
            when (fit) {
                Fit.Great -> R.string.fit_great
                Fit.Okay -> R.string.fit_okay
                Fit.Poor -> R.string.fit_poor
                Fit.NoFit -> R.string.fit_no_fit
            },
        ).uppercase(),
        modifier = modifier
            .border(1.dp, color, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = 6.dp, vertical = 1.dp),
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 1,
    )
}

@Composable
fun Fit.color(): Color = when (this) {
    Fit.Great -> MaterialTheme.colorScheme.tertiary
    Fit.Okay -> MaterialTheme.colorScheme.primary
    Fit.Poor, Fit.NoFit -> MaterialTheme.colorScheme.error
}

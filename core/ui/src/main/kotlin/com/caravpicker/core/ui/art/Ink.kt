package com.caravpicker.core.ui.art

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.sp

// Every drawing uses the same few inks: structure in quiet grays, the thing to look at in amber,
// and red only when something is going wrong.

internal class Ink(
    val faint: Color,
    val mid: Color,
    val line: Color,
    val accent: Color,
    val warn: Color,
    val good: Color,
    val label: TextStyle,
)

@Composable
internal fun rememberInk(): Ink {
    val colors = MaterialTheme.colorScheme
    val label = MaterialTheme.typography.labelSmall
    return remember(colors, label) {
        Ink(
            faint = colors.outline,
            mid = lerp(colors.outline, colors.onSurfaceVariant, 0.45f),
            line = colors.onSurfaceVariant,
            accent = colors.primary,
            warn = colors.error,
            good = colors.tertiary,
            label = label.copy(color = colors.onSurfaceVariant, letterSpacing = 1.4.sp),
        )
    }
}

/** A point given as fractions of the canvas, so drawings scale with their frame. */
internal fun DrawScope.at(x: Float, y: Float) = Offset(x * size.width, y * size.height)

internal fun Path.moveTo(point: Offset) = moveTo(point.x, point.y)

internal fun Path.lineTo(point: Offset) = lineTo(point.x, point.y)

internal fun DrawScope.dashes() = PathEffect.dashPathEffect(floatArrayOf(6f * density, 5f * density))

/**
 * Draws [text] vertically centered on [anchor]. [align] places it sideways: 0 puts its left edge
 * on the anchor, 0.5 its middle and 1 its right edge.
 */
internal fun DrawScope.label(
    measurer: TextMeasurer,
    text: String,
    style: TextStyle,
    anchor: Offset,
    align: Float = 0f,
) {
    val layout = measurer.measure(text, style)
    drawText(layout, topLeft = Offset(anchor.x - layout.size.width * align, anchor.y - layout.size.height / 2f))
}

/** Lets screen readers describe a drawing in one sentence. */
internal fun Modifier.described(text: String) = semantics { contentDescription = text }

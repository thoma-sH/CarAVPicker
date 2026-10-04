package com.caravpicker.core.ui.art

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caravpicker.core.ui.R
import kotlin.math.roundToInt
import kotlin.math.sin

private const val SEGMENTS = 12

/** Each lit segment is 1.5 dB, so the 6 dB gap shows up as twice as many lights. */
private fun litFor(db: Double) = ((db - 79.0) / 1.5).roundToInt()

/**
 * Two speakers on the same single watt, each with a level meter. The more sensitive one plays
 * louder from the same power.
 */
@Composable
fun SensitivityArt(modifier: Modifier = Modifier) {
    val ink = rememberInk()
    val measurer = rememberTextMeasurer()
    val sameWatt = stringResource(R.string.art_same_watt)
    val description = stringResource(R.string.art_sensitivity)
    val flicker by rememberInfiniteTransition(label = "meter").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "flicker",
    )
    Canvas(modifier.described(description)) {
        label(measurer, sameWatt, ink.label, at(0.5f, 0.07f), align = 0.5f)
        meter(ink, measurer, centerX = 0.3f, db = 85.0, bounce = sin(flicker * 6.283f) * 0.6f)
        meter(ink, measurer, centerX = 0.7f, db = 91.0, bounce = sin(flicker * 6.283f + 1.7f) * 0.6f)
    }
}

private fun DrawScope.meter(ink: Ink, measurer: TextMeasurer, centerX: Float, db: Double, bounce: Float) {
    val lit = (litFor(db) + bounce).roundToInt().coerceIn(0, SEGMENTS)
    val top = 0.15f
    val bottom = 0.64f
    val gap = 2.dp.toPx()
    val segmentHeight = ((bottom - top) * size.height - gap * (SEGMENTS - 1)) / SEGMENTS
    val width = 0.16f * size.width
    repeat(SEGMENTS) { index ->
        val y = bottom * size.height - (index + 1) * segmentHeight - index * gap
        val color = when {
            index >= lit -> ink.faint
            index >= SEGMENTS - 2 -> ink.warn
            else -> ink.accent
        }
        drawRoundRect(color, Offset(centerX * size.width - width / 2, y), Size(width, segmentHeight), CornerRadius(2.dp.toPx()))
    }
    val speaker = at(centerX, 0.77f)
    drawCircle(ink.line, 0.085f * size.height, speaker, style = Stroke(2.dp.toPx()))
    drawCircle(ink.mid, 0.045f * size.height, speaker, style = Stroke(1.5.dp.toPx()))
    label(measurer, "${db.roundToInt()} dB", ink.label.copy(color = ink.accent, fontSize = 15.sp), at(centerX, 0.94f), align = 0.5f)
}

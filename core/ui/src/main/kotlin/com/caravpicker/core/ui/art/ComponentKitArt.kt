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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.caravpicker.core.ui.R

/**
 * A component set laid out flat: the amp's signal goes into the crossover, which sends the
 * highs to the tweeter and the lows to the woofer. More parts, more wiring.
 */
@Composable
fun ComponentKitArt(modifier: Modifier = Modifier) {
    val ink = rememberInk()
    val measurer = rememberTextMeasurer()
    val labels = listOf(R.string.art_from_amp, R.string.art_crossover, R.string.art_tweeter, R.string.art_woofer)
        .map { stringResource(it) }
    val description = stringResource(R.string.art_component_kit)
    val flow by rememberInfiniteTransition(label = "signal").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing)),
        label = "flow",
    )
    Canvas(modifier.described(description)) {
        val round = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val crossover = at(0.36f, 0.62f)
        val tweeter = at(0.72f, 0.24f)
        val woofer = at(0.74f, 0.66f)

        val input = Path().apply {
            moveTo(at(0.03f, 0.62f))
            lineTo(crossover - Offset(0.08f * size.width, 0f))
        }
        val tweeterRadius = 0.07f * size.height
        val wooferRadius = 0.16f * size.height
        // Each wire runs from the crossover's edge to the edge of its driver.
        val highs = curve(crossover + Offset(0.08f * size.width, -0.06f * size.height), tweeter - Offset(tweeterRadius, 0f))
        val lows = curve(crossover + Offset(0.08f * size.width, 0.04f * size.height), woofer - Offset(wooferRadius, 0f))
        listOf(input, highs, lows).forEach { drawPath(it, ink.mid, style = round) }
        travel(input, flow, ink.line)
        travel(highs, flow, ink.accent)
        travel(lows, flow, ink.line)

        val box = Size(0.16f * size.width, 0.2f * size.height)
        drawRoundRect(ink.line, crossover - Offset(box.width / 2, box.height / 2), box, CornerRadius(4.dp.toPx()), style = round)
        drawCircle(ink.accent, tweeterRadius, tweeter, style = round)
        drawCircle(ink.accent, 0.03f * size.height, tweeter)
        drawCircle(ink.line, wooferRadius, woofer, style = round)
        drawCircle(ink.mid, 0.09f * size.height, woofer, style = Stroke(1.5.dp.toPx()))

        label(measurer, labels[0], ink.label, at(0.03f, 0.52f))
        label(measurer, labels[1], ink.label, at(0.36f, 0.84f), align = 0.5f)
        label(measurer, labels[2], ink.label.copy(color = ink.accent), at(0.72f, 0.06f), align = 0.5f)
        label(measurer, labels[3], ink.label, at(0.74f, 0.94f), align = 0.5f)
    }
}

private fun curve(from: Offset, to: Offset) = Path().apply {
    moveTo(from)
    cubicTo(from.x + (to.x - from.x) * 0.5f, from.y, from.x + (to.x - from.x) * 0.5f, to.y, to.x, to.y)
}

/** A few dots riding along [path] to show which way the signal goes. */
private fun DrawScope.travel(path: Path, progress: Float, color: Color) {
    val measure = PathMeasure().apply { setPath(path, false) }
    repeat(2) { dot ->
        val position = measure.getPosition(((progress + dot / 2f) % 1f) * measure.length)
        drawCircle(color, 2.5.dp.toPx(), position)
    }
}

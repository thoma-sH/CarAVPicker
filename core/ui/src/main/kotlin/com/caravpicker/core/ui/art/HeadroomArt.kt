package com.caravpicker.core.ui.art

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.caravpicker.core.domain.Loudness
import com.caravpicker.core.domain.PowerSource
import com.caravpicker.core.ui.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

// How far each power source can swing the music, as a share of the drawing's height.
private const val AMP_LIMIT = 0.9f
private const val HEAD_UNIT_LIMIT = 0.45f

/**
 * A few seconds of music between two power limits: the head unit's, and an amp's well above it.
 * Where a peak needs more than the power source can make, it gets cut flat and turns red, and
 * the part it lost shows faintly above. That's clipping.
 */
@Composable
fun HeadroomArt(power: PowerSource, loudness: Loudness, modifier: Modifier = Modifier) {
    val ink = rememberInk()
    val measurer = rememberTextMeasurer()
    val ampLabel = stringResource(R.string.art_amp)
    val headUnitLabel = stringResource(R.string.art_head_unit)
    val clippingLabel = stringResource(R.string.art_clipping)
    val ceiling by animateFloatAsState(
        targetValue = if (power == PowerSource.Amplifier) AMP_LIMIT else HEAD_UNIT_LIMIT,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 110f),
        label = "ceiling",
    )
    val level by animateFloatAsState(
        targetValue = when (loudness) {
            Loudness.Background -> 0.3f
            Loudness.TurnedUp -> 0.5f
            Loudness.Loud -> 1f
        },
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 110f),
        label = "level",
    )
    val scroll by rememberInfiniteTransition(label = "music").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "scroll",
    )
    // Only loud listening outruns a head unit; everything else fits under its limit.
    val description = stringResource(
        if (power == PowerSource.HeadUnit && loudness == Loudness.Loud) R.string.art_headroom_clipping else R.string.art_headroom_clean,
    )

    Canvas(modifier.described(description)) {
        val middle = size.height * 0.5f
        val reach = size.height * 0.42f
        val left = size.width * 0.27f
        val stroke = 2.dp.toPx()

        drawLine(ink.faint, Offset(left, middle), Offset(size.width, middle), 1.dp.toPx())
        limit(AMP_LIMIT, ampLabel, active = power == PowerSource.Amplifier, left, middle, reach, ink, measurer)
        limit(HEAD_UNIT_LIMIT, headUnitLabel, active = power == PowerSource.HeadUnit, left, middle, reach, ink, measurer)

        // Walk across the drawing: the wave is cut at the ceiling, the lost tops are kept aside.
        val wave = Path()
        val lost = Path()
        val flats = mutableListOf<Pair<Offset, Offset>>()
        var flatStart: Offset? = null
        var previous: Offset? = null
        val step = 1.5.dp.toPx()
        var x = left
        while (x <= size.width) {
            val wanted = music((x - left) / (size.width - left) + scroll) * level
            val point = Offset(x, middle - wanted.coerceIn(-ceiling, ceiling) * reach)
            if (previous == null) wave.moveTo(point.x, point.y) else wave.lineTo(point.x, point.y)
            if (abs(wanted) > ceiling) {
                if (flatStart == null) {
                    flatStart = Offset(previous?.x ?: x, point.y)
                    lost.moveTo(flatStart.x, flatStart.y)
                }
                lost.lineTo(x, middle - wanted * reach)
            } else if (flatStart != null) {
                lost.lineTo(point.x, point.y)
                flats += flatStart to Offset(x, flatStart.y)
                flatStart = null
            }
            previous = point
            x += step
        }
        flatStart?.let { flats += it to Offset(size.width, it.y) }

        drawPath(lost, ink.warn.copy(alpha = 0.55f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
        drawPath(wave, ink.accent, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        flats.forEach { (start, end) -> drawLine(ink.warn, start, end, stroke * 1.6f, StrokeCap.Round) }
        if (flats.isNotEmpty()) {
            label(
                measurer, clippingLabel, ink.label.copy(color = ink.warn),
                Offset(left - 10.dp.toPx(), middle - HEAD_UNIT_LIMIT * reach + 14.dp.toPx()),
                align = 1f,
            )
        }
    }
}

/** One power source's limit: dashed lines above and below center, named in the left margin. */
private fun DrawScope.limit(
    share: Float,
    name: String,
    active: Boolean,
    left: Float,
    middle: Float,
    reach: Float,
    ink: Ink,
    measurer: TextMeasurer,
) {
    val color = if (active) ink.line else ink.faint
    listOf(-1f, 1f).forEach { side ->
        val y = middle + side * share * reach
        drawLine(color, Offset(left, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = dashes())
    }
    val labelColor = if (active) ink.line else ink.mid
    label(measurer, name, ink.label.copy(color = labelColor), Offset(left - 10.dp.toPx(), middle - share * reach), align = 1f)
}

/** Something with a beat: two tones under a slow swell. It loops every 1.0 and peaks at about 0.86. */
private fun music(t: Float): Float {
    val beat = t * 18 * PI
    val swell = 0.45 + 0.55 * abs(sin(t * 2 * PI + 0.6))
    return ((0.75 * sin(beat) + 0.25 * sin(3 * beat + 1.0)) * swell).toFloat()
}

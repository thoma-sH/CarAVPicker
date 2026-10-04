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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.caravpicker.core.ui.R
import kotlin.math.floor

private const val VISIBLE_BARS = 18

/** Bar heights for one loop, as a share of the way from the floor to the peak line. */
private val levels = floatArrayOf(
    0.38f, 0.44f, 0.36f, 0.42f, 0.9f, 0.4f, 0.35f, 0.43f, 0.39f, 0.45f, 0.37f,
    0.72f, 0.41f, 0.36f, 0.44f, 0.38f, 0.42f, 0.97f, 0.4f, 0.37f, 0.43f, 0.39f,
)

/**
 * Power over a few seconds, as level bars. Most of the music sits under the RMS line, what a
 * speaker handles all day. Now and then a hit reaches toward the peak line, and only briefly.
 */
@Composable
fun PowerBarsArt(modifier: Modifier = Modifier) {
    val ink = rememberInk()
    val measurer = rememberTextMeasurer()
    val rmsLabel = stringResource(R.string.art_rms)
    val peakLabel = stringResource(R.string.art_peak)
    val description = stringResource(R.string.art_power_bars)
    val scroll by rememberInfiniteTransition(label = "time").animateFloat(
        initialValue = 0f,
        targetValue = levels.size.toFloat(),
        animationSpec = infiniteRepeatable(tween(levels.size * 320, easing = LinearEasing)),
        label = "scroll",
    )
    Canvas(modifier.described(description)) {
        val left = 0.16f * size.width
        val floorY = 0.88f * size.height
        val peakY = 0.12f * size.height
        val rmsShare = 0.47f
        val rmsY = floorY - rmsShare * (floorY - peakY)
        val gap = 8.dp.toPx()

        drawLine(ink.faint, Offset(left, floorY), Offset(size.width, floorY), 1.dp.toPx())
        drawLine(ink.mid, Offset(left, peakY), Offset(size.width, peakY), 1.5.dp.toPx(), pathEffect = dashes())

        // The bars slide left one slot at a time; the loop repeats after every level is shown.
        val slot = (size.width - left) / VISIBLE_BARS
        val first = floor(scroll).toInt()
        val offset = scroll - first
        val barWidth = slot * 0.56f
        val corner = CornerRadius(2.dp.toPx())
        clipRect(left = left) {
            for (i in 0..VISIBLE_BARS) {
                val x = left + (i - offset) * slot + (slot - barWidth) / 2
                val top = floorY - levels[(first + i) % levels.size] * (floorY - peakY)
                val steadyTop = maxOf(top, rmsY)
                drawRoundRect(ink.accent, Offset(x, steadyTop), Size(barWidth, floorY - steadyTop), corner)
                if (top < rmsY) drawRoundRect(ink.warn, Offset(x, top), Size(barWidth, rmsY - top), corner)
            }
        }
        drawLine(ink.line, Offset(left, rmsY), Offset(size.width, rmsY), 1.5.dp.toPx())

        label(measurer, peakLabel, ink.label.copy(color = ink.warn), Offset(left - gap, peakY), align = 1f)
        label(measurer, rmsLabel, ink.label.copy(color = ink.accent), Offset(left - gap, rmsY), align = 1f)
    }
}

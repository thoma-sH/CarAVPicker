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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.caravpicker.core.ui.R
import kotlin.math.PI
import kotlin.math.sin

/** A sealed box next to a ported one. Both cones move with the beat; the port pushes air out. */
@Composable
fun BoxArt(modifier: Modifier = Modifier) {
    val ink = rememberInk()
    val measurer = rememberTextMeasurer()
    val sealed = stringResource(R.string.art_sealed)
    val ported = stringResource(R.string.art_ported)
    val description = stringResource(R.string.art_boxes)
    val beat by rememberInfiniteTransition(label = "bass").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing)),
        label = "beat",
    )
    Canvas(modifier.described(description)) {
        val push = sin(beat * 2 * PI).toFloat()
        enclosure(ink, left = 0.05f, subCenterY = 0.46f, push)
        enclosure(ink, left = 0.53f, subCenterY = 0.40f, push)

        // The port: a slot along the bottom of the second box, with air rippling out of it.
        val port = at(0.58f, 0.70f)
        val portSize = Size(0.32f * size.width, 0.06f * size.height)
        val corner = 3.dp.toPx()
        drawRoundRect(ink.accent, port, portSize, CornerRadius(corner), style = Stroke(2.dp.toPx()))
        repeat(2) { ring ->
            val progress = (beat + ring / 2f) % 1f
            val grow = progress * 7.dp.toPx()
            drawRoundRect(
                color = ink.accent.copy(alpha = (1f - progress) * 0.6f),
                topLeft = port - Offset(grow, grow),
                size = Size(portSize.width + grow * 2, portSize.height + grow * 2),
                cornerRadius = CornerRadius(corner + grow),
                style = Stroke(1.5.dp.toPx()),
            )
        }
        label(measurer, sealed, ink.label, at(0.26f, 0.95f), align = 0.5f)
        label(measurer, ported, ink.label.copy(color = ink.accent), at(0.74f, 0.95f), align = 0.5f)
    }
}

/** One box with its sub. [push] runs from -1 to 1 as the cone moves in and out. */
private fun DrawScope.enclosure(ink: Ink, left: Float, subCenterY: Float, push: Float) {
    val round = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawRoundRect(ink.mid, at(left, 0.08f), Size(0.42f * size.width, 0.76f * size.height), CornerRadius(8.dp.toPx()), style = round)
    val center = at(left + 0.21f, subCenterY)
    val radius = 0.22f * size.height
    drawCircle(ink.line, radius, center, style = round)
    drawCircle(ink.mid, radius * (0.62f + 0.04f * push), center, style = Stroke(1.5.dp.toPx()))
    drawCircle(ink.mid, radius * (0.22f + 0.03f * push), center)
}

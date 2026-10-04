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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.ui.R
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * The driver's seat from the side. The woofer sits low in the door; the tweeter is either built
 * into it (coaxial) or up on the dash by the windshield (component). The amber band is where
 * the music seems to come from, and it rises with the tweeter.
 */
@Composable
fun SoundstageArt(kind: SpeakerKind, modifier: Modifier = Modifier) {
    val ink = rememberInk()
    val measurer = rememberTextMeasurer()
    val stageLabel = stringResource(R.string.art_stage)
    val description = stringResource(
        when (kind) {
            SpeakerKind.Coaxial -> R.string.art_soundstage_coaxial
            SpeakerKind.Component -> R.string.art_soundstage_component
            SpeakerKind.Midrange -> R.string.art_soundstage_pro
        },
    )
    val raised by animateFloatAsState(
        targetValue = if (kind == SpeakerKind.Coaxial) 0f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 90f),
        label = "raised",
    )
    // Pro audio: a bigger mid, a horn tweeter on the dash, and a lot more coming out of both.
    val pro by animateFloatAsState(
        targetValue = if (kind == SpeakerKind.Midrange) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 90f),
        label = "pro",
    )
    val pulse by rememberInfiniteTransition(label = "sound").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "pulse",
    )

    Canvas(modifier.described(description)) {
        val h = size.height
        val stroke = 2.dp.toPx()
        val round = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // The cabin: floor, roof, windshield, dash and the lower door.
        drawLine(ink.faint, at(0.03f, 0.86f), at(0.97f, 0.86f), stroke, StrokeCap.Round)
        drawLine(ink.faint, at(0.06f, 0.04f), at(0.48f, 0.04f), stroke, StrokeCap.Round)
        drawLine(ink.mid, at(0.48f, 0.04f), at(0.68f, 0.37f), stroke, StrokeCap.Round)
        drawRoundRect(ink.mid, at(0.60f, 0.37f), Size(0.37f * size.width, 0.16f * h), CornerRadius(10.dp.toPx()), style = round)
        drawRoundRect(ink.faint, at(0.42f, 0.57f), Size(0.53f * size.width, 0.26f * h), CornerRadius(14.dp.toPx()), style = round)

        // Where the music seems to be: knee height with coaxials, ear height with components.
        val stageTop = lerp(0.64f, 0.12f, raised)
        val stageSize = Size(0.59f * size.width, 0.12f * h)
        val stageCorner = CornerRadius(8.dp.toPx())
        drawRoundRect(ink.accent.copy(alpha = 0.10f), at(0.38f, stageTop), stageSize, stageCorner)
        drawRoundRect(
            ink.accent.copy(alpha = 0.55f), at(0.38f, stageTop), stageSize, stageCorner,
            style = Stroke(1.dp.toPx(), pathEffect = dashes()),
        )

        // Seat, steering wheel and driver.
        drawPath(seatPath(), ink.faint, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(ink.mid, at(0.39f, 0.29f), at(0.42f, 0.49f), 4.dp.toPx(), StrokeCap.Round)
        drawLine(ink.faint, at(0.405f, 0.39f), at(0.60f, 0.46f), stroke, StrokeCap.Round)
        val ear = at(0.205f, 0.18f)
        drawCircle(ink.line, 0.07f * h, ear, style = round)
        drawPath(driverPath(), ink.line, style = round)

        // The woofer, low in the door.
        val woofer = at(0.63f, 0.70f)
        val wooferRadius = (0.095f + 0.025f * pro) * h
        drawCircle(ink.line, wooferRadius, woofer, style = round)
        drawCircle(ink.mid, wooferRadius * 0.6f, woofer, style = Stroke(stroke * 0.75f))

        // A component set adds a crossover and wiring, and moves the tweeter up by the glass.
        val tweeter = lerp(woofer, at(0.675f, 0.34f), raised)
        val crossoverShown = raised * (1f - pro)
        if (crossoverShown > 0.01f) {
            val crossover = at(0.80f, 0.74f)
            val wire = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = dashes())
            drawLine(ink.mid.copy(alpha = crossoverShown), tweeter, crossover, wire.width, StrokeCap.Round, wire.pathEffect)
            drawLine(ink.mid.copy(alpha = crossoverShown), crossover, woofer, wire.width, StrokeCap.Round, wire.pathEffect)
            val box = Size(0.07f * size.width, 0.08f * h)
            drawRoundRect(
                ink.line.copy(alpha = crossoverShown), crossover - Offset(box.width / 2, box.height / 2), box,
                CornerRadius(3.dp.toPx()), style = round,
            )
        }

        // Sound leaving the tweeter toward the driver's ear.
        val heading = Math.toDegrees(atan2(ear.y - tweeter.y, ear.x - tweeter.x).toDouble()).toFloat()
        val reach = hypot(ear.x - tweeter.x, ear.y - tweeter.y) * 0.72f
        repeat(3) { ring ->
            val progress = (pulse + ring / 3f) % 1f
            val radius = 0.05f * h + progress * reach
            val spread = 22f + 10f * pro
            drawArc(
                color = ink.accent.copy(alpha = (1f - progress) * 0.85f),
                startAngle = heading - spread,
                sweepAngle = spread * 2,
                useCenter = false,
                topLeft = tweeter - Offset(radius, radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(stroke * (1f + 0.6f * pro), cap = StrokeCap.Round),
            )
        }
        drawCircle(ink.accent, 0.03f * h, tweeter)
        if (pro > 0.01f) drawCircle(ink.accent.copy(alpha = pro), 0.055f * h, tweeter, style = Stroke(stroke))

        // The key, under the floor line.
        val key = at(0.03f, 0.945f)
        val swatch = Size(16.dp.toPx(), 9.dp.toPx())
        drawRoundRect(ink.accent.copy(alpha = 0.16f), key - Offset(0f, swatch.height / 2), swatch, CornerRadius(3.dp.toPx()))
        drawRoundRect(
            ink.accent.copy(alpha = 0.6f), key - Offset(0f, swatch.height / 2), swatch, CornerRadius(3.dp.toPx()),
            style = Stroke(1.dp.toPx()),
        )
        label(measurer, stageLabel, ink.label.copy(color = ink.accent), key + Offset(swatch.width + 8.dp.toPx(), 0f))
    }
}

private fun DrawScope.seatPath() = Path().apply {
    moveTo(at(0.12f, 0.10f))
    lineTo(at(0.18f, 0.61f))
    lineTo(at(0.42f, 0.58f))
}

/** Torso, arm to the wheel, and legs to the pedals. */
private fun DrawScope.driverPath() = Path().apply {
    moveTo(at(0.21f, 0.27f))
    lineTo(at(0.235f, 0.555f))
    moveTo(at(0.212f, 0.34f))
    lineTo(at(0.30f, 0.46f))
    lineTo(at(0.395f, 0.39f))
    moveTo(at(0.235f, 0.555f))
    lineTo(at(0.44f, 0.515f))
    lineTo(at(0.51f, 0.82f))
}

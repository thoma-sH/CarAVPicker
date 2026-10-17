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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import com.caravpicker.core.ui.R
import kotlin.math.roundToInt
import kotlin.math.sin

/** Where a system sits between sound quality and sheer output. */
enum class Focus { Sq, Balanced, Spl }

/**
 * Two level meters that trade places as a build moves from SQ to SPL: accuracy falls a little
 * as output climbs.
 */
@Composable
fun FocusArt(focus: Focus, modifier: Modifier = Modifier) {
    val ink = rememberInk()
    val measurer = rememberTextMeasurer()
    val accuracyLabel = stringResource(R.string.art_accuracy)
    val outputLabel = stringResource(R.string.art_output)
    val description = stringResource(R.string.art_focus)
    val spl by animateFloatAsState(
        targetValue = focus.ordinal / (Focus.entries.size - 1f),
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 120f),
        label = "spl",
    )
    val flicker by rememberInfiniteTransition(label = "meters").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "flicker",
    )
    Canvas(modifier.described(description)) {
        val accuracy = 10.5f - spl * 5f + sin(flicker * 6.283f) * 0.4f
        val output = 4.5f + spl * 7f + sin(flicker * 6.283f + 1.7f) * 0.6f
        levelLights(ink, centerX = 0.3f, top = 0.08f, bottom = 0.78f, lit = accuracy.roundToInt().coerceIn(0, 12))
        levelLights(ink, centerX = 0.7f, top = 0.08f, bottom = 0.78f, lit = output.roundToInt().coerceIn(0, 12))
        label(measurer, accuracyLabel, ink.label, at(0.3f, 0.9f), align = 0.5f)
        label(measurer, outputLabel, ink.label.copy(color = ink.accent), at(0.7f, 0.9f), align = 0.5f)
    }
}

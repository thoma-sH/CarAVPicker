package com.caravpicker.feature.guide.power

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.caravpicker.feature.guide.R

/** The three Big 3 cables, numbered to match the list under the drawing. Positions are fractions of the size. */
@Composable
fun Big3Diagram(modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = colors.onSurface)
    val badgeStyle = MaterialTheme.typography.labelMedium.copy(color = colors.onPrimary)
    val alternator = stringResource(R.string.diagram_alternator)
    val battery = stringResource(R.string.diagram_battery)
    val engine = stringResource(R.string.diagram_engine)
    val chassis = stringResource(R.string.diagram_chassis)

    Canvas(modifier) {
        val w = size.width
        val h = size.height

        fun box(left: Float, top: Float, right: Float, bottom: Float, label: String) {
            drawRoundRect(
                color = colors.onSurfaceVariant,
                topLeft = Offset(left * w, top * h),
                size = Size((right - left) * w, (bottom - top) * h),
                cornerRadius = CornerRadius(4.dp.toPx()),
                style = Stroke(width = 1.5.dp.toPx()),
            )
            centeredText(measurer, label, labelStyle, Offset((left + right) / 2 * w, (top + bottom) / 2 * h))
        }

        fun cable(vararg points: Pair<Float, Float>) {
            val path = Path().apply {
                moveTo(points.first().first * w, points.first().second * h)
                points.drop(1).forEach { (x, y) -> lineTo(x * w, y * h) }
            }
            drawPath(
                path = path,
                color = colors.primary,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        fun badge(number: Int, x: Float, y: Float) {
            drawCircle(colors.primary, radius = 9.dp.toPx(), center = Offset(x * w, y * h))
            centeredText(measurer, number.toString(), badgeStyle, Offset(x * w, y * h))
        }

        drawRect(colors.outline, topLeft = Offset(0.02f * w, 0.84f * h), size = Size(0.96f * w, 0.05f * h))
        centeredText(measurer, chassis, labelStyle, Offset(0.5f * w, 0.95f * h))
        box(0.04f, 0.14f, 0.36f, 0.40f, alternator)
        box(0.58f, 0.14f, 0.90f, 0.42f, battery)
        box(0.04f, 0.52f, 0.40f, 0.74f, engine)
        centeredText(measurer, "+", labelStyle, Offset(0.66f * w, 0.22f * h))
        centeredText(measurer, "−", labelStyle, Offset(0.84f * w, 0.22f * h))

        cable(0.36f to 0.27f, 0.50f to 0.27f, 0.50f to 0.06f, 0.66f to 0.06f, 0.66f to 0.14f)
        cable(0.84f to 0.14f, 0.84f to 0.06f, 0.96f to 0.06f, 0.96f to 0.84f)
        cable(0.22f to 0.74f, 0.22f to 0.84f)
        badge(1, 0.43f, 0.27f)
        badge(2, 0.96f, 0.50f)
        badge(3, 0.22f, 0.79f)
    }
}

private fun DrawScope.centeredText(measurer: TextMeasurer, text: String, style: TextStyle, center: Offset) {
    val layout = measurer.measure(text, style)
    drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f))
}

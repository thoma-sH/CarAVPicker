package com.caravpicker.feature.build.diagram

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.caravpicker.feature.build.R
import kotlin.math.cos
import kotlin.math.sin
import com.caravpicker.core.ui.R as UiR

private val PowerColor = Color(0xFFFF5A4F)
private val GroundColor = Color(0xFFB8BEC6)
private val SignalColor = Color(0xFF4FC3F7)
private val RemoteColor = Color(0xFFB085F5)
private val SpeakerColor = Color(0xFF5FE39A)

private const val START_YAW = 215f
private const val START_PITCH = 28f
private const val MIN_ZOOM = 0.6f
private const val MAX_ZOOM = 5f

private fun WireKind.color(): Color = when (this) {
    WireKind.Power -> PowerColor
    WireKind.Ground -> GroundColor
    WireKind.Signal -> SignalColor
    WireKind.Remote -> RemoteColor
    WireKind.Speaker -> SpeakerColor
}

/** Where the viewer stands: how far the car is turned and tipped, how big it's drawn and where its middle lands. */
private class Camera(yawDegrees: Float, pitchDegrees: Float, val scale: Float, val center: Offset, val shape: CarShape) {
    private val cosYaw = cos(Math.toRadians(yawDegrees.toDouble())).toFloat()
    private val sinYaw = sin(Math.toRadians(yawDegrees.toDouble())).toFloat()
    private val cosPitch = cos(Math.toRadians(pitchDegrees.toDouble())).toFloat()
    private val sinPitch = sin(Math.toRadians(pitchDegrees.toDouble())).toFloat()

    /** Turns a point in the car into a point on the screen. Things farther from the viewer land higher up. */
    fun project(point: Point3): Offset {
        val x = point.x - shape.length / 2
        val across = x * cosYaw - point.y * sinYaw
        val away = x * sinYaw + point.y * cosYaw
        val up = point.z - 0.7f
        return Offset(center.x + across * scale, center.y + (away * sinPitch - up * cosPitch) * scale)
    }
}

/**
 * The build drawn inside a wire frame of the car: every part where it usually gets installed, and
 * a glowing wire for each connection, colored by what it carries. Drag turns the car, two fingers
 * zoom and move it, and a tap on a part names it.
 */
@Composable
fun WiringView(layout: WiringLayout, shape: CarShape, modifier: Modifier = Modifier) {
    var yaw by remember { mutableFloatStateOf(START_YAW) }
    var pitch by remember { mutableFloatStateOf(START_PITCH) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var selected by remember(layout) { mutableStateOf<PartNode?>(null) }

    val frame = remember(shape) { shape.frameLines() }
    val wheels = remember(shape) { shape.wheelRings() }
    val frameColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val partColor = MaterialTheme.colorScheme.primary
    val factoryColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surface

    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurface)
    val names = layout.nodes.map { stringResource(it.kind.label()) }
    // Measuring text is slow, so each label is measured once and reused on every frame.
    val labels = remember(layout, labelStyle) { names.map { measurer.measure(it, labelStyle) } }

    // The dashes that run along each wire. Only the drawing reads this, so the screen isn't rebuilt each frame.
    val flow by rememberInfiniteTransition(label = "flow").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1_100, easing = LinearEasing)),
        label = "flow",
    )

    fun camera(size: Size) = Camera(
        yawDegrees = yaw,
        pitchDegrees = pitch,
        scale = size.width * 0.9f / shape.length * zoom,
        center = Offset(size.width / 2, size.height * 0.48f) + pan,
        shape = shape,
    )

    Column(modifier) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds(),
        ) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(layout, shape) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            var moved = 0f
                            do {
                                val event = awaitPointerEvent()
                                val drag = event.calculatePan()
                                moved += drag.getDistance()
                                if (event.changes.count { it.pressed } > 1) {
                                    zoom = (zoom * event.calculateZoom()).coerceIn(MIN_ZOOM, MAX_ZOOM)
                                    pan += drag
                                } else {
                                    yaw += drag.x * 0.35f
                                    pitch = (pitch + drag.y * 0.25f).coerceIn(4f, 88f)
                                }
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                            if (moved < viewConfiguration.touchSlop) {
                                val view = camera(size.toSize())
                                val reach = 28.dp.toPx()
                                selected = layout.nodes
                                    .minByOrNull { (view.project(it.at) - down.position).getDistance() }
                                    ?.takeIf { (view.project(it.at) - down.position).getDistance() < reach }
                            }
                        }
                    },
            ) {
                val view = camera(size)
                val thin = 1.2.dp.toPx()
                for ((from, to) in frame) drawLine(frameColor, view.project(from), view.project(to), thin)
                for (ring in wheels) drawPath(pathThrough(ring, view), frameColor, style = Stroke(thin))

                val dash = 7.dp.toPx()
                val gap = 22.dp.toPx()
                for (wire in layout.wires) drawWire(pathThrough(wire.points, view), wire.kind, dash, gap, flow)

                for (i in layout.nodes.indices) {
                    val node = layout.nodes[i]
                    val at = view.project(node.at)
                    val color = if (node.name == null) factoryColor else partColor
                    val radius = if (node == selected) 9.dp.toPx() else 6.dp.toPx()
                    drawCircle(color.copy(alpha = 0.22f), radius * 2.2f, at)
                    drawCircle(surface, radius, at)
                    drawCircle(color, radius, at, style = Stroke(2.dp.toPx()))
                    if (node.name != null) drawCircle(color, radius * 0.45f, at)
                    val label = labels[i]
                    drawText(label, topLeft = Offset(at.x - label.size.width / 2f, at.y - radius - label.size.height - 3.dp.toPx()))
                }
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        yaw = START_YAW
                        pitch = START_PITCH
                        zoom = 1f
                        pan = Offset.Zero
                    },
                ) {
                    Text(stringResource(R.string.wiring_reset))
                }
                IconButton(onClick = { zoom = (zoom / 1.4f).coerceAtLeast(MIN_ZOOM) }) {
                    Icon(painterResource(UiR.drawable.ic_remove), contentDescription = stringResource(R.string.wiring_zoom_out))
                }
                IconButton(onClick = { zoom = (zoom * 1.4f).coerceAtMost(MAX_ZOOM) }) {
                    Icon(painterResource(UiR.drawable.ic_add), contentDescription = stringResource(R.string.wiring_zoom_in))
                }
            }
        }
        HorizontalDivider()
        SelectedPart(selected)
        WireLegend()
    }
}

private fun pathThrough(points: List<Point3>, view: Camera): Path {
    val path = Path()
    for (i in points.indices) {
        val at = view.project(points[i])
        if (i == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
    }
    return path
}

/** A wide faint stroke under a narrow bright one makes the wire glow. Dashes moving along it show which way it runs. */
private fun DrawScope.drawWire(path: Path, kind: WireKind, dash: Float, gap: Float, flow: Float) {
    val color = kind.color()
    val width = if (kind == WireKind.Remote) 1.5.dp.toPx() else 2.5.dp.toPx()
    drawPath(path, color.copy(alpha = 0.12f), style = Stroke(width * 5, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, color.copy(alpha = 0.28f), style = Stroke(width * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    if (kind == WireKind.Ground) return
    val moving = PathEffect.dashPathEffect(floatArrayOf(dash, gap), -flow * (dash + gap))
    drawPath(path, Color.White.copy(alpha = 0.75f), style = Stroke(width * 0.6f, cap = StrokeCap.Round, pathEffect = moving))
}

@Composable
private fun SelectedPart(node: PartNode?) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp)) {
        if (node == null) {
            Text(
                text = stringResource(R.string.wiring_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        Text(
            text = stringResource(node.kind.label()).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = node.name ?: stringResource(R.string.wiring_factory_part),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(node.kind.place()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WireLegend() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (kind in WireKind.entries) {
            Box(
                Modifier
                    .size(8.dp)
                    .background(kind.color(), CircleShape),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = stringResource(kind.label()),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun WireKind.label(): Int = when (this) {
    WireKind.Power -> R.string.wiring_power
    WireKind.Ground -> R.string.wiring_ground
    WireKind.Signal -> R.string.wiring_signal
    WireKind.Remote -> R.string.wiring_remote
    WireKind.Speaker -> R.string.wiring_speaker
}

private fun NodeKind.label(): Int = when (this) {
    NodeKind.HeadUnit -> R.string.wiring_node_radio
    NodeKind.Converter -> R.string.wiring_node_converter
    NodeKind.Dsp -> R.string.wiring_node_dsp
    NodeKind.Amp -> R.string.wiring_node_amp
    NodeKind.Speaker -> R.string.wiring_node_speaker
    NodeKind.Tweeter -> R.string.wiring_node_tweeter
    NodeKind.Sub -> R.string.wiring_node_sub
    NodeKind.Battery -> R.string.wiring_node_battery
    NodeKind.Alternator -> R.string.wiring_node_alternator
    NodeKind.Fuse -> R.string.wiring_node_fuse
    NodeKind.Block -> R.string.wiring_node_block
}

/** Where each kind of part usually gets installed. */
private fun NodeKind.place(): Int = when (this) {
    NodeKind.HeadUnit -> R.string.wiring_place_radio
    NodeKind.Converter -> R.string.wiring_place_converter
    NodeKind.Dsp -> R.string.wiring_place_dsp
    NodeKind.Amp -> R.string.wiring_place_amp
    NodeKind.Speaker -> R.string.wiring_place_speaker
    NodeKind.Tweeter -> R.string.wiring_place_tweeter
    NodeKind.Sub -> R.string.wiring_place_sub
    NodeKind.Battery -> R.string.wiring_place_battery
    NodeKind.Alternator -> R.string.wiring_place_alternator
    NodeKind.Fuse -> R.string.wiring_place_fuse
    NodeKind.Block -> R.string.wiring_place_block
}

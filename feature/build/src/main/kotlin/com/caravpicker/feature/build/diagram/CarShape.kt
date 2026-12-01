package com.caravpicker.feature.build.diagram

import com.caravpicker.core.domain.BodyStyle

/** A point in the car, in meters: [x] from the front bumper back, [y] from the center line (driver's side is negative), [z] up from the road. */
data class Point3(val x: Float, val y: Float, val z: Float)

/** One corner of the car's side outline. [inset] is how much the body narrows there, like the roof does above the doors. */
data class ProfilePoint(val x: Float, val z: Float, val inset: Float = 0f)

/**
 * A body style as a wire frame: the side outline from the front bumper over the roof to the rear
 * bumper, and the spots where stereo parts usually go in that kind of car.
 */
class CarShape(
    val length: Float,
    val width: Float,
    /** Height of the floor and door sills, where the wires run. */
    val floorZ: Float,
    val profile: List<ProfilePoint>,
    /** The outline corners where the windows start and end, joined by the line under the windows. */
    val windowStart: Int,
    val windowEnd: Int,
    /** How far back each axle is. */
    val axles: List<Float>,
    val wheelRadius: Float,
    /** How far back the dash, the front doors and the back seat are. */
    val dashX: Float,
    val frontDoorX: Float,
    val rearSeatX: Float,
    /** Where the rear speakers sit: a sedan's rear deck, or the rear doors. */
    val rearSpeaker: Point3,
    /** Where the sub box and the amps go: the trunk, the cargo area, or under a truck's back seat. */
    val box: Point3,
) {
    val halfWidth: Float get() = width / 2
}

fun carShape(body: BodyStyle): CarShape = when (body) {
    BodyStyle.Sedan -> CarShape(
        length = 4.7f,
        width = 1.8f,
        floorZ = 0.32f,
        profile = listOf(
            ProfilePoint(0f, 0.35f), ProfilePoint(0.05f, 0.7f), ProfilePoint(1.25f, 0.9f),
            ProfilePoint(1.9f, 1.42f, 0.15f), ProfilePoint(3.2f, 1.42f, 0.15f), ProfilePoint(3.85f, 0.98f, 0.05f),
            ProfilePoint(4.65f, 0.95f), ProfilePoint(4.7f, 0.4f),
        ),
        windowStart = 2,
        windowEnd = 5,
        axles = listOf(0.85f, 3.6f),
        wheelRadius = 0.32f,
        dashX = 1.45f,
        frontDoorX = 1.95f,
        rearSeatX = 3.1f,
        rearSpeaker = Point3(3.6f, 0.5f, 0.95f),
        box = Point3(4.2f, 0f, 0.6f),
    )
    BodyStyle.Coupe, BodyStyle.Convertible -> CarShape(
        length = 4.5f,
        width = 1.85f,
        floorZ = 0.3f,
        profile = listOf(
            ProfilePoint(0f, 0.33f), ProfilePoint(0.05f, 0.66f), ProfilePoint(1.35f, 0.85f),
            ProfilePoint(2.05f, 1.3f, 0.18f), ProfilePoint(2.8f, 1.3f, 0.18f), ProfilePoint(3.85f, 0.92f, 0.05f),
            ProfilePoint(4.45f, 0.9f), ProfilePoint(4.5f, 0.4f),
        ),
        windowStart = 2,
        windowEnd = 5,
        axles = listOf(0.85f, 3.5f),
        wheelRadius = 0.33f,
        dashX = 1.55f,
        frontDoorX = 2.1f,
        rearSeatX = 3.0f,
        rearSpeaker = Point3(3.3f, 0.6f, 0.75f),
        box = Point3(4.0f, 0f, 0.58f),
    )
    BodyStyle.Hatchback -> CarShape(
        length = 4.2f,
        width = 1.75f,
        floorZ = 0.32f,
        profile = listOf(
            ProfilePoint(0f, 0.35f), ProfilePoint(0.05f, 0.72f), ProfilePoint(1.1f, 0.92f),
            ProfilePoint(1.7f, 1.48f, 0.15f), ProfilePoint(3.5f, 1.48f, 0.15f), ProfilePoint(4.1f, 0.95f, 0.03f),
            ProfilePoint(4.2f, 0.4f),
        ),
        windowStart = 2,
        windowEnd = 5,
        axles = listOf(0.8f, 3.35f),
        wheelRadius = 0.31f,
        dashX = 1.3f,
        frontDoorX = 1.8f,
        rearSeatX = 2.9f,
        rearSpeaker = Point3(2.75f, 0.83f, 0.55f),
        box = Point3(3.7f, 0f, 0.62f),
    )
    BodyStyle.Wagon -> CarShape(
        length = 4.8f,
        width = 1.8f,
        floorZ = 0.33f,
        profile = listOf(
            ProfilePoint(0f, 0.35f), ProfilePoint(0.05f, 0.72f), ProfilePoint(1.25f, 0.92f),
            ProfilePoint(1.9f, 1.48f, 0.15f), ProfilePoint(4.3f, 1.48f, 0.15f), ProfilePoint(4.75f, 0.98f, 0.03f),
            ProfilePoint(4.8f, 0.4f),
        ),
        windowStart = 2,
        windowEnd = 5,
        axles = listOf(0.85f, 3.65f),
        wheelRadius = 0.32f,
        dashX = 1.45f,
        frontDoorX = 1.95f,
        rearSeatX = 3.1f,
        rearSpeaker = Point3(2.95f, 0.85f, 0.55f),
        box = Point3(4.2f, 0f, 0.62f),
    )
    BodyStyle.SUV -> CarShape(
        length = 4.9f,
        width = 1.95f,
        floorZ = 0.48f,
        profile = listOf(
            ProfilePoint(0f, 0.5f), ProfilePoint(0.05f, 0.95f), ProfilePoint(1.2f, 1.1f),
            ProfilePoint(1.7f, 1.8f, 0.12f), ProfilePoint(4.4f, 1.8f, 0.12f), ProfilePoint(4.85f, 1.15f, 0.03f),
            ProfilePoint(4.9f, 0.55f),
        ),
        windowStart = 2,
        windowEnd = 5,
        axles = listOf(0.9f, 3.85f),
        wheelRadius = 0.39f,
        dashX = 1.4f,
        frontDoorX = 1.9f,
        rearSeatX = 3.1f,
        rearSpeaker = Point3(2.95f, 0.92f, 0.75f),
        box = Point3(4.3f, 0f, 0.8f),
    )
    BodyStyle.Truck -> CarShape(
        length = 5.8f,
        width = 2.0f,
        floorZ = 0.52f,
        profile = listOf(
            ProfilePoint(0f, 0.55f), ProfilePoint(0.05f, 1.0f), ProfilePoint(1.3f, 1.15f),
            ProfilePoint(1.8f, 1.85f, 0.12f), ProfilePoint(3.35f, 1.85f, 0.12f), ProfilePoint(3.5f, 1.2f),
            ProfilePoint(5.75f, 1.2f), ProfilePoint(5.8f, 0.6f),
        ),
        windowStart = 2,
        windowEnd = 5,
        axles = listOf(1.0f, 4.6f),
        wheelRadius = 0.42f,
        dashX = 1.5f,
        frontDoorX = 2.0f,
        rearSeatX = 3.05f,
        rearSpeaker = Point3(2.9f, 0.95f, 0.8f),
        box = Point3(3.15f, 0f, 0.72f),
    )
    BodyStyle.Van -> CarShape(
        length = 5.2f,
        width = 2.0f,
        floorZ = 0.5f,
        profile = listOf(
            ProfilePoint(0f, 0.5f), ProfilePoint(0.05f, 1.05f), ProfilePoint(0.8f, 1.2f),
            ProfilePoint(1.3f, 2.0f, 0.1f), ProfilePoint(5.1f, 2.0f, 0.1f), ProfilePoint(5.2f, 1.1f),
            ProfilePoint(5.2f, 0.55f),
        ),
        windowStart = 2,
        windowEnd = 5,
        axles = listOf(0.9f, 4.2f),
        wheelRadius = 0.38f,
        dashX = 1.05f,
        frontDoorX = 1.5f,
        rearSeatX = 2.8f,
        rearSpeaker = Point3(2.7f, 0.95f, 0.8f),
        box = Point3(4.6f, 0f, 0.8f),
    )
}

/** Every line of the wire frame as a pair of points: both sides, the lines across, the window line and the floor. */
fun CarShape.frameLines(): List<Pair<Point3, Point3>> {
    val lines = mutableListOf<Pair<Point3, Point3>>()
    val left = profile.map { Point3(it.x, -halfWidth * (1 - it.inset), it.z) }
    val right = profile.map { Point3(it.x, halfWidth * (1 - it.inset), it.z) }
    for (side in listOf(left, right)) {
        for (i in 0 until side.size - 1) lines.add(side[i] to side[i + 1])
        // The underside closes the outline from the rear bumper back to the front one.
        lines.add(side.last().copy(z = floorZ) to side.first().copy(z = floorZ))
        lines.add(side.last() to side.last().copy(z = floorZ))
        lines.add(side.first() to side.first().copy(z = floorZ))
        lines.add(side[windowStart].copy(y = side.first().y) to side[windowEnd].copy(y = side.first().y))
    }
    for (i in profile.indices) lines.add(left[i] to right[i])
    lines.add(left.first().copy(z = floorZ) to right.first().copy(z = floorZ))
    lines.add(left.last().copy(z = floorZ) to right.last().copy(z = floorZ))
    return lines
}

/** Each wheel as a ring of points around its axle, one ring per side. */
fun CarShape.wheelRings(steps: Int = 20): List<List<Point3>> {
    val rings = mutableListOf<List<Point3>>()
    for (axle in axles) {
        for (side in listOf(-halfWidth, halfWidth)) {
            val ring = mutableListOf<Point3>()
            for (step in 0..steps) {
                val angle = 2 * Math.PI * step / steps
                ring.add(
                    Point3(
                        x = axle + wheelRadius * Math.cos(angle).toFloat(),
                        y = side,
                        z = wheelRadius + wheelRadius * Math.sin(angle).toFloat(),
                    ),
                )
            }
            rings.add(ring)
        }
    }
    return rings
}

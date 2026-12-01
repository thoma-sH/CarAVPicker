package com.caravpicker.feature.build.diagram

import com.caravpicker.core.domain.BuildParts

enum class NodeKind { HeadUnit, Converter, Dsp, Amp, Speaker, Tweeter, Sub, Battery, Alternator, Fuse, Block }

/** A part drawn in the car. [name] is null for a factory part the build keeps, like the stock battery. */
data class PartNode(val kind: NodeKind, val at: Point3, val name: String?)

/**
 * What a wire carries. Installers run power down one side of the car and the signal down the
 * other, so the amp doesn't pick up noise from its own power wire.
 */
enum class WireKind { Power, Ground, Signal, Remote, Speaker }

data class Wire(val kind: WireKind, val points: List<Point3>)

class WiringLayout(val nodes: List<PartNode>, val wires: List<Wire>)

/**
 * Places the build's parts where they usually go in a car of this [shape] and runs every wire:
 * power from the alternator to the battery, through the fuse and down the driver's side to the
 * amps; a short ground from each amp to the body; the signal and remote turn-on from the radio
 * back to the amps; and speaker wire from each amp to what it drives.
 */
fun wiringLayout(parts: BuildParts, shape: CarShape): WiringLayout {
    val nodes = mutableListOf<PartNode>()
    val wires = mutableListOf<Wire>()
    val sill = shape.halfWidth * 0.82f
    val floor = shape.floorZ + 0.06f
    val hoodZ = shape.profile[2].z - 0.22f

    val radio = Point3(shape.dashX, 0f, shape.profile[2].z - 0.1f)
    nodes.add(PartNode(NodeKind.HeadUnit, radio, parts.headUnit?.product?.name))

    val battery = Point3(0.45f, -shape.halfWidth * 0.6f, hoodZ)
    val alternator = Point3(0.75f, shape.halfWidth * 0.45f, hoodZ - 0.15f)
    nodes.add(PartNode(NodeKind.Battery, battery, parts.battery?.product?.name))
    nodes.add(PartNode(NodeKind.Alternator, alternator, parts.alternator?.product?.name))
    wires.add(Wire(WireKind.Power, listOf(alternator, Point3(alternator.x, battery.y, alternator.z), battery)))
    wires.add(Wire(WireKind.Ground, listOf(battery, Point3(battery.x - 0.3f, battery.y, floor))))

    // Amps sit side by side in front of the box.
    val ampSpots = parts.amps.indices.map { i ->
        val y = (i - (parts.amps.size - 1) / 2f) * 0.5f
        Point3(shape.box.x - 0.45f, y, shape.box.z - 0.1f)
    }
    for (i in parts.amps.indices) nodes.add(PartNode(NodeKind.Amp, ampSpots[i], parts.amps[i].product.name))

    // The signal passes through the converter and the DSP, when the build has them, on its way back.
    var signalFrom = radio
    var signalKind = if (parts.headUnit == null) WireKind.Speaker else WireKind.Signal
    val converter = parts.converter
    if (converter != null) {
        val spot = Point3(shape.dashX + 0.15f, shape.halfWidth * 0.45f, shape.floorZ + 0.3f)
        nodes.add(PartNode(NodeKind.Converter, spot, converter.product.name))
        wires.add(Wire(signalKind, listOf(signalFrom, spot)))
        signalFrom = spot
        signalKind = WireKind.Signal
    }
    val dsp = parts.dsp
    if (dsp != null) {
        val spot = Point3(shape.frontDoorX + 0.2f, shape.halfWidth * 0.4f, shape.floorZ + 0.15f)
        nodes.add(PartNode(NodeKind.Dsp, spot, dsp.product.name))
        wires.add(Wire(signalKind, listOf(signalFrom, Point3(signalFrom.x, spot.y, floor), spot)))
        signalFrom = spot
        signalKind = WireKind.Signal
    }

    if (ampSpots.isNotEmpty()) {
        var powerFrom = battery
        if (parts.fuse != null || parts.wiringKit != null) {
            val fuse = Point3(battery.x + 0.6f, battery.y - 0.1f, battery.z)
            nodes.add(PartNode(NodeKind.Fuse, fuse, (parts.fuse ?: parts.wiringKit)?.product?.name))
            wires.add(Wire(WireKind.Power, listOf(battery, fuse)))
            powerFrom = fuse
        }
        var powerTo = ampSpots.first()
        val block = parts.block
        if (block != null) {
            powerTo = Point3(shape.box.x - 0.8f, -0.35f, floor + 0.05f)
            nodes.add(PartNode(NodeKind.Block, powerTo, block.product.name))
        }
        wires.add(Wire(WireKind.Power, route(powerFrom, powerTo, -sill, floor)))
        for (spot in ampSpots) {
            if (spot != powerTo) wires.add(Wire(WireKind.Power, listOf(powerTo, spot)))
            wires.add(Wire(WireKind.Ground, listOf(spot, Point3(spot.x + 0.25f, spot.y, floor - 0.05f))))
            wires.add(Wire(signalKind, route(signalFrom, spot, sill, floor)))
            wires.add(Wire(WireKind.Remote, route(radio, spot, 0f, floor + 0.04f)))
        }
    }

    // Speakers run off the speaker amp, or the radio when the build has no amp for them.
    val speakerAmp = parts.speakerAmp
    val speakerFrom = if (speakerAmp == null) radio else ampSpots[parts.amps.indexOf(speakerAmp)]
    val doorZ = shape.floorZ + 0.25f
    val speakerSpots = listOf(
        Point3(shape.frontDoorX, -shape.halfWidth * 0.95f, doorZ) to Point3(shape.frontDoorX, shape.halfWidth * 0.95f, doorZ),
        shape.rearSpeaker.copy(y = -shape.rearSpeaker.y) to shape.rearSpeaker,
    )
    // The first pair goes in the front doors and the second in the rear.
    for (i in parts.speakers.indices.take(2)) {
        val name = parts.speakers[i].product.name
        for (spot in speakerSpots[i].toList()) {
            nodes.add(PartNode(NodeKind.Speaker, spot, name))
            wires.add(Wire(WireKind.Speaker, route(speakerFrom, spot, sideOf(spot) * sill * 0.9f, floor + 0.03f)))
        }
    }
    val tweeter = parts.tweeters.firstOrNull()
    if (tweeter != null) {
        val z = shape.profile[2].z + 0.1f
        for (side in listOf(-1f, 1f)) {
            val spot = Point3(shape.dashX - 0.1f, side * shape.halfWidth * 0.8f, z)
            nodes.add(PartNode(NodeKind.Tweeter, spot, tweeter.product.name))
            wires.add(Wire(WireKind.Speaker, route(speakerFrom, spot, side * sill * 0.9f, floor + 0.03f)))
        }
    }

    val sub = parts.sub
    if (sub != null) {
        val count = if (sub.count > 1) "${sub.count} × " else ""
        nodes.add(PartNode(NodeKind.Sub, shape.box, count + sub.product.name))
        val subAmp = parts.subAmp
        if (subAmp != null) wires.add(Wire(WireKind.Speaker, listOf(ampSpots[parts.amps.indexOf(subAmp)], shape.box)))
    }
    return WiringLayout(nodes, wires)
}

private fun sideOf(point: Point3): Float = if (point.y < 0) -1f else 1f

/** A wire's path: down to the floor, along the car at [laneY] from the center line, then up to where it ends. */
private fun route(from: Point3, to: Point3, laneY: Float, floorZ: Float): List<Point3> =
    listOf(from, Point3(from.x, laneY, floorZ), Point3(to.x, laneY, floorZ), to)

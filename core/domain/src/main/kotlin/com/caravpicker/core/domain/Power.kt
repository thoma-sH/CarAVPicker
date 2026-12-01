package com.caravpicker.core.domain

import kotlin.math.abs

/** How the build's subs get wired: the final load the amp sees, and the power it makes into it. */
data class SubWiring(val ohms: Double, val ampWatts: Int)

/** Loads the subs can be wired to: each sub's coils in series or parallel, then the subs in series or parallel. */
fun subLoads(sub: SubwooferSpecs, count: Int): List<Double> {
    val perSub = if (sub.voiceCoils > 1) {
        listOf(sub.ohmsPerCoil * sub.voiceCoils, sub.ohmsPerCoil / sub.voiceCoils)
    } else {
        listOf(sub.ohmsPerCoil)
    }
    val loads = mutableSetOf<Double>()
    for (load in perSub) {
        if (count > 1) {
            loads.add(load / count)
            loads.add(load * count)
        } else {
            loads.add(load)
        }
    }
    return loads.sorted()
}

/**
 * Of the loads the subs can be wired to, the one the amp is rated for whose power comes closest
 * to what the subs can take. Null when the amp isn't rated for any of them.
 */
fun subWiring(amp: AmplifierSpecs, sub: SubwooferSpecs, count: Int): SubWiring? {
    val subWatts = sub.rmsWatts * count
    var best: SubWiring? = null
    for (load in subLoads(sub, count)) {
        val watts = amp.subChannelRatings.firstOrNull { it.ohms == load }?.rmsWatts ?: continue
        if (best == null || abs(watts - subWatts) < abs(best.ampWatts - subWatts)) best = SubWiring(load, watts)
    }
    return best
}

/** Most cars leave the factory with an alternator about this size. The check uses it for a car the vehicles file has no number for. */
const val STOCK_ALTERNATOR_AMPS = 130

// Typical running voltage with the engine on.
private const val RUNNING_VOLTS = 13.8

/**
 * Current an amp pulls from the battery to make [watts]. Class A/B turns about 60% of it into
 * sound and class D about 80%. Amps that don't state a class are nearly all class D monos.
 */
fun drawAmps(amp: AmplifierSpecs, watts: Int): Double {
    val efficiency = if (amp.ampClass == AmpClass.AB) 0.6 else 0.8
    return watts / (efficiency * RUNNING_VOLTS)
}

/**
 * About how much current an OFC power wire carries over a battery-to-trunk run. These are the
 * usual car audio numbers, and the fuse at the battery should be no bigger.
 */
fun wireCapacityAmps(gauge: Int): Int = when {
    gauge <= -3 -> 500
    gauge <= -1 -> 375
    gauge <= 0 -> 300
    gauge <= 1 -> 250
    gauge <= 2 -> 200
    gauge <= 4 -> 150
    gauge <= 8 -> 80
    else -> 40
}

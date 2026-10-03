package com.caravpicker.core.domain

import kotlin.math.ceil

const val DEFAULT_ALTERNATOR_AMPS = 130

// Typical running voltage with the engine on. Kicker's tech brief uses 12.5 V and a flat 50% efficiency,
// which reads higher than these per-class figures; this estimate aims at a realistic full-power number.
private const val RUNNING_VOLTS = 13.8

data class PowerBudget(val ampWatts: Int, val drawAmps: Int)

enum class PowerVerdict { Fine, Tight, OverAlternator }

enum class PowerAdvice { Big3, Alternator, Battery }

fun AmpClass.efficiency(): Double = when (this) {
    AmpClass.AB -> 0.6
    AmpClass.D -> 0.8
}

fun drawAmps(amp: AmplifierSpecs, outputWatts: Int): Double = outputWatts / (amp.ampClass.efficiency() * RUNNING_VOLTS)

fun powerBudget(build: Build, picked: Map<BuildStep, PartSpecs>): PowerBudget {
    val subAmp = picked[BuildStep.SubAmp] as? AmplifierSpecs
    val speakerAmp = picked[BuildStep.SpeakerAmp] as? AmplifierSpecs
    val outputs = listOfNotNull(
        subAmp?.let { it to subAmpOutput(it, picked[BuildStep.Subwoofer] as? SubwooferSpecs, build.subCount) },
        speakerAmp?.let { it to speakerAmpOutput(it, picked[BuildStep.Speakers] as? SpeakerSpecs, build.speakerPairs) },
    )
    return PowerBudget(
        ampWatts = outputs.sumOf { (_, watts) -> watts },
        drawAmps = ceil(outputs.sumOf { (amp, watts) -> drawAmps(amp, watts) }).toInt(),
    )
}

fun powerVerdict(drawAmps: Int, alternatorAmps: Int): PowerVerdict = when {
    drawAmps * 2 <= alternatorAmps -> PowerVerdict.Fine
    drawAmps <= alternatorAmps -> PowerVerdict.Tight
    else -> PowerVerdict.OverAlternator
}

fun powerAdvice(verdict: PowerVerdict, bassLevel: BassLevel?): List<PowerAdvice> = buildList {
    add(PowerAdvice.Big3)
    if (verdict == PowerVerdict.OverAlternator) add(PowerAdvice.Alternator)
    if (verdict != PowerVerdict.Fine || bassLevel == BassLevel.Competition) add(PowerAdvice.Battery)
}

private fun subAmpOutput(amp: AmplifierSpecs, sub: SubwooferSpecs?, subCount: Int): Int =
    sub?.let { bestSubLoad(amp, it, subCount)?.second } ?: amp.ratings.maxOf { it.rmsWatts }

private fun speakerAmpOutput(amp: AmplifierSpecs, speaker: SpeakerSpecs?, pairs: Int): Int {
    val perChannel = amp.rmsAt(speaker?.ohms ?: 4.0) ?: amp.ratings.maxOf { it.rmsWatts }
    val channels = if (speaker == null) amp.channels else minOf(amp.channels, pairs * 2)
    return perChannel * channels
}

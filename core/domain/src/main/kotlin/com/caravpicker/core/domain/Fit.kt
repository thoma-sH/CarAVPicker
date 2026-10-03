package com.caravpicker.core.domain

import kotlin.math.abs

enum class Fit { Great, Okay, Poor, NoFit }

data class Match(val fit: Fit, val note: Note)

sealed interface Note {
    data class SubPower(val totalWatts: Int, val level: BassLevel) : Note
    data class AmpPower(val ampWatts: Int, val subWatts: Int, val ohms: Double) : Note
    data object NeedsMonoAmp : Note
    data object NoStableLoad : Note
    data class BoxSize(val boxInches: Int, val subInches: Int) : Note
    data class BoxCount(val boxSubs: Int, val subCount: Int) : Note
    data class BoxTypeNotRated(val boxType: BoxType) : Note
    data class BoxVolume(val perSubCuFt: Double, val recommendedCuFt: Double) : Note
    data object NoVolumeData : Note
    data class SpeakerPower(val ampWatts: Int, val speakerWatts: Int, val ohms: Double) : Note
    data class TooFewChannels(val channels: Int, val needed: Int) : Note
    data class Preouts(val pairs: Int, val amps: Int) : Note
    data class KitCapacity(val fuseAmps: Int, val drawAmps: Int, val material: WireMaterial) : Note
}

/**
 * How well [candidate] fits [step] next to the parts already picked, whose specs are in [picked].
 * Null when there is nothing to compare against yet.
 */
fun matchForStep(step: BuildStep, candidate: PartSpecs, build: Build, picked: Map<BuildStep, PartSpecs>): Match? {
    val sub = picked[BuildStep.Subwoofer] as? SubwooferSpecs
    val speaker = picked[BuildStep.Speakers] as? SpeakerSpecs
    return when (step) {
        BuildStep.HeadUnit -> (candidate as? HeadUnitSpecs)?.let { matchHeadUnit(it, build.plannedAmpCount) }
        BuildStep.Subwoofer -> build.bassLevel?.let { level ->
            (candidate as? SubwooferSpecs)?.let { matchSubToLevel(it, build.subCount, level) }
        }
        BuildStep.Enclosure -> sub?.let { (candidate as? EnclosureSpecs)?.let { box -> matchBox(box, it, build.subCount) } }
        BuildStep.SubAmp -> sub?.let { (candidate as? AmplifierSpecs)?.let { amp -> matchSubAmp(amp, it, build.subCount) } }
        BuildStep.SpeakerAmp -> speaker?.let {
            (candidate as? AmplifierSpecs)?.let { amp -> matchSpeakerAmp(amp, it, build.speakerPairs) }
        }
        BuildStep.WiringKit -> powerBudget(build, picked).drawAmps.takeIf { it > 0 }?.let { draw ->
            (candidate as? WiringKitSpecs)?.let { matchWiringKit(it, draw) }
        }
        BuildStep.Speakers, BuildStep.PowerCheck -> null
    }
}

/** Final loads the subs can be wired to: each coil set in series or parallel, then the subs in series or parallel. */
fun subLoads(sub: SubwooferSpecs, count: Int): List<Double> {
    val perSub = if (sub.voiceCoils > 1) {
        listOf(sub.ohmsPerCoil * sub.voiceCoils, sub.ohmsPerCoil / sub.voiceCoils)
    } else {
        listOf(sub.ohmsPerCoil)
    }
    val loads = if (count > 1) perSub.flatMap { listOf(it / count, it * count) } else perSub
    return loads.distinct().sorted()
}

fun matchSubToLevel(sub: SubwooferSpecs, subCount: Int, level: BassLevel): Match {
    val total = sub.rmsWatts * subCount
    return Match(if (total in level) Fit.Great else Fit.Okay, Note.SubPower(total, level))
}

fun matchSubAmp(amp: AmplifierSpecs, sub: SubwooferSpecs, subCount: Int): Match {
    if (amp.channels != 1) return Match(Fit.NoFit, Note.NeedsMonoAmp)
    val (load, ampWatts) = bestSubLoad(amp, sub, subCount) ?: return Match(Fit.NoFit, Note.NoStableLoad)
    val subWatts = sub.rmsWatts * subCount
    return Match(powerFit(ampWatts.toDouble() / subWatts), Note.AmpPower(ampWatts, subWatts, load))
}

fun matchBox(box: EnclosureSpecs, sub: SubwooferSpecs, subCount: Int): Match {
    if (box.subSizeInches != sub.sizeInches) return Match(Fit.NoFit, Note.BoxSize(box.subSizeInches, sub.sizeInches))
    if (box.subCount != subCount) return Match(Fit.NoFit, Note.BoxCount(box.subCount, subCount))
    val recommended = when (box.boxType) {
        BoxType.Sealed -> sub.sealedCuFt
        BoxType.Ported -> sub.portedCuFt
        BoxType.Bandpass -> null
    }
    if (recommended == null) {
        val ratedForOtherType = sub.sealedCuFt != null || sub.portedCuFt != null
        return if (ratedForOtherType && box.boxType != BoxType.Bandpass) {
            Match(Fit.Poor, Note.BoxTypeNotRated(box.boxType))
        } else {
            Match(Fit.Okay, Note.NoVolumeData)
        }
    }
    val perSub = box.netCuFt / box.subCount
    val ratio = perSub / recommended
    val fit = when {
        ratio in 0.8..1.25 -> Fit.Great
        ratio in 0.6..1.5 -> Fit.Okay
        else -> Fit.Poor
    }
    return Match(fit, Note.BoxVolume(perSub, recommended))
}

fun matchSpeakerAmp(amp: AmplifierSpecs, speaker: SpeakerSpecs, pairs: Int): Match {
    val needed = pairs * 2
    if (amp.channels < needed) return Match(Fit.NoFit, Note.TooFewChannels(amp.channels, needed))
    val ampWatts = amp.rmsAt(speaker.ohms) ?: return Match(Fit.NoFit, Note.NoStableLoad)
    return Match(
        powerFit(ampWatts.toDouble() / speaker.rmsWatts),
        Note.SpeakerPower(ampWatts, speaker.rmsWatts, speaker.ohms),
    )
}

fun matchHeadUnit(headUnit: HeadUnitSpecs, ampCount: Int): Match {
    val fit = when {
        headUnit.preoutPairs >= ampCount -> Fit.Great
        headUnit.preoutPairs > 0 -> Fit.Okay
        else -> Fit.Poor
    }
    return Match(fit, Note.Preouts(headUnit.preoutPairs, ampCount))
}

fun matchWiringKit(kit: WiringKitSpecs, drawAmps: Int): Match {
    val fit = when {
        kit.fuseAmps >= drawAmps -> if (kit.material == WireMaterial.Ofc) Fit.Great else Fit.Okay
        kit.fuseAmps >= drawAmps * 0.8 -> Fit.Okay
        else -> Fit.Poor
    }
    return Match(fit, Note.KitCapacity(kit.fuseAmps, drawAmps, kit.material))
}

/** The rated load whose power is closest to what the subs can take. */
internal fun bestSubLoad(amp: AmplifierSpecs, sub: SubwooferSpecs, subCount: Int): Pair<Double, Int>? {
    val subWatts = sub.rmsWatts * subCount
    return subLoads(sub, subCount)
        .filter { it >= amp.minimumOhms }
        .mapNotNull { load -> amp.rmsAt(load)?.let { load to it } }
        .minByOrNull { (_, watts) -> abs(watts.toDouble() / subWatts - 1.0) }
}

private fun powerFit(ratio: Double): Fit = when {
    ratio in 0.75..1.5 -> Fit.Great
    ratio in 0.5..2.0 -> Fit.Okay
    else -> Fit.Poor
}

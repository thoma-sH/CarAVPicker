package com.caravpicker.core.domain

import kotlin.math.ceil

/**
 * The build's parts by the job they do. Builds usually have one of each, so the check and the
 * diagram use the first part of each kind.
 */
data class BuildParts(
    val headUnit: BuildLine?,
    /** The amp that runs the subs: the first mono amp, or else a five-channel amp's sub channel. */
    val subAmp: BuildLine?,
    /** The first amp with two or more channels, which runs the speakers. A five-channel amp can be both. */
    val speakerAmp: BuildLine?,
    val amps: List<BuildLine>,
    val speakers: List<BuildLine>,
    val tweeters: List<BuildLine>,
    val sub: BuildSub?,
    val box: BuildLine?,
    val battery: BuildLine?,
    val alternator: BuildLine?,
    val wiringKit: BuildLine?,
    val powerWire: BuildLine?,
    val big3Kit: BuildLine?,
    val fuse: BuildLine?,
    val block: BuildLine?,
    val dsp: BuildLine?,
    val converter: BuildLine?,
)

fun buildParts(lines: List<BuildLine>): BuildParts {
    val amps = lines.filter { it.product.specs is AmplifierSpecs }
    return BuildParts(
        headUnit = lines.firstOrNull { it.product.specs is HeadUnitSpecs },
        subAmp = amps.firstOrNull { (it.product.specs as AmplifierSpecs).channels == 1 }
            ?: amps.firstOrNull { (it.product.specs as AmplifierSpecs).runsSubs },
        speakerAmp = amps.firstOrNull { (it.product.specs as AmplifierSpecs).channels > 1 },
        amps = amps,
        speakers = lines.filter { it.product.specs is SpeakerSpecs },
        tweeters = lines.filter { it.product.specs is TweeterSpecs },
        sub = findBuildSub(lines),
        box = lines.firstOrNull { it.product.specs is EnclosureSpecs },
        battery = lines.firstOrNull { it.product.specs is BatterySpecs },
        alternator = lines.firstOrNull { it.product.specs is AlternatorSpecs },
        wiringKit = lines.firstOrNull { it.product.specs is WiringKitSpecs },
        powerWire = lines.firstOrNull { (it.product.specs as? WireSpecs)?.use == WireUse.PowerGround },
        big3Kit = lines.firstOrNull { it.product.specs is Big3KitSpecs },
        fuse = lines.firstOrNull { (it.product.specs as? FuseSpecs)?.amps != null },
        block = lines.firstOrNull { it.product.specs is DistributionBlockSpecs },
        dsp = lines.firstOrNull { it.product.specs is DspSpecs },
        converter = lines.firstOrNull { it.product.specs is LineOutputConverterSpecs },
    )
}

/** How much a note matters. A problem means a part won't work as picked. */
enum class NoteLevel { Problem, Warning, Tip, Good }

/** One thing the build check found. The build screen turns each kind into a sentence. */
sealed interface BuildNote {
    val level: NoteLevel

    data object SubsNeedAmp : BuildNote {
        override val level = NoteLevel.Warning
    }

    /** No way to wire the subs gives a load the amp is rated for. */
    data class NoSubLoad(val count: Int, val sub: String, val minimumOhms: Double) : BuildNote {
        override val level = NoteLevel.Problem
    }

    data class SubPower(val count: Int, val ohms: Double, val ampWatts: Int, val subWatts: Int) : BuildNote {
        override val level get() = powerLevel(ampWatts, subWatts)
    }

    data object SubsNeedBox : BuildNote {
        override val level = NoteLevel.Tip
    }

    data class BoxDoesNotFit(val reason: BoxMismatch) : BuildNote {
        override val level = when (reason) {
            BoxMismatch.Size, BoxMismatch.Count, BoxMismatch.TooShallow -> NoteLevel.Problem
            BoxMismatch.BuiltForOtherSub, BoxMismatch.Volume -> NoteLevel.Warning
        }
    }

    data class TooFewChannels(val channels: Int, val needed: Int) : BuildNote {
        override val level = NoteLevel.Warning
    }

    data class SpeakerLoadTooLow(val ohms: Double, val minimumOhms: Double) : BuildNote {
        override val level = NoteLevel.Problem
    }

    /** Per channel, against what one speaker can take. */
    data class SpeakerPower(val ampWatts: Int, val speakerWatts: Int) : BuildNote {
        override val level get() = powerLevel(ampWatts, speakerWatts)
    }

    /** Speakers that can take far more than a head unit's 15 to 20 watts. */
    data class SpeakersWantAmp(val speakerWatts: Int) : BuildNote {
        override val level = NoteLevel.Tip
    }

    data class FewPreouts(val pairs: Int, val needed: Int) : BuildNote {
        override val level = NoteLevel.Warning
    }

    /** What the amps can pull at full power against the alternator, or the car's stock one when the build has none. */
    data class PowerDraw(val drawAmps: Int, val alternatorAmps: Int, val stockAlternator: Boolean) : BuildNote {
        override val level get() = if (drawAmps > alternatorAmps) NoteLevel.Warning else NoteLevel.Good
    }

    /** Stock alternators differ a lot from car to car, so the check waits for the vehicle before it judges the draw. */
    data class DrawNeedsVehicle(val drawAmps: Int) : BuildNote {
        override val level = NoteLevel.Tip
    }

    /** Nothing gives the amps an RCA signal: no aftermarket radio, no converter, no DSP that takes speaker wires. */
    data object NeedsLineOutput : BuildNote {
        override val level = NoteLevel.Tip
    }

    data class DspFewOutputs(val outputs: Int, val needed: Int) : BuildNote {
        override val level = NoteLevel.Warning
    }

    data class BoxTooBig(val vehicle: Vehicle, val space: BoxSpace) : BuildNote {
        override val level = NoteLevel.Warning
    }

    data class BoxFitsVehicle(val vehicle: Vehicle, val space: BoxSpace) : BuildNote {
        override val level = NoteLevel.Good
    }

    /** The car takes other speaker sizes than the build has. */
    data class SpeakerSizeNotStock(val size: SpeakerSize, val front: SpeakerSize?, val rear: SpeakerSize?) : BuildNote {
        override val level = NoteLevel.Tip
    }

    /** A double-DIN radio for a single-DIN dash. */
    data object RadioTooTall : BuildNote {
        override val level = NoteLevel.Warning
    }

    data object RadioNeedsKit : BuildNote {
        override val level = NoteLevel.Tip
    }

    data object NoPowerWire : BuildNote {
        override val level = NoteLevel.Warning
    }

    data class WireTooThin(val gauge: Int, val drawAmps: Int) : BuildNote {
        override val level = NoteLevel.Warning
    }

    /** The fuse at the battery protects the wire, so it can't be bigger than the wire can carry. */
    data class FuseTooBig(val fuseAmps: Int, val gauge: Int) : BuildNote {
        override val level = NoteLevel.Problem
    }

    data object AddBig3 : BuildNote {
        override val level = NoteLevel.Tip
    }

    data object SetVehicle : BuildNote {
        override val level = NoteLevel.Tip
    }

    data class AlternatorNotForVehicle(val vehicle: Vehicle) : BuildNote {
        override val level = NoteLevel.Problem
    }

    data class BoxNotForVehicle(val vehicle: Vehicle, val madeFor: String) : BuildNote {
        override val level = NoteLevel.Problem
    }
}

/** An amp from half to twice what the speakers take is a good match. */
private fun powerLevel(ampWatts: Int, partWatts: Int): NoteLevel =
    if (ampWatts * 2 < partWatts || ampWatts > partWatts * 2) NoteLevel.Warning else NoteLevel.Good

/**
 * Checks that the build's parts work together, the way PCPartPicker checks a PC build: the amps
 * against the subs and speakers, the box against the sub, the head unit's preouts, and the power
 * the amps pull against the wire, fuse and alternator. Problems come first.
 */
fun checkBuild(lines: List<BuildLine>, vehicle: Vehicle?, info: VehicleInfo? = null): List<BuildNote> {
    val parts = buildParts(lines)
    val notes = mutableListOf<BuildNote>()
    checkSubs(parts, notes)
    checkSpeakers(parts, notes)
    checkSignal(parts, notes)
    checkPower(parts, vehicle, info, notes)
    checkVehicle(parts, vehicle, info, notes)
    return notes.sortedBy { it.level }
}

private fun checkSubs(parts: BuildParts, notes: MutableList<BuildNote>) {
    val sub = parts.sub ?: return
    val ampLine = parts.subAmp
    if (ampLine == null) {
        notes.add(BuildNote.SubsNeedAmp)
    } else {
        val amp = ampLine.product.specs as AmplifierSpecs
        val wiring = subWiring(amp, sub.specs, sub.count)
        if (wiring == null) {
            notes.add(BuildNote.NoSubLoad(sub.count, sub.product.name, amp.subChannelRatings.minOf { it.ohms }))
        } else {
            notes.add(BuildNote.SubPower(sub.count, wiring.ohms, wiring.ampWatts, sub.specs.rmsWatts * sub.count))
        }
    }
    val box = parts.box?.product?.specs as? EnclosureSpecs
    if (box == null) {
        notes.add(BuildNote.SubsNeedBox)
    } else {
        val mismatch = boxMismatch(box, sub)
        if (mismatch != null) notes.add(BuildNote.BoxDoesNotFit(mismatch))
    }
}

private fun checkSpeakers(parts: BuildParts, notes: MutableList<BuildNote>) {
    val first = parts.speakers.firstOrNull() ?: return
    val speaker = first.product.specs as SpeakerSpecs
    val ampLine = parts.speakerAmp
    if (ampLine == null) {
        if (speaker.rmsWatts >= SPEAKERS_WANT_AMP_WATTS) notes.add(BuildNote.SpeakersWantAmp(speaker.rmsWatts))
        return
    }
    val amp = ampLine.product.specs as AmplifierSpecs
    val needed = speakerChannels(parts.speakers)
    val channels = amp.speakerChannels * ampLine.quantity
    if (needed > channels) notes.add(BuildNote.TooFewChannels(channels, needed))
    if (speaker.ohms < amp.minimumOhms) {
        notes.add(BuildNote.SpeakerLoadTooLow(speaker.ohms, amp.minimumOhms))
        return
    }
    val perChannel = amp.rmsAt(speaker.ohms) ?: return
    notes.add(BuildNote.SpeakerPower(perChannel, speaker.rmsWatts))
}

/** A pair of speakers takes two channels. Pro audio mids sold one at a time take one each. */
fun speakerChannels(speakers: List<BuildLine>): Int {
    var channels = 0
    for (line in speakers) {
        val specs = line.product.specs as SpeakerSpecs
        channels += if (specs.soldSingly) line.quantity else line.quantity * 2
    }
    return channels
}

/**
 * How the amps get their signal. A mono amp takes the sub preouts, a two-channel amp one pair, a
 * four-channel amp the front and rear pairs and a five-channel amp all three. A line output converter, or a DSP that takes speaker
 * wires, makes that signal from a radio with no preouts, like a factory one.
 */
private fun checkSignal(parts: BuildParts, notes: MutableList<BuildNote>) {
    if (parts.amps.isEmpty()) return
    val dsp = parts.dsp?.product?.specs as? DspSpecs
    if (dsp != null) {
        var channels = 0
        for (line in parts.amps) channels += (line.product.specs as AmplifierSpecs).channels * line.quantity
        if (channels > dsp.outputs) notes.add(BuildNote.DspFewOutputs(dsp.outputs, channels))
    }
    val convertsSpeakerWires = parts.converter != null || dsp?.speakerLevelInputs == true
    val headUnit = parts.headUnit?.product?.specs as? HeadUnitSpecs
    if (headUnit == null) {
        if (!convertsSpeakerWires) notes.add(BuildNote.NeedsLineOutput)
        return
    }
    if (convertsSpeakerWires || dsp != null) return
    var needed = 0
    for (line in parts.amps) {
        val amp = line.product.specs as AmplifierSpecs
        needed += line.quantity * preoutPairsFor(amp)
    }
    if (needed > headUnit.preoutPairs) notes.add(BuildNote.FewPreouts(headUnit.preoutPairs, needed))
}

private fun preoutPairsFor(amp: AmplifierSpecs): Int = when {
    amp.channels <= 2 -> 1
    amp.subRatings.isNotEmpty() -> 3
    else -> 2
}

private fun checkPower(parts: BuildParts, vehicle: Vehicle?, info: VehicleInfo?, notes: MutableList<BuildNote>) {
    if (parts.amps.isEmpty()) return
    val draw = buildDrawAmps(parts)
    val alternator = parts.alternator?.product?.specs as? AlternatorSpecs
    val alternatorAmps = alternator?.amps ?: info?.stockAlternatorAmps ?: STOCK_ALTERNATOR_AMPS
    if (alternator == null && vehicle == null) {
        notes.add(BuildNote.DrawNeedsVehicle(draw))
    } else {
        notes.add(BuildNote.PowerDraw(draw, alternatorAmps, stockAlternator = alternator == null))
    }
    if (draw * 2 > alternatorAmps && parts.big3Kit == null) notes.add(BuildNote.AddBig3)

    val gauge = powerGauge(parts)
    if (gauge == null) {
        notes.add(BuildNote.NoPowerWire)
        return
    }
    if (draw > wireCapacityAmps(gauge)) notes.add(BuildNote.WireTooThin(gauge, draw))
    val fuseAmps = (parts.fuse?.product?.specs as? FuseSpecs)?.amps ?: (parts.wiringKit?.product?.specs as? WiringKitSpecs)?.fuseAmps
    if (fuseAmps != null && fuseAmps > wireCapacityAmps(gauge)) notes.add(BuildNote.FuseTooBig(fuseAmps, gauge))
}

/** The thickest power wire in the build, from an amp kit or wire by the foot. A smaller number is thicker. */
fun powerGauge(parts: BuildParts): Int? {
    val kitGauge = (parts.wiringKit?.product?.specs as? WiringKitSpecs)?.powerGauge
    val wireGauge = (parts.powerWire?.product?.specs as? WireSpecs)?.gauge
    if (kitGauge == null) return wireGauge
    if (wireGauge == null) return kitGauge
    return minOf(kitGauge, wireGauge)
}

/** What every amp in the build pulls at full power, rounded up to a whole amp. */
fun buildDrawAmps(parts: BuildParts): Int {
    var draw = 0.0
    for (line in parts.amps) {
        val amp = line.product.specs as AmplifierSpecs
        draw += drawAmps(amp, ampOutputWatts(amp, parts)) * line.quantity
    }
    return ceil(draw).toInt()
}

/**
 * What one amp makes in this build: its sub channel into the subs' load, plus its speaker
 * channels into the speakers. A mono amp has only the first and a four-channel amp only the second.
 */
fun ampOutputWatts(amp: AmplifierSpecs, parts: BuildParts): Int {
    var watts = 0
    if (amp.runsSubs) {
        val most = amp.subChannelRatings.maxOf { it.rmsWatts }
        val sub = parts.sub
        watts += if (sub == null) most else subWiring(amp, sub.specs, sub.count)?.ampWatts ?: most
    }
    if (amp.channels > 1) {
        val ohms = (parts.speakers.firstOrNull()?.product?.specs as? SpeakerSpecs)?.ohms ?: 4.0
        watts += (amp.rmsAt(ohms) ?: amp.ratings.maxOf { it.rmsWatts }) * amp.speakerChannels
    }
    return watts
}

private fun checkVehicle(parts: BuildParts, vehicle: Vehicle?, info: VehicleInfo?, notes: MutableList<BuildNote>) {
    val alternator = parts.alternator?.product?.specs as? AlternatorSpecs
    val box = parts.box?.product?.specs as? EnclosureSpecs
    if (vehicle == null) {
        if (alternator != null) notes.add(BuildNote.SetVehicle)
        return
    }
    if (alternator != null && !alternator.fits(vehicle, info)) notes.add(BuildNote.AlternatorNotForVehicle(vehicle))
    val madeFor = box?.vehicle
    if (box != null && madeFor != null && !box.fits(vehicle, info)) notes.add(BuildNote.BoxNotForVehicle(vehicle, madeFor))
    if (info == null) return

    // A box made for the car is already known to fit, so only universal boxes are measured.
    val space = info.boxSpace
    if (box != null && madeFor == null && space != null) {
        when (boxFitsSpace(box, space)) {
            true -> notes.add(BuildNote.BoxFitsVehicle(vehicle, space))
            false -> notes.add(BuildNote.BoxTooBig(vehicle, space))
            null -> {}
        }
    }
    checkSpeakerSizes(parts, info, notes)
    val headUnit = parts.headUnit?.product?.specs as? HeadUnitSpecs
    if (headUnit != null) {
        if (info.radio == RadioFit.Factory) notes.add(BuildNote.RadioNeedsKit)
        if (info.radio == RadioFit.SingleDin && headUnit.dinSize == DinSize.DoubleDin) notes.add(BuildNote.RadioTooTall)
    }
}

/** Pro audio mids go in custom door pods, so only coaxials and components are held to the factory sizes. */
private fun checkSpeakerSizes(parts: BuildParts, info: VehicleInfo, notes: MutableList<BuildNote>) {
    if (info.frontSpeaker == null && info.rearSpeaker == null) return
    for (line in parts.speakers) {
        val speaker = line.product.specs as SpeakerSpecs
        if (speaker.kind == SpeakerKind.Midrange) continue
        if (speaker.size != info.frontSpeaker && speaker.size != info.rearSpeaker) {
            notes.add(BuildNote.SpeakerSizeNotStock(speaker.size, info.frontSpeaker, info.rearSpeaker))
            return
        }
    }
}

/** Above this, a speaker can take far more than the 15 to 20 watts a head unit gives it. */
private const val SPEAKERS_WANT_AMP_WATTS = 75

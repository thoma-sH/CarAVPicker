package com.caravpicker.core.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface PartSpecs {
    val category: PartCategory
}

@Serializable
@SerialName("headUnit")
data class HeadUnitSpecs(
    val dinSize: DinSize,
    val preoutPairs: Int,
    val preoutVolts: Double? = null,
    val rmsWattsPerChannel: Int? = null,
    val features: Set<HeadUnitFeature> = emptySet(),
) : PartSpecs {
    override val category get() = PartCategory.HeadUnit
}

enum class DinSize { SingleDin, DoubleDin }

enum class HeadUnitFeature { CarPlay, WirelessCarPlay, AndroidAuto, WirelessAndroidAuto, Bluetooth }

@Serializable
@SerialName("speaker")
data class SpeakerSpecs(
    val size: SpeakerSize,
    val kind: SpeakerKind,
    val rmsWatts: Int,
    val ohms: Double,
    val sensitivityDb: Double? = null,
    /** Set when [sensitivityDb] was measured at this voltage, usually 2.83 V, instead of 1 W. */
    val sensitivityVolts: Double? = null,
    val mountingDepthInches: Double? = null,
    /** Priced per driver instead of per pair, like most pro audio mids. */
    val soldSingly: Boolean = false,
) : PartSpecs {
    override val category get() = PartCategory.Speaker
}

@Serializable
enum class SpeakerSize(val label: String) {
    @SerialName("3.5") ThreeHalf("3.5\""),
    @SerialName("4") Four("4\""),
    @SerialName("4x6") FourBySix("4x6\""),
    @SerialName("5.25") FiveQuarter("5.25\""),
    @SerialName("5x7") FiveBySeven("5x7\""),
    @SerialName("6.5") SixHalf("6.5\""),
    @SerialName("6x8") SixByEight("6x8\""),
    @SerialName("6x9") SixByNine("6x9\""),
    @SerialName("8") Eight("8\""),
    @SerialName("10") Ten("10\""),
}

/** [Midrange] covers the pro-audio mids that are sold one driver at a time, with no tweeter. */
enum class SpeakerKind { Coaxial, Component, Midrange }

@Serializable
@SerialName("tweeter")
data class TweeterSpecs(
    val kind: TweeterKind,
    val sizeInches: Double,
    val rmsWatts: Int,
    val ohms: Double,
    val sensitivityDb: Double? = null,
    val soldSingly: Boolean,
) : PartSpecs {
    override val category get() = PartCategory.Tweeter
}

/** [Horn] covers super tweeters with the horn built in. Bare drivers that need a horn aren't listed. */
enum class TweeterKind { Dome, Bullet, Horn }

/** Speakers and tweeters can be priced per driver; everything else is priced as listed. */
val PartSpecs.pricedPerDriver: Boolean
    get() = when (this) {
        is SpeakerSpecs -> soldSingly
        is TweeterSpecs -> soldSingly
        else -> false
    }

@Serializable
@SerialName("subwoofer")
data class SubwooferSpecs(
    val sizeInches: Int,
    val rmsWatts: Int,
    /** 1 for single voice coil (SVC), 2 for dual (DVC). */
    val voiceCoils: Int,
    val ohmsPerCoil: Double,
    val mountingDepthInches: Double? = null,
    val sealedCuFt: Double? = null,
    val portedCuFt: Double? = null,
) : PartSpecs {
    override val category get() = PartCategory.Subwoofer
}

@Serializable
@SerialName("amplifier")
data class AmplifierSpecs(
    val channels: Int,
    /** Null when the maker doesn't say, which some do for their mono amps. */
    val ampClass: AmpClass?,
    val ratings: List<PowerRating>,
    val fuseAmps: Int? = null,
    /** True when the amp has a DSP built in, so it needs no separate one. */
    val dsp: Boolean = false,
    /**
     * What the sub channel makes on a five-channel amp, which has four speaker channels and one
     * bigger channel for a sub. Empty on every other amp, where [ratings] covers all channels.
     */
    val subRatings: List<PowerRating> = emptyList(),
) : PartSpecs {
    override val category get() = PartCategory.Amplifier

    val minimumOhms: Double get() = ratings.minOf { it.ohms }

    fun rmsAt(ohms: Double): Int? = ratings.firstOrNull { it.ohms == ohms }?.rmsWatts

    /** True for a mono amp and for an amp with a sub channel. */
    val runsSubs: Boolean get() = channels == 1 || subRatings.isNotEmpty()

    /** The channels that run speakers: all of them, less the sub channel when the amp has one. */
    val speakerChannels: Int get() = if (subRatings.isEmpty()) channels else channels - 1

    /** What the amp gives a sub at each load: a mono amp's own ratings, or the sub channel's. */
    val subChannelRatings: List<PowerRating> get() = if (subRatings.isEmpty()) ratings else subRatings
}

/** RMS watts per channel into [ohms]. */
@Serializable
data class PowerRating(val ohms: Double, val rmsWatts: Int)

enum class AmpClass { AB, D }

/**
 * A digital signal processor sits between the radio and the amps. It splits the signal into
 * [outputs] channels and sets the crossover, EQ and time delay of each one.
 */
@Serializable
@SerialName("dsp")
data class DspSpecs(
    val inputs: Int,
    val outputs: Int,
    /** True when it takes a factory radio's speaker wires, so it needs no line output converter. */
    val speakerLevelInputs: Boolean,
    val bluetooth: Boolean = false,
) : PartSpecs {
    override val category get() = PartCategory.Dsp
}

/**
 * A line output converter (LOC) turns a factory radio's speaker wires into the RCA signal an
 * amp takes. An active one needs 12 V power and can do more, like bring back rolled-off bass.
 */
@Serializable
@SerialName("lineOutputConverter")
data class LineOutputConverterSpecs(
    val channels: Int,
    /** Null when the maker doesn't say which kind it is. */
    val active: Boolean?,
    /** The most speaker power per channel it takes, when the maker gives it. */
    val maxInputWatts: Int? = null,
    /** True when it makes the amp's remote turn-on signal, which a factory radio doesn't have. */
    val remoteTurnOn: Boolean = false,
) : PartSpecs {
    override val category get() = PartCategory.LineOutputConverter
}

@Serializable
@SerialName("enclosure")
data class EnclosureSpecs(
    val subSizeInches: Int,
    val subCount: Int,
    val boxType: BoxType,
    val netCuFt: Double,
    val tuningHz: Double? = null,
    val portAreaSqIn: Double? = null,
    /** The deepest sub the box takes. */
    val mountingDepthInches: Double? = null,
    /** Outside size. A wedge gives its deepest point. */
    val widthInches: Double? = null,
    val heightInches: Double? = null,
    val depthInches: Double? = null,
    val material: BoxMaterial? = null,
    val shape: BoxShape = BoxShape.Standard,
    /** The sub the box is cut for, when it's built for one. */
    val builtFor: BuiltFor? = null,
    /** What a vehicle-specific box fits, like "GM Crew Cab 2007+". Universal boxes have none. */
    val vehicle: String? = null,
) : PartSpecs {
    override val category get() = PartCategory.Enclosure

    val cuFtPerSub: Double get() = netCuFt / subCount
}

enum class BoxType { Sealed, Ported, Bandpass }

@Serializable
enum class BoxMaterial {
    @SerialName("MDF") Mdf,
    Birch,
}

/** A down-fire box points its subs at the floor; a wedge leans them back toward the seats. */
enum class BoxShape { Standard, Wedge, DownFire }

@Serializable
data class BuiltFor(val brand: String, val model: String)

@Serializable
@SerialName("wiringKit")
data class WiringKitSpecs(
    /** AWG. 0 means 1/0, which installers call "zero gauge". */
    val powerGauge: Int,
    val material: WireMaterial,
    val fuseAmps: Int,
    val powerLengthFeet: Int? = null,
) : PartSpecs {
    override val category get() = PartCategory.WiringKit
}

@Serializable
@SerialName("big3Kit")
data class Big3KitSpecs(
    /** AWG. 0 means 1/0. */
    val gauge: Int,
    val material: WireMaterial,
    val powerCableFeet: Int,
    val groundCableFeet: Int,
) : PartSpecs {
    override val category get() = PartCategory.Electrical
}

/**
 * Wire sold by the foot: the price is for one foot, and a build counts it in feet. Every wire in
 * the catalog is OFC, so only whether the copper is tinned is kept.
 */
@Serializable
@SerialName("wire")
data class WireSpecs(
    /** AWG. 0 means 1/0, -1 means 2/0 and -3 means 4/0, so a smaller number is always thicker. */
    val gauge: Int,
    val use: WireUse,
    /** Tinned copper holds up better against corrosion. */
    val tinned: Boolean = false,
) : PartSpecs {
    override val category get() = PartCategory.Wire
}

enum class WireUse { PowerGround, Speaker, Remote }

/** CCA is aluminum with a thin copper coat. The importer reads it only to leave it out. */
@Serializable
enum class WireMaterial {
    @SerialName("OFC") Ofc,
    @SerialName("CCA") Cca,
}

val PartSpecs.soldByTheFoot: Boolean get() = this is WireSpecs

@Serializable
@SerialName("battery")
data class BatterySpecs(
    val chemistry: BatteryChemistry,
    val ampHours: Int,
    /** BCI group size, like "31" or "D34", when the maker gives one. */
    val groupSize: String? = null,
) : PartSpecs {
    override val category get() = PartCategory.Battery
}

@Serializable
enum class BatteryChemistry {
    @SerialName("AGM") Agm,
    Lithium,
    @SerialName("Sodium-ion") SodiumIon,
}

/**
 * High-output alternators are made per vehicle, so one part number is listed for many of them.
 * The catalog keeps the part number once, with every vehicle in [fits].
 */
@Serializable
@SerialName("alternator")
data class AlternatorSpecs(
    /** Rated output once the engine is above idle. */
    val amps: Int,
    val fits: List<VehicleFit>,
) : PartSpecs {
    override val category get() = PartCategory.Alternator
}

/** A vehicle an alternator is listed for. [detail] keeps the years or engine when the store gives them. */
@Serializable
data class VehicleFit(val make: String, val model: String, val detail: String = "")

/** A fuse, or a holder or block that takes fuses. */
@Serializable
@SerialName("fuse")
data class FuseSpecs(
    val kind: FuseKind,
    val style: FuseStyle,
    /** The fuse's rating. Holders are sold without a fuse in them, so they have none. */
    val amps: Int? = null,
    /** Fuses in the pack, or how many fuses a holder takes. */
    val count: Int = 1,
) : PartSpecs {
    override val category get() = PartCategory.Fuse
}

enum class FuseKind { Fuse, Holder }

@Serializable
enum class FuseStyle {
    @SerialName("ANL") Anl,
    @SerialName("Mini ANL") MiniAnl,
    @SerialName("MANL") Manl,
    @SerialName("AGU") Agu,
}

/** Splits one big power or ground wire into several smaller ones, one per amp. */
@Serializable
@SerialName("distributionBlock")
data class DistributionBlockSpecs(
    /** AWG of the input. 0 means 1/0. */
    val inputGauge: Int,
    val outputs: Int,
    /** AWG of the biggest output. */
    val outputGauge: Int,
    /** True when each output has its own fuse. */
    val fused: Boolean,
) : PartSpecs {
    override val category get() = PartCategory.DistributionBlock
}

/** Ring terminals, ferrules, battery terminals and heat shrink: the small parts that finish each wire. */
@Serializable
@SerialName("terminal")
data class TerminalSpecs(
    val kind: TerminalKind,
    /** AWG of the wire it takes, when it's made for one gauge. */
    val gauge: Int? = null,
    /** Pieces in the pack. */
    val count: Int = 1,
) : PartSpecs {
    override val category get() = PartCategory.Terminal
}

enum class TerminalKind { RingTerminal, Ferrule, BatteryTerminal, HeatShrink }

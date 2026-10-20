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
) : PartSpecs {
    override val category get() = PartCategory.Amplifier

    val minimumOhms: Double get() = ratings.minOf { it.ohms }

    fun rmsAt(ohms: Double): Int? = ratings.firstOrNull { it.ohms == ohms }?.rmsWatts
}

/** RMS watts per channel into [ohms]. */
@Serializable
data class PowerRating(val ohms: Double, val rmsWatts: Int)

enum class AmpClass { AB, D }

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

@Serializable
enum class WireMaterial {
    @SerialName("OFC") Ofc,
    @SerialName("CCA") Cca,
}

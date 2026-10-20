package com.caravpicker.tools.importer

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.core.domain.WiringKitSpecs

// Last checks before a part goes in the catalog. A value outside these ranges almost always
// means a parser read the wrong number, so the part is left out and listed in the report.

private val SUB_SIZES = setOf(8, 10, 12, 13, 15, 18)
private val GAUGES = setOf(0, 1, 2, 4, 8)
private val AMP_CHANNELS = setOf(1, 2, 4, 6)

/** Why [product] can't go in the catalog, or null when it can. */
fun problemWith(product: Product): String? = when {
    !product.id.matches(Regex("[a-z0-9]+(-[a-z0-9]+)*")) -> "id ${product.id} isn't kebab-case"
    product.brand.contains(Regex("""\b(?:boss|rockville)\b""", RegexOption.IGNORE_CASE)) -> "${product.brand} parts aren't listed"
    !product.sourceUrl.startsWith("https://") -> "source link isn't https"
    product.store == null -> "the app doesn't know the store at ${product.sourceUrl}"
    product.imageUrl?.startsWith("https://") != true -> "no https photo"
    product.priceCents !in 500..2_000_000 -> "price $${product.priceCents / 100} looks wrong"
    else -> specProblem(product.specs)
}

private fun specProblem(specs: PartSpecs): String? = when (specs) {
    is SubwooferSpecs -> when {
        specs.sizeInches !in SUB_SIZES -> "${specs.sizeInches}\" subs aren't listed"
        specs.rmsWatts !in 50..5000 -> "sub RMS ${specs.rmsWatts} W"
        specs.voiceCoils !in 1..2 -> "${specs.voiceCoils} voice coils"
        specs.ohmsPerCoil !in 0.5..8.0 -> "${specs.ohmsPerCoil} Ω coils"
        specs.mountingDepthInches.outside(1.0, 20.0) -> "mounting depth ${specs.mountingDepthInches}\""
        specs.sealedCuFt.outside(0.2, 15.0) || specs.portedCuFt.outside(0.2, 15.0) -> "box volume out of range"
        else -> null
    }
    is AmplifierSpecs -> when {
        specs.channels !in AMP_CHANNELS -> "${specs.channels}-channel amps aren't listed"
        specs.ratings.isEmpty() -> "no ratings"
        specs.ratings.any { it.ohms !in AMP_LOADS } -> "load outside ${AMP_LOADS.joinToString()} Ω"
        specs.ratings.any { it.rmsWatts !in 10..20_000 } -> "rating out of range"
        specs.fuseAmps?.let { it !in 10..1_000 } == true -> "fuse ${specs.fuseAmps} A"
        else -> null
    }
    is TweeterSpecs -> when {
        specs.rmsWatts !in 10..1_000 -> "tweeter RMS ${specs.rmsWatts} W"
        specs.ohms !in 2.0..16.0 -> "${specs.ohms} Ω tweeter"
        specs.sizeInches !in 0.5..5.0 -> "${specs.sizeInches}\" tweeter"
        specs.sensitivityDb.outside(85.0, 120.0) -> "sensitivity ${specs.sensitivityDb} dB"
        else -> null
    }
    is SpeakerSpecs -> when {
        specs.rmsWatts !in 5..1_000 -> "speaker RMS ${specs.rmsWatts} W"
        specs.ohms !in 2.0..8.0 -> "${specs.ohms} Ω speaker"
        specs.sensitivityDb.outside(75.0, 115.0) -> "sensitivity ${specs.sensitivityDb} dB"
        specs.sensitivityVolts.outside(1.0, 4.0) -> "sensitivity measured at ${specs.sensitivityVolts} V"
        specs.mountingDepthInches.outside(0.5, 10.0) -> "mounting depth ${specs.mountingDepthInches}\""
        else -> null
    }
    is HeadUnitSpecs -> when {
        specs.preoutPairs !in 0..4 -> "${specs.preoutPairs} preout pairs"
        specs.preoutVolts.outside(1.0, 10.0) -> "preout ${specs.preoutVolts} V"
        specs.rmsWattsPerChannel?.let { it !in 5..100 } == true -> "built-in ${specs.rmsWattsPerChannel} W RMS"
        else -> null
    }
    is EnclosureSpecs -> when {
        specs.subSizeInches !in SUB_SIZES -> "box for ${specs.subSizeInches}\" subs"
        specs.subCount !in 1..4 -> "box for ${specs.subCount} subs"
        specs.netCuFt !in 0.2..15.0 -> "box volume ${specs.netCuFt} ft³"
        specs.tuningHz.outside(20.0, 60.0) -> "tuned to ${specs.tuningHz} Hz"
        specs.portAreaSqIn.outside(5.0, 400.0) -> "port area ${specs.portAreaSqIn} sq in"
        specs.mountingDepthInches.outside(2.0, 30.0) -> "takes subs ${specs.mountingDepthInches}\" deep"
        listOf(specs.widthInches, specs.heightInches, specs.depthInches).any { it.outside(3.0, 80.0) } -> "outside size out of range"
        else -> null
    }
    is WiringKitSpecs -> when {
        specs.powerGauge !in GAUGES -> "${specs.powerGauge} AWG kit"
        specs.fuseAmps !in 20..500 -> "${specs.fuseAmps} A fuse"
        specs.powerLengthFeet?.let { it !in 3..30 } == true -> "${specs.powerLengthFeet} ft power cable"
        else -> null
    }
    is Big3KitSpecs -> when {
        specs.gauge !in GAUGES -> "${specs.gauge} AWG Big 3 kit"
        specs.powerCableFeet !in 1..20 || specs.groundCableFeet !in 1..20 -> "cable lengths out of range"
        else -> null
    }
}

private fun Double?.outside(min: Double, max: Double) = this != null && this !in min..max

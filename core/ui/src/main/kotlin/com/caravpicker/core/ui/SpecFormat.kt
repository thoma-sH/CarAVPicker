package com.caravpicker.core.ui

import com.caravpicker.core.domain.AlternatorSpecs
import com.caravpicker.core.domain.AmpClass
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.BatteryChemistry
import com.caravpicker.core.domain.BatterySpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.DinSize
import com.caravpicker.core.domain.DistributionBlockSpecs
import com.caravpicker.core.domain.DspSpecs
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.FuseKind
import com.caravpicker.core.domain.FuseSpecs
import com.caravpicker.core.domain.FuseStyle
import com.caravpicker.core.domain.HeadUnitFeature
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.LineOutputConverterSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TerminalKind
import com.caravpicker.core.domain.TerminalSpecs
import com.caravpicker.core.domain.Tier
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.core.domain.WireMaterial
import com.caravpicker.core.domain.WireSpecs
import com.caravpicker.core.domain.WireUse
import com.caravpicker.core.domain.WiringKitSpecs

private const val SEPARATOR = " · "

fun PartSpecs.summary(): String = when (this) {
    is HeadUnitSpecs -> listOfNotNull(dinSize.label(), preoutLabel(), connectivityLabel())
        .joinToString(SEPARATOR)

    is SpeakerSpecs -> listOf(
        "${size.label} ${kind.name.lowercase()}",
        "$rmsWatts W RMS",
        ohms.ohmsLabel(),
    ).joinToString(SEPARATOR)

    is TweeterSpecs -> listOf(
        "${sizeInches.trimmed()}\" ${kind.name.lowercase()}",
        "$rmsWatts W RMS",
        ohms.ohmsLabel(),
    ).joinToString(SEPARATOR)

    is SubwooferSpecs -> listOf("$sizeInches\"", coilLabel(), "$rmsWatts W RMS").joinToString(SEPARATOR)

    is AmplifierSpecs -> {
        val top = ratings.minBy { it.ohms }
        val speakers = "${top.rmsWatts} W${perChannelSuffix()} @ ${top.ohms.ohmsLabel()}"
        val subChannel = subRatings.minByOrNull { it.ohms }?.let { " + ${it.rmsWatts} W @ ${it.ohms.ohmsLabel()}" }.orEmpty()
        "${channelLabel()}$SEPARATOR$speakers$subChannel"
    }

    is DspSpecs -> listOfNotNull(
        "$inputs in, $outputs out",
        if (speakerLevelInputs) "Speaker-level in" else "RCA in",
        if (bluetooth) "Bluetooth" else null,
    ).joinToString(SEPARATOR)

    is LineOutputConverterSpecs -> listOfNotNull(
        "$channels ch",
        active?.let { if (it) "Active" else "Passive" },
        maxInputWatts?.let { "$it W in" },
    ).joinToString(SEPARATOR)

    is EnclosureSpecs -> listOf(
        "$subCount × $subSizeInches\"",
        boxType.name,
        "${netCuFt.trimmed()} ft³",
    ).joinToString(SEPARATOR)

    is WiringKitSpecs -> "${awgLabel(powerGauge)} AWG ${material.label()}$SEPARATOR$fuseAmps A fuse"

    is Big3KitSpecs ->
        "${awgLabel(gauge)} AWG ${material.label()}$SEPARATOR$powerCableFeet ft power, $groundCableFeet ft ground"

    is WireSpecs -> "${awgLabel(gauge)} AWG ${copperLabel()}$SEPARATOR${use.label()}"

    is BatterySpecs -> listOfNotNull(chemistry.label(), "$ampHours Ah", groupSize?.let { "Group $it" })
        .joinToString(SEPARATOR)

    is AlternatorSpecs -> "$amps A$SEPARATOR${makesLabel()}"

    is FuseSpecs -> when (kind) {
        FuseKind.Fuse -> listOfNotNull(
            "${style.label()} fuse",
            amps?.let { "$it A" },
            if (count > 1) "$count pack" else null,
        ).joinToString(SEPARATOR)
        FuseKind.Holder -> if (count > 1) "${style.label()} holder$SEPARATOR$count fuses" else "${style.label()} holder"
    }

    is DistributionBlockSpecs -> listOfNotNull(
        "${awgLabel(inputGauge)} AWG in",
        "$outputs × ${awgLabel(outputGauge)} AWG out",
        if (fused) "Fused" else null,
    ).joinToString(SEPARATOR)

    is TerminalSpecs -> listOfNotNull(
        kind.label(),
        gauge?.let { "${awgLabel(it)} AWG" },
        if (count > 1) "$count pack" else null,
    ).joinToString(SEPARATOR)
}

fun Double.trimmed(): String = if (this % 1.0 == 0.0) toLong().toString() else toString()

fun Double.ohmsLabel(): String = "${trimmed()}Ω"

fun SubwooferSpecs.coilLabel(): String = (if (voiceCoils > 1) "DVC " else "SVC ") + ohmsPerCoil.ohmsLabel()

fun AmplifierSpecs.channelLabel(): String = if (channels == 1) "Mono" else "$channels ch"

fun AmplifierSpecs.perChannelSuffix(): String = if (channels > 1) " × $speakerChannels" else ""

/** 0 is 1/0 and -1 is 2/0, the way the specs store the gauges thicker than 1. */
fun awgLabel(gauge: Int): String = if (gauge <= 0) "${1 - gauge}/0" else gauge.toString()

fun AmpClass.label(): String = when (this) {
    AmpClass.AB -> "A/B"
    AmpClass.D -> "D"
}

fun DinSize.label(): String = when (this) {
    DinSize.SingleDin -> "Single-DIN"
    DinSize.DoubleDin -> "Double-DIN"
}

fun WireMaterial.label(): String = when (this) {
    WireMaterial.Ofc -> "OFC"
    WireMaterial.Cca -> "CCA"
}

fun WireSpecs.copperLabel(): String = if (tinned) "Tinned OFC" else "OFC"

fun WireUse.label(): String = when (this) {
    WireUse.PowerGround -> "Power/ground"
    WireUse.Speaker -> "Speaker"
    WireUse.Remote -> "Remote"
}

fun BatteryChemistry.label(): String = when (this) {
    BatteryChemistry.Agm -> "AGM"
    BatteryChemistry.Lithium -> "Lithium"
    BatteryChemistry.SodiumIon -> "Sodium-ion"
}

fun FuseStyle.label(): String = when (this) {
    FuseStyle.Anl -> "ANL"
    FuseStyle.MiniAnl -> "Mini ANL"
    FuseStyle.Manl -> "MANL"
    FuseStyle.Agu -> "AGU"
}

fun FuseKind.label(): String = when (this) {
    FuseKind.Fuse -> "Fuse"
    FuseKind.Holder -> "Holder"
}

fun TerminalKind.label(): String = when (this) {
    TerminalKind.RingTerminal -> "Ring terminals"
    TerminalKind.Ferrule -> "Ferrules"
    TerminalKind.BatteryTerminal -> "Battery terminals"
    TerminalKind.HeatShrink -> "Heat shrink"
}

fun Tier.label(): String = when (this) {
    Tier.BudgetSq -> "Budget SQ"
    Tier.BudgetSpl -> "Budget SPL"
    Tier.MidSq -> "Mid-level SQ"
    Tier.MidSpl -> "Mid-level SPL"
    Tier.HighEndSq -> "High-end SQ"
    Tier.CompetitionSpl -> "Competition SPL"
}

/** "Chevrolet, GMC +3", the makes an alternator is listed for. */
fun AlternatorSpecs.makesLabel(): String {
    val makes = fits.map { it.make }.distinct().sorted()
    if (makes.size <= 2) return makes.joinToString()
    return "${makes.take(2).joinToString()} +${makes.size - 2}"
}

fun HeadUnitFeature.label(): String = when (this) {
    HeadUnitFeature.CarPlay -> "CarPlay"
    HeadUnitFeature.WirelessCarPlay -> "Wireless CarPlay"
    HeadUnitFeature.AndroidAuto -> "Android Auto"
    HeadUnitFeature.WirelessAndroidAuto -> "Wireless Android Auto"
    HeadUnitFeature.Bluetooth -> "Bluetooth"
}

private fun HeadUnitSpecs.preoutLabel(): String = when (preoutPairs) {
    0 -> "No preouts"
    1 -> "1 preout"
    else -> "$preoutPairs preouts"
}

private fun HeadUnitSpecs.connectivityLabel(): String? = when {
    HeadUnitFeature.WirelessCarPlay in features -> HeadUnitFeature.WirelessCarPlay.label()
    HeadUnitFeature.CarPlay in features -> HeadUnitFeature.CarPlay.label()
    HeadUnitFeature.Bluetooth in features -> HeadUnitFeature.Bluetooth.label()
    else -> null
}

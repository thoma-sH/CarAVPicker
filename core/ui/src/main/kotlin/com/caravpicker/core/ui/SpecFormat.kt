package com.caravpicker.core.ui

import com.caravpicker.core.domain.AmpClass
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.DinSize
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.HeadUnitFeature
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.core.domain.WireMaterial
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
        "${channelLabel()}$SEPARATOR${top.rmsWatts} W${perChannelSuffix()} @ ${top.ohms.ohmsLabel()}"
    }

    is EnclosureSpecs -> listOf(
        "$subCount × $subSizeInches\"",
        boxType.name,
        "${netCuFt.trimmed()} ft³",
    ).joinToString(SEPARATOR)

    is WiringKitSpecs -> "${awgLabel(powerGauge)} AWG ${material.label()}$SEPARATOR$fuseAmps A fuse"

    is Big3KitSpecs ->
        "${awgLabel(gauge)} AWG ${material.label()}$SEPARATOR$powerCableFeet ft power, $groundCableFeet ft ground"
}

fun Double.trimmed(): String = if (this % 1.0 == 0.0) toLong().toString() else toString()

fun Double.ohmsLabel(): String = "${trimmed()}Ω"

fun SubwooferSpecs.coilLabel(): String = (if (voiceCoils > 1) "DVC " else "SVC ") + ohmsPerCoil.ohmsLabel()

fun AmplifierSpecs.channelLabel(): String = if (channels == 1) "Mono" else "$channels ch"

fun AmplifierSpecs.perChannelSuffix(): String = if (channels > 1) " × $channels" else ""

fun awgLabel(gauge: Int): String = if (gauge == 0) "1/0" else gauge.toString()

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

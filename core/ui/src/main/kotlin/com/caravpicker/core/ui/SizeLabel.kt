package com.caravpicker.core.ui

import com.caravpicker.core.domain.AlternatorSpecs
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.BatterySpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.DistributionBlockSpecs
import com.caravpicker.core.domain.DspSpecs
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.FuseSpecs
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.LineOutputConverterSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TerminalSpecs
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.core.domain.WireSpecs
import com.caravpicker.core.domain.WiringKitSpecs

/** The size people shop a part by: 12", 6x9", Mono, 4 ch, Double-DIN, 1/0 AWG or 100 Ah. */
fun PartSpecs.sizeLabel(): String = when (this) {
    is HeadUnitSpecs -> dinSize.label()
    is SpeakerSpecs -> size.label
    is TweeterSpecs -> "${sizeInches.trimmed()}\""
    is SubwooferSpecs -> "$sizeInches\""
    is AmplifierSpecs -> channelLabel()
    is DspSpecs -> "$outputs ch out"
    is LineOutputConverterSpecs -> "$channels ch"
    is EnclosureSpecs -> "$subSizeInches\""
    is WiringKitSpecs -> "${awgLabel(powerGauge)} AWG"
    is Big3KitSpecs -> "${awgLabel(gauge)} AWG"
    is WireSpecs -> "${awgLabel(gauge)} AWG"
    is BatterySpecs -> "$ampHours Ah"
    is AlternatorSpecs -> "$amps A"
    is FuseSpecs -> style.label()
    is DistributionBlockSpecs -> "${awgLabel(inputGauge)} AWG"
    is TerminalSpecs -> gauge?.let { "${awgLabel(it)} AWG" } ?: "Any gauge"
}

/** Puts size labels in reading order: 8" before 10", Mono before 4 ch, 1/0 AWG before 4 AWG. */
internal fun PartSpecs.sizeOrder(): Int = when (this) {
    is HeadUnitSpecs -> dinSize.ordinal
    is SpeakerSpecs -> size.ordinal
    is TweeterSpecs -> (sizeInches * 100).toInt()
    is SubwooferSpecs -> sizeInches
    is AmplifierSpecs -> channels
    is DspSpecs -> outputs
    is LineOutputConverterSpecs -> channels
    is EnclosureSpecs -> subSizeInches
    is WiringKitSpecs -> powerGauge
    is Big3KitSpecs -> gauge
    is WireSpecs -> gauge
    is BatterySpecs -> ampHours
    is AlternatorSpecs -> amps
    is FuseSpecs -> style.ordinal
    is DistributionBlockSpecs -> inputGauge
    is TerminalSpecs -> gauge ?: 100
}

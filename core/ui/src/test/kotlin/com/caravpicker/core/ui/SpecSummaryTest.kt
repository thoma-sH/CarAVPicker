package com.caravpicker.core.ui

import com.caravpicker.core.domain.AmpClass
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.BoxType
import com.caravpicker.core.domain.DinSize
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.HeadUnitFeature
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PowerRating
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSize
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.WireMaterial
import com.caravpicker.core.domain.WireSpecs
import com.caravpicker.core.domain.WireUse
import com.caravpicker.core.domain.WiringKitSpecs
import org.junit.Assert.assertEquals
import org.junit.Test

class SpecSummaryTest {
    @Test
    fun subwooferShowsCoilsAndPower() {
        val sub = SubwooferSpecs(sizeInches = 12, rmsWatts = 1250, voiceCoils = 2, ohmsPerCoil = 2.0)
        assertEquals("12\" · DVC 2Ω · 1250 W RMS", sub.summary())
    }

    @Test
    fun monoAmpShowsLowestLoadRating() {
        val amp = AmplifierSpecs(
            channels = 1,
            ampClass = AmpClass.D,
            ratings = listOf(PowerRating(4.0, 500), PowerRating(2.0, 800), PowerRating(1.0, 1200)),
        )
        assertEquals("Mono · 1200 W @ 1Ω", amp.summary())
    }

    @Test
    fun multiChannelAmpShowsPerChannelPower() {
        val amp = AmplifierSpecs(
            channels = 4,
            ampClass = AmpClass.D,
            ratings = listOf(PowerRating(4.0, 100), PowerRating(2.0, 140)),
        )
        assertEquals("4 ch · 140 W × 4 @ 2Ω", amp.summary())
    }

    @Test
    fun speakerShowsSizeKindAndImpedance() {
        val speaker = SpeakerSpecs(size = SpeakerSize.SixHalf, kind = SpeakerKind.Coaxial, rmsWatts = 60, ohms = 4.0)
        assertEquals("6.5\" coaxial · 60 W RMS · 4Ω", speaker.summary())
    }

    @Test
    fun headUnitPrefersWirelessCarPlay() {
        val headUnit = HeadUnitSpecs(
            dinSize = DinSize.DoubleDin,
            preoutPairs = 3,
            features = setOf(HeadUnitFeature.CarPlay, HeadUnitFeature.WirelessCarPlay),
        )
        assertEquals("Double-DIN · 3 preouts · Wireless CarPlay", headUnit.summary())
    }

    @Test
    fun enclosureKeepsFractionalVolume() {
        val box = EnclosureSpecs(subSizeInches = 12, subCount = 1, boxType = BoxType.Sealed, netCuFt = 0.66)
        assertEquals("1 × 12\" · Sealed · 0.66 ft³", box.summary())
    }

    @Test
    fun zeroGaugeReadsAsOneAught() {
        val kit = WiringKitSpecs(powerGauge = 0, material = WireMaterial.Ofc, fuseAmps = 250)
        assertEquals("1/0 AWG OFC · 250 A fuse", kit.summary())
    }

    @Test
    fun big3KitShowsGaugeAndCableLengths() {
        val kit = Big3KitSpecs(gauge = 0, material = WireMaterial.Ofc, powerCableFeet = 6, groundCableFeet = 8)
        assertEquals("1/0 AWG OFC · 6 ft power, 8 ft ground", kit.summary())
    }

    @Test
    fun wireShowsGaugeCopperAndUse() {
        assertEquals("2/0 AWG Tinned OFC · Power/ground", WireSpecs(gauge = -1, use = WireUse.PowerGround, tinned = true).summary())
        assertEquals("12 AWG OFC · Speaker", WireSpecs(gauge = 12, use = WireUse.Speaker).summary())
        assertEquals("4/0 AWG", WireSpecs(gauge = -3, use = WireUse.PowerGround).sizeLabel())
    }

    @Test
    fun halfOhmKeepsDecimal() {
        assertEquals("0.5Ω", 0.5.ohmsLabel())
    }
}

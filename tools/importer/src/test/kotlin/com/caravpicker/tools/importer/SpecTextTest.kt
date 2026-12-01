package com.caravpicker.tools.importer

import com.caravpicker.core.domain.AmpClass
import com.caravpicker.core.domain.PowerRating
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSize
import com.caravpicker.core.domain.TweeterKind
import com.caravpicker.core.domain.WireUse
import com.caravpicker.tools.importer.sources.speakerModelName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

// Every string here was copied from a real store page.
class SpecTextTest {
    @Test
    fun wattsReadsLabelledAndBareNumbers() {
        assertEquals(1200, watts("1200 Watts x 1 Channel (14.4v)"))
        assertEquals(60, watts("4 x 60W"))
        assertEquals(2000, watts("2,000 W"))
        assertEquals(600, watts("600"))
        assertNull(watts("Yes"))
    }

    @Test
    fun pairRatingsAreHalved() {
        assertEquals(30, wattsPerSpeaker("60 Watts (Pair)"))
        assertEquals(40, wattsPerSpeaker("40W (RMS) | 80W (MAX)"))
    }

    @Test
    fun voiceCoilsInEveryStoreFormat() {
        assertEquals(VoiceCoils(2, 2.0), voiceCoils("Dual 2 Ω"))
        assertEquals(VoiceCoils(2, 4.0), voiceCoils("DUAL 4 OHM"))
        assertEquals(VoiceCoils(2, 1.0), voiceCoils("1+1 OHMS"))
        assertEquals(VoiceCoils(2, 2.0), voiceCoils("2-Ohm Dual"))
        assertEquals(VoiceCoils(1, 4.0), voiceCoils("Single 4-Ohm"))
        assertEquals(VoiceCoils(2, 4.0), voiceCoils("D4"))
        assertNull(voiceCoils("4 Ohms"))
        assertNull(voiceCoils("Default Title"))
    }

    @Test
    fun voiceCoilsInModelCodes() {
        assertEquals(VoiceCoils(2, 4.0), voiceCoilsInCode("SW-HZS12D4"))
        assertEquals(VoiceCoils(1, 4.0), voiceCoilsInCode("PSW12.4S"))
        assertEquals(VoiceCoils(2, 2.0), voiceCoilsInCode("IXS10.2D"))
        assertEquals("D2", VoiceCoils(2, 2.0).code)
    }

    @Test
    fun boxVolumes() {
        assertEquals(1.25, cubicFeet("1.25 Cubic Ft"))
        assertEquals(1.0, cubicFeet("1.0cu ft"))
        assertEquals(0.66, cubicFeet("0.66 ft3"))
        assertEquals(2.0, cubicFeet("2.00 ft³"))
        assertEquals(0.82, cubicFeet("28.3 Liters, 0.82 Cu. Ft."))
        assertEquals(0.75, cubicFeet(".75cu ft"))
    }

    @Test
    fun inchesWithFractionsAndCurlyQuotes() {
        assertEquals(6.125, inches("6-1/8\"")!!, 0.001)
        assertEquals(11.19, inches("11.19” / 284mm")!!, 0.001)
        assertEquals(15.0, inches("15-Inch")!!, 0.001)
        assertEquals(12.0, inches("Godzilla 12″ Car Subwoofer")!!, 0.001)
        assertEquals(12, subSize("12\""))
        assertNull(subSize("6.5\""))
    }

    @Test
    fun speakerSizes() {
        assertEquals(SpeakerSize.SixByNine, speakerSize("6\" x 9\""))
        assertEquals(SpeakerSize.SixHalf, speakerSize("6-1/2\""))
        assertEquals(SpeakerSize.FourBySix, speakerSize("4x6\""))
        assertEquals(SpeakerSize.Ten, speakerSize("10” / 260mm"))
        assertNull(speakerSize("2.75\""))
    }

    @Test
    fun wireGaugesAndFuses() {
        assertEquals(0, gauge("1/0 GA"))
        assertEquals(0, gauge("0GA"))
        assertEquals(4, gauge("4 Gauge"))
        assertEquals(50, amps("2 x 25A (50A)"))
        assertEquals(120, amps("40A x 3"))
        assertEquals(100, amps("100 Amp"))
        assertEquals(setOf(100, 150), fuseRatings("Mini ANL Fuse Holder with 100 Amp Fuse … Mini ANL-150A"))
    }

    @Test
    fun thickGaugesAreStoredBelowZero() {
        assertEquals(-1, gauge("Sky High Car Audio OFC 2/0 XL Gauge - By the Foot"))
        assertEquals(-3, gauge("Sky High Car Audio Tinned OFC 4/0 XL Gauge - By the Foot"))
        assertEquals(0, gauge("DOWN4SOUND | 1/0 TINNED OFC WIRE (BLUE) | BY THE FOOT"))
        assertEquals(14, gauge("DOWN4SOUND | 14G OFC SPEAKER WIRE (BLUE/CLEAR) | BY THE FOOT"))
    }

    @Test
    fun wireUseAndCopper() {
        assertEquals(WireUse.Speaker, wireUse("Kord Ultra Flex Oxygen Free Copper Speaker Wire"))
        assertEquals(WireUse.Remote, wireUse("Kolossus Kable 18 Gauge Blue Primary / Remote Wire"))
        assertEquals(WireUse.PowerGround, wireUse("Kolossus Flex Tinned OFC Battery Power/Ground Wire"))
        assertNull(wireUse("Sky High Car Audio OFC 4 Gauge - By the Foot"))
        requireOfc("Kolossus Flex Tinned OFC Battery Power/Ground Wire")
        val cca = assertThrows(SkipException::class.java) { requireOfc("KCA Kandy Kable CCA Battery Power / Ground Wire") }
        assertEquals(CCA_LEFT_OUT, cca.reason)
    }

    @Test
    fun cableLengthsInKitContents() {
        val ds18 = "3 ft. Black Ground Cable: 21mm² OD: 10mm 17 ft. Red Power Cable: 21mm²"
        assertEquals(17, cableFeet(ds18, "power"))
        assertEquals(17, cableFeet("17 feet of 0-gauge red super flex-twist power cable", "power"))
        assertEquals(6, cableFeet("1 x 6ft power / 2x 4 ft ground", "power"))
        assertEquals(8, cableFeet("1 x 6ft power / 2x 4 ft ground", "ground"))
    }

    @Test
    fun headUnitSpecs() {
        assertEquals(3, preoutPairs("6-ch"))
        assertEquals(2.0, volts("2V"))
        assertEquals(1, channelCount("1-Channel (Mono)"))
        assertEquals(4, channelCount("4CH"))
    }

    @Test
    fun classMustBeStated() {
        assertEquals(AmpClass.D, ampClass("SAEv4-2000.1D Class D amplifier"))
        assertEquals(AmpClass.AB, ampClass("Hi-fidelity Class A/B design"))
        assertEquals(AmpClass.AB, classField("Analog (AB)"))
        assertEquals(AmpClass.D, classField("Digital (D)"))
        assertEquals(AmpClass.AB, classField("A/B"))
        assertNull(ampClass("4-channel full-range amplifier"))
        assertNull(ampClass("CH1-4 Class A/B, CH5 Class D"))
        assertEquals(AmpClass.AB, ampClassInModel("RP-150.4AB"))
        assertEquals(AmpClass.D, ampClassInModel("SFB-1000D v.2"))
        assertNull(ampClassInModel("HZ-1500"))
    }

    @Test
    fun speakerKinds() {
        assertEquals(SpeakerKind.Coaxial, speakerKind("2-Way Coaxial Speakers"))
        assertEquals(SpeakerKind.Coaxial, speakerKind("6.5\" Coaxial Sealed Back Loudspeaker with Bullet Tweeter"))
        assertEquals(SpeakerKind.Component, speakerKind("2-Way Component Speaker Set"))
        assertEquals(SpeakerKind.Midrange, speakerKind("PRO 6.5\" Mid-Range Loudspeaker with Bullet"))
        assertNull(speakerKind("Component Tweeter"))
        assertNull(speakerKind("Compression Horn Driver"))
    }

    @Test
    fun aTwoWaySpeakerWithoutTheWordComponentIsACoaxial() {
        assertEquals(SpeakerKind.Coaxial, speakerKind("Kappa 63XF 6-1/2\" (165mm) Two-way Car Speaker - Pair"))
        assertEquals(SpeakerKind.Coaxial, speakerKind("Kappa 693M 6\" x 9\" Three-way Car Speaker"))
        assertEquals(SpeakerKind.Component, speakerKind("Club 64C 6.5 Inch Two Way Component Car Speaker System"))
        assertNull(speakerKind("REF757T 0.75 Inch Car Tweeters - Pair"))
    }

    @Test
    fun proAudioSpeakersAreMidrangesButHornsAreNot() {
        assertEquals(SpeakerKind.Midrange, speakerKind("DOWN4SOUND | PRO AUDIO 6.5\" D4S-65 V2 MIDRANGE | 200W RMS | 4 OHM - SINGLE"))
        assertEquals(SpeakerKind.Midrange, speakerKind("DOWN4SOUND | HEXICONE XMR 65 | 6.5\" CARBON FIBER PRO AUDIO SPEAKER | 200W RMS | 4 OHM"))
        assertNull(speakerKind("PRO-DN 2\" Throat Bolt On Compression Driver with Spacer"))
    }

    @Test
    fun tweeterKindsComeFromTheTitle() {
        assertEquals(TweeterKind.Bullet, tweeterKind("3.8\" Super Bullet Tweeter | 250W RMS 1.5\" Titanium 4-Ohm Vc"))
        assertEquals(TweeterKind.Horn, tweeterKind("TX-35D // 3.5\" 480 Watt Titanium Super Tweeters, Pair"))
        assertEquals(TweeterKind.Horn, tweeterKind("4\" High Compression Neodymium Tweeter | 150W 1.25\" Polyimide"))
        assertEquals(TweeterKind.Dome, tweeterKind("Club 194T 0.75 Inch Edge Driven Dome Car Tweeters - Pair"))
        assertNull(tweeterKind("2\" Throat Bolt on Driver 360 Watts 2.5\" Polyimide Vc 8-Ohm"))
        assertNull(tweeterKind("REF757T 0.75 Inch Car Tweeters - Pair"))
    }

    @Test
    fun singleOrPairIsReadNeverGuessed() {
        assertEquals(true, soldSingly("Single"))
        assertEquals(true, soldSingly("Single Unit"))
        assertEquals(true, soldSinglyInText("loud, clear, and responsive pro audio builds. SOLD INDIVIDUALLY"))
        assertNull(soldSinglyInText("each is designed for a different type of system"))
        assertEquals(false, soldSingly("Pair"))
        assertEquals(false, soldSingly(" Pair"))
        assertNull(soldSingly("Octagonal 8\" Mid-Range Loudspeaker 400 Watts Rms 8-Ohm"))
    }

    @Test
    fun worldWideStereoModelNamesStopBeforeTheSize() {
        assertEquals("Kappa 63XF", speakerModelName("Kappa 63XF 6-1/2\" (165mm) Two-way Car Speaker - Pair"))
        assertEquals("Stage3 968M", speakerModelName("Stage3 968M 6\" x 9\" 3-Way Speakers - Pair"))
        assertEquals("REF607FSL", speakerModelName("REF607FSL Shallow Mount 6.5 Inch 2 Way Coaxial Car Speakers"))
        assertEquals("Shock Wave 150W65", speakerModelName("Shock Wave 150W65 6.5 Inch Midrange Car Speakers - Pair"))
        assertEquals("KFC-X175", speakerModelName("KFC-X175 2-Way 6.5\" eXcelon Coaxial Speakers - Pair"))
        assertEquals("DMX958XR", speakerModelName("DMX958XR eXcelon 6.8\" Digital Multimedia Bluetooth Receiver"))
    }

    @Test
    fun ratingRows() {
        assertEquals(PowerRating(2.0, 800), ratingFromRow("RMS Power at 2 Ohms", "800 Watts x 1 Channel (14.4v)"))
        assertEquals(PowerRating(2.0, 230), ratingFromRow("RMS Power @ 2Ω:", "230 Watt x 6-Ch (14.4v)"))
        assertEquals(PowerRating(4.0, 60), ratingFromRow("RMS Power @ 4 ohms", "4 x 60W"))
        assertNull(ratingFromRow("RMS Power at 4 Ohms (Bridged)", "500 Watts x 2 Channels"))
        assertNull(ratingFromRow("Certified (RMS) Power at 1 Ohm", "1,213 Watts x 1 Channel (13.76v)"))
    }

    @Test
    fun ratingsInRunningText() {
        val sundown = "2,000 x 1 @ 1 ohms RMS 1,300 x 1 @ 2 ohms RMS 875 x 1 @ 4 ohms RMS Class D amplifier"
        assertEquals(ratings(4.0 to 875, 2.0 to 1300, 1.0 to 2000), ampRatings(ratingsInText(sundown), 1))

        val down4Sound = "RMS Power: 1 ohm: 2800W x 1 @ 14.4V 2 ohms: 1800W x 1 @ 14.4V 4 ohms: 800W x 1 2 ohm Linked: 5600W x 1"
        assertEquals(ratings(4.0 to 800, 2.0 to 1800, 1.0 to 2800), ampRatings(ratingsInText(down4Sound), 1))

        val fourChannel = "RMS POWER: 120W x 4 @ 14.4V - 2 ohms RMS POWER: 90W x 4 @ 14.4V - 4 ohms"
        assertEquals(ratings(4.0 to 90, 2.0 to 120), ampRatings(ratingsInText(fourChannel), 4))

        val pioneer = "500 W  x 1-Channel - 4 Ohm, 1200 W x 1-Channel - 1 Ohm, 800 W x 1-Channel - 2 Ohm"
        assertEquals(ratings(4.0 to 500, 2.0 to 800, 1.0 to 1200), ampRatings(ratingsInText(pioneer), 1))
    }

    @Test
    fun ratingsWithoutAChannelCountOnlyCountWhenNothingStricterIsThere() {
        val sundown = "600 @ 1 ohms RMS 350 @ 2 ohms RMS 250 @ 4 ohms RMS Variable 12dB low pass filter"
        assertEquals(ratings(4.0 to 250, 2.0 to 350, 1.0 to 600), ampRatings(ratingsInText(sundown), 1))

        val team = "delivers a staggering 10,000 watts RMS at 1 ohm. Strapped, it makes up to 20,000 watts RMS."
        assertEquals(ratings(1.0 to 10_000), ampRatings(ratingsInText(team), 1))

        // The "1 @ 1 ohms RMS" inside this line must not become a 1 W rating.
        assertEquals(ratings(1.0 to 2000), ampRatings(ratingsInText("2,000 x 1 @ 1 ohms RMS"), 1))
    }

    @Test
    fun bridgedAndLinkedRatingsDontCount() {
        val bridged = "450 x 2 @ 4 ohms RMS (Bridged) 225 x 4 @ 2 ohm RMS 150 x 4 @ 4 ohms RMS"
        assertEquals(ratings(4.0 to 150, 2.0 to 225), ampRatings(ratingsInText(bridged), 4))

        val linked = "4,000 x 1 @ 2 ohms RMS (when linked) 2,000 x 1 @ 1 ohms RMS mono 1,000 x 1 @ 2 ohms RMS mono"
        assertEquals(ratings(2.0 to 1000, 1.0 to 2000), ampRatings(ratingsInText(linked), 1))
    }

    @Test
    fun twoFiguresForOneLoadGiveNoRatings() {
        assertNull(ampRatings(listOf(TextRating(2.0, 500, 1), TextRating(2.0, 900, 1)), 1))
    }

    @Test
    fun preoutsInHeadUnitDescriptions() {
        assertEquals(3, preoutCount("Front USB & AUX IN 3 Preouts 5.0V Amazon Alexa Compatible"))
        assertEquals(3, preoutCount("Built-in Bluetooth, HD Radio & WiFi 3 Pre outs 5V Smartphone Connectivity"))
        assertEquals(3, preoutCount("2 Preouts 2.5V & Subwoofer Out Wireless Mirroring"))
        assertEquals(3, preoutCount("can be added using the three sets of true 4V preamp outputs with front, rear, and subwoofer control"))
        assertEquals(3, preoutCount("With three pre-outs you can add components of your choice"))
        assertEquals(3, preoutCount("16-band EQ 4V/6CH Preamp Outputs Subwoofer Controls"))
        assertEquals(3, preoutCount("The JBL Legend 700 features 6ch/ 4-volt preamp outputs (Front/Rear/Subwoofer)."))
        assertEquals(3, preoutCount("Short Chassis Design Front, Rear, Sub Preouts - 2.5V Rear Camera Input"))
        assertEquals(3, preoutCount("Camera Input: 2 RCA USB Input: 1 4V Pre-Outs: 3 Built-in Amplifier: 16W RMS x 4"))
        assertEquals(3, preoutCount("Max Power Output: 50 W x 4-ch 4 ohm RCA Preamp Outputs: 6-ch RCA Preout Voltage: 2V RMS"))
        assertEquals(3, preoutCount("camera input outputs: 6-channel preamp outputs (4-volt front, rear, subwoofer)"))
        assertEquals(3, preoutCount("Line Output Terminals 2Preouts + Sub WF (Mono) Pre-output Level/Impedance 2.5V"))
        assertEquals(3, preoutCount("dedicated front, rear, and subwoofer pre-outs provide the flexibility"))
        // A voltage isn't a count, and "subwoofer via pre-out" doesn't say how many.
        assertNull(preoutCount("Higher resolution 5 Volt RCA Pre-outs"))
        assertNull(preoutCount("each of the 5 addressable channels (4 speakers + subwoofer via pre-out)"))
    }

    @Test
    fun preoutVoltage() {
        assertEquals(5.0, preoutVolts("3 Preouts 5.0V")!!, 0.0)
        assertEquals(2.5, preoutVolts("Front, Rear, Sub Preouts - 2.5V")!!, 0.0)
        assertEquals(4.0, preoutVolts("three sets of true 4V preamp outputs")!!, 0.0)
        assertEquals(5.0, preoutVolts("5 Volt RCA Pre-outs")!!, 0.0)
        assertEquals(4.0, preoutVolts("4V/6CH Preamp Outputs")!!, 0.0)
        assertEquals(4.0, preoutVolts("6ch/ 4-volt preamp outputs")!!, 0.0)
        assertEquals(5.0, preoutVolts("Output frequency band: 20 to 88,000Hz Preout level (V): 5V / 10kOhms")!!, 0.0)
        assertEquals(4.0, preoutVolts("4.0V High-Voltage 3 Pre-Outs Equipped with three RCA terminals")!!, 0.0)
        assertNull(preoutVolts("Three pre-outs mean you can hook up external amplifiers"))
    }

    @Test
    fun subCountsInBoxNames() {
        assertEquals(1, subCount("American Bass Single 12\" XFL Ported Enclosure"))
        assertEquals(2, subCount("American Bass Dual 15\" XMAXXX Monster Ported Enclosure"))
        assertEquals(3, subCount("Triple 12\""))
        assertEquals(3, subCount("TRU SPEC Prefab Three 10\" Sub Up Port Back Subwoofer Enclosure"))
        assertNull(subCount("Sealed"))
    }

    @Test
    fun idsReadNaturally() {
        assertEquals("skar-rp-1200-1d", productId("skar", "RP-1200.1D"))
        assertEquals("sundown-sa-series-v3-12-d2", productId("sundown", "SA-Series v.3 12\" D2"))
    }

    private fun ratings(vararg pairs: Pair<Double, Int>) = pairs.map { (ohms, watts) -> PowerRating(ohms, watts) }
}

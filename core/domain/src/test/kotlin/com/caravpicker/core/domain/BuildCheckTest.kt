package com.caravpicker.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildCheckTest {
    private fun line(id: String, specs: PartSpecs, quantity: Int = 1) = BuildLine(
        Product(
            id = id,
            brand = "Test",
            model = id,
            priceCents = 10_000,
            sourceUrl = "https://www.skaraudio.com/products/$id",
            specs = specs,
        ),
        quantity,
    )

    // Two dual 4 ohm 12s at 1,250 W each wire to 1, 4 or 16 ohms.
    private val subs = line("evl-12-d4", SubwooferSpecs(12, rmsWatts = 1_250, voiceCoils = 2, ohmsPerCoil = 4.0, portedCuFt = 2.25), quantity = 2)
    private val monoAmp = line("rp-2500", AmplifierSpecs(1, AmpClass.D, listOf(PowerRating(1.0, 2_500), PowerRating(2.0, 1_600), PowerRating(4.0, 900))))
    private val box = line("box", EnclosureSpecs(subSizeInches = 12, subCount = 2, boxType = BoxType.Ported, netCuFt = 4.5))
    private val kit = line("kit", WiringKitSpecs(powerGauge = 0, material = WireMaterial.Ofc, fuseAmps = 250))

    private val silverado = Vehicle("Chevrolet", "Silverado 1500", 2016)
    private val truck = VehicleInfo(
        make = "Chevrolet",
        model = "Silverado 1500",
        yearFrom = 2014,
        yearTo = 2018,
        body = BodyStyle.Truck,
        stockAlternatorAmps = 150,
        boxSpace = BoxSpace("under the rear seat", widthInches = 55.0, heightInches = 8.5, depthInches = 13.0),
        frontSpeaker = SpeakerSize.SixHalf,
        rearSpeaker = SpeakerSize.SixHalf,
        radio = RadioFit.SingleDin,
        aliases = listOf("Silverado"),
    )

    private fun notes(vararg lines: BuildLine, vehicle: Vehicle? = null, info: VehicleInfo? = null) =
        checkBuild(lines.toList(), vehicle, info)

    @Test
    fun subsWithoutAnAmpGetAWarning() {
        assertTrue(BuildNote.SubsNeedAmp in notes(subs, box))
    }

    @Test
    fun subsAreWiredToTheLoadThatMatchesTheAmp() {
        val note = notes(subs, monoAmp, box, kit).filterIsInstance<BuildNote.SubPower>().single()
        assertEquals(1.0, note.ohms, 0.0)
        assertEquals(2_500, note.ampWatts)
        assertEquals(NoteLevel.Good, note.level)
    }

    @Test
    fun ampThatCantTakeAnyLoadIsAProblem() {
        val twoOhmAmp = line("small", AmplifierSpecs(1, AmpClass.D, listOf(PowerRating(2.0, 500))))
        val single = line("svc", SubwooferSpecs(12, rmsWatts = 500, voiceCoils = 1, ohmsPerCoil = 4.0), quantity = 2)
        // Two 4 ohm subs make 2 or 8 ohms; the amp is only rated at 2, so that works.
        assertTrue(notes(single, twoOhmAmp).none { it is BuildNote.NoSubLoad })
        val threeSubs = line("svc", SubwooferSpecs(12, rmsWatts = 500, voiceCoils = 1, ohmsPerCoil = 4.0), quantity = 3)
        assertTrue(notes(threeSubs, twoOhmAmp).any { it is BuildNote.NoSubLoad && it.level == NoteLevel.Problem })
    }

    @Test
    fun wrongBoxIsCaught() {
        val oneSubBox = line("box1", EnclosureSpecs(subSizeInches = 12, subCount = 1, boxType = BoxType.Ported, netCuFt = 2.25))
        assertTrue(BuildNote.BoxDoesNotFit(BoxMismatch.Count) in notes(subs, monoAmp, oneSubBox))
    }

    @Test
    fun speakersNeedEnoughChannels() {
        val speakers = line("ts-a653", SpeakerSpecs(SpeakerSize.SixHalf, SpeakerKind.Coaxial, rmsWatts = 80, ohms = 4.0), quantity = 3)
        val fourChannel = line("4ch", AmplifierSpecs(4, AmpClass.D, listOf(PowerRating(4.0, 75), PowerRating(2.0, 125))))
        assertTrue(BuildNote.TooFewChannels(channels = 4, needed = 6) in notes(speakers, fourChannel))
    }

    @Test
    fun headUnitNeedsAPreoutPairPerAmp() {
        val oneSet = line("head-unit", HeadUnitSpecs(DinSize.DoubleDin, preoutPairs = 1))
        val fourChannel = line("4ch", AmplifierSpecs(4, AmpClass.D, listOf(PowerRating(4.0, 75))))
        // The mono amp takes one pair and the four-channel amp takes two.
        assertTrue(BuildNote.FewPreouts(pairs = 1, needed = 3) in notes(oneSet, monoAmp, fourChannel))
    }

    @Test
    fun fiveChannelAmpRunsTheSpeakersAndTheSub() {
        val fiveChannel = line(
            "5ch",
            AmplifierSpecs(
                channels = 5,
                ampClass = AmpClass.D,
                ratings = listOf(PowerRating(4.0, 75)),
                subRatings = listOf(PowerRating(2.0, 500), PowerRating(4.0, 300)),
            ),
        )
        val oneSub = line("svc", SubwooferSpecs(12, rmsWatts = 500, voiceCoils = 2, ohmsPerCoil = 4.0))
        val speakers = line("ts-a653", SpeakerSpecs(SpeakerSize.SixHalf, SpeakerKind.Coaxial, rmsWatts = 80, ohms = 4.0), quantity = 3)
        val headUnit = line("head-unit", HeadUnitSpecs(DinSize.DoubleDin, preoutPairs = 2))
        val found = notes(fiveChannel, oneSub, speakers, headUnit)
        // The sub is wired for the sub channel: 2 ohms gives the full 500 W.
        val power = found.filterIsInstance<BuildNote.SubPower>().single()
        assertEquals(2.0, power.ohms, 0.0)
        assertEquals(500, power.ampWatts)
        assertFalse(BuildNote.SubsNeedAmp in found)
        // Three pairs of speakers need six channels, and the amp has four for speakers.
        assertTrue(BuildNote.TooFewChannels(channels = 4, needed = 6) in found)
        // Front, rear and sub inputs take three preout pairs.
        assertTrue(BuildNote.FewPreouts(pairs = 2, needed = 3) in found)
        // 4 x 75 W plus 500 W from a class D amp is about 73 A.
        assertTrue(BuildNote.DrawNeedsVehicle(73) in found)
    }

    @Test
    fun drawIsNotJudgedUntilTheCarIsSet() {
        val found = notes(subs, monoAmp, box, kit)
        // 2,500 W from a class D amp is about 227 A.
        assertTrue(BuildNote.DrawNeedsVehicle(227) in found)
        assertTrue(found.none { it is BuildNote.PowerDraw })
    }

    @Test
    fun bigAmpOnTheCarsStockAlternatorGetsAWarning() {
        val draw = notes(subs, monoAmp, box, kit, vehicle = silverado, info = truck).filterIsInstance<BuildNote.PowerDraw>().single()
        assertEquals(227, draw.drawAmps)
        assertEquals(150, draw.alternatorAmps)
        assertTrue(draw.stockAlternator)
        assertEquals(NoteLevel.Warning, draw.level)
    }

    @Test
    fun factoryRadioNeedsAConverter() {
        val converter = line("lc2i", LineOutputConverterSpecs(channels = 2, active = true))
        val processor = line("dm-608", DspSpecs(inputs = 6, outputs = 8, speakerLevelInputs = true))
        assertTrue(BuildNote.NeedsLineOutput in notes(subs, monoAmp))
        assertFalse(BuildNote.NeedsLineOutput in notes(subs, monoAmp, converter))
        assertFalse(BuildNote.NeedsLineOutput in notes(subs, monoAmp, processor))
    }

    @Test
    fun converterCoversAHeadUnitWithNoPreouts() {
        val noPreouts = line("head-unit", HeadUnitSpecs(DinSize.SingleDin, preoutPairs = 0))
        val converter = line("lc2i", LineOutputConverterSpecs(channels = 2, active = true))
        assertTrue(BuildNote.FewPreouts(pairs = 0, needed = 1) in notes(noPreouts, monoAmp))
        assertTrue(notes(noPreouts, monoAmp, converter).none { it is BuildNote.FewPreouts })
    }

    @Test
    fun dspNeedsAnOutputPerAmpChannel() {
        val small = line("dsp", DspSpecs(inputs = 2, outputs = 4, speakerLevelInputs = false))
        val fourChannel = line("4ch", AmplifierSpecs(4, AmpClass.D, listOf(PowerRating(4.0, 75))))
        assertTrue(BuildNote.DspFewOutputs(outputs = 4, needed = 5) in notes(small, monoAmp, fourChannel))
    }

    @Test
    fun boxIsMeasuredAgainstTheCar() {
        val tall = line("tall", EnclosureSpecs(12, 2, BoxType.Ported, 4.5, widthInches = 32.0, heightInches = 15.0, depthInches = 18.0))
        val slim = line("slim", EnclosureSpecs(12, 2, BoxType.Sealed, 4.5, widthInches = 50.0, heightInches = 8.0, depthInches = 12.0))
        assertTrue(notes(subs, tall, vehicle = silverado, info = truck).any { it is BuildNote.BoxTooBig })
        assertTrue(notes(subs, slim, vehicle = silverado, info = truck).any { it is BuildNote.BoxFitsVehicle })
        // A box with no size listed can't be judged either way.
        assertTrue(notes(subs, box, vehicle = silverado, info = truck).none { it is BuildNote.BoxTooBig || it is BuildNote.BoxFitsVehicle })
    }

    @Test
    fun speakersAndRadioAreHeldToWhatTheCarTakes() {
        val sixByNines = line("6x9", SpeakerSpecs(SpeakerSize.SixByNine, SpeakerKind.Coaxial, rmsWatts = 60, ohms = 4.0))
        val doubleDin = line("head-unit", HeadUnitSpecs(DinSize.DoubleDin, preoutPairs = 3))
        val found = notes(sixByNines, doubleDin, vehicle = silverado, info = truck)
        assertTrue(BuildNote.SpeakerSizeNotStock(SpeakerSize.SixByNine, SpeakerSize.SixHalf, SpeakerSize.SixHalf) in found)
        assertTrue(BuildNote.RadioTooTall in found)
    }

    @Test
    fun fuseBiggerThanTheWireIsAProblem() {
        val thinWire = line("wire", WireSpecs(gauge = 4, use = WireUse.PowerGround))
        val bigFuse = line("fuse", FuseSpecs(FuseKind.Fuse, FuseStyle.Anl, amps = 300))
        assertTrue(BuildNote.FuseTooBig(300, 4) in notes(monoAmp, thinWire, bigFuse))
    }

    @Test
    fun ampsWithoutPowerWireGetAWarning() {
        assertTrue(BuildNote.NoPowerWire in notes(monoAmp))
        assertFalse(BuildNote.NoPowerWire in notes(monoAmp, kit))
    }

    @Test
    fun alternatorIsCheckedAgainstTheCar() {
        val alternator = line("270xp", AlternatorSpecs(270, listOf(VehicleFit("Chevrolet", "Silverado", "2.7L"))))
        assertTrue(BuildNote.SetVehicle in notes(alternator))
        assertTrue(notes(alternator, vehicle = silverado, info = truck).none { it is BuildNote.AlternatorNotForVehicle })
        assertTrue(notes(alternator, vehicle = Vehicle("Ford", "F-150", 2016)).any { it is BuildNote.AlternatorNotForVehicle })
    }

    @Test
    fun problemsComeFirst() {
        val levels = notes(subs, monoAmp, line("box1", EnclosureSpecs(10, 2, BoxType.Ported, 3.0))).map { it.level }
        assertEquals(levels.sorted(), levels)
        assertEquals(NoteLevel.Problem, levels.first())
    }
}

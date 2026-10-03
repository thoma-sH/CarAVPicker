package com.caravpicker.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FitTest {
    private val evl12d2 = SubwooferSpecs(
        sizeInches = 12,
        rmsWatts = 1250,
        voiceCoils = 2,
        ohmsPerCoil = 2.0,
        sealedCuFt = 1.75,
        portedCuFt = 2.0,
    )
    private val rp1200 = monoAmp(500, 800, 1200)
    private val saev42000 = monoAmp(875, 1300, 2000)
    private val fourChannel = AmplifierSpecs(
        channels = 4,
        ampClass = AmpClass.D,
        ratings = listOf(PowerRating(4.0, 100), PowerRating(2.0, 140)),
        fuseAmps = 40,
    )

    @Test
    fun oneDualTwoOhmSubWiresToOneOrFourOhms() {
        assertEquals(listOf(1.0, 4.0), subLoads(evl12d2, 1))
    }

    @Test
    fun twoDualFourOhmSubsWireToOneFourOrSixteenOhms() {
        assertEquals(listOf(1.0, 4.0, 16.0), subLoads(evl12d2.copy(ohmsPerCoil = 4.0), 2))
    }

    @Test
    fun singleCoilSubHasOneLoad() {
        assertEquals(listOf(4.0), subLoads(evl12d2.copy(voiceCoils = 1, ohmsPerCoil = 4.0), 1))
    }

    @Test
    fun ampCloseToSubPowerIsGreatAtOneOhm() {
        assertEquals(Match(Fit.Great, Note.AmpPower(1200, 1250, 1.0)), matchSubAmp(rp1200, evl12d2, 1))
    }

    @Test
    fun oversizedAmpPicksTheLoadClosestToSubPower() {
        assertEquals(Match(Fit.Okay, Note.AmpPower(875, 1250, 4.0)), matchSubAmp(saev42000, evl12d2, 1))
    }

    @Test
    fun multiChannelAmpIsNotAFitForSubs() {
        assertEquals(Fit.NoFit, matchSubAmp(fourChannel, evl12d2, 1).fit)
    }

    @Test
    fun ampThatCannotReachAnyLoadIsNotAFit() {
        val twoOhmOnly = AmplifierSpecs(1, AmpClass.D, listOf(PowerRating(2.0, 800)))
        assertEquals(Match(Fit.NoFit, Note.NoStableLoad), matchSubAmp(twoOhmOnly, evl12d2, 1))
    }

    @Test
    fun portedBoxWithMatchingVolumeIsGreat() {
        assertEquals(Fit.Great, matchBox(box(BoxType.Ported, 2.0), evl12d2, 1).fit)
    }

    @Test
    fun smallSealedBoxIsPoor() {
        assertEquals(Match(Fit.Poor, Note.BoxVolume(1.0, 1.75)), matchBox(box(BoxType.Sealed, 1.0), evl12d2, 1))
    }

    @Test
    fun boxForTwoSubsIsNotAFitForOne() {
        assertEquals(Fit.NoFit, matchBox(box(BoxType.Ported, 4.0, subCount = 2), evl12d2, 1).fit)
    }

    @Test
    fun sealedBoxForSubWithoutSealedRatingIsPoor() {
        val portedOnly = evl12d2.copy(sealedCuFt = null)
        assertEquals(Match(Fit.Poor, Note.BoxTypeNotRated(BoxType.Sealed)), matchBox(box(BoxType.Sealed, 1.0), portedOnly, 1))
    }

    @Test
    fun speakerAmpNeedsTwoChannelsPerPair() {
        val speaker = SpeakerSpecs(SpeakerSize.SixHalf, SpeakerKind.Coaxial, rmsWatts = 100, ohms = 4.0)
        assertEquals(Fit.Great, matchSpeakerAmp(fourChannel, speaker, pairs = 2).fit)
        assertEquals(Fit.NoFit, matchSpeakerAmp(rp1200, speaker, pairs = 1).fit)
    }

    @Test
    fun headUnitWithoutPreoutsIsPoorForAnAmp() {
        val noPreouts = HeadUnitSpecs(DinSize.SingleDin, preoutPairs = 0)
        assertEquals(Fit.Poor, matchHeadUnit(noPreouts, ampCount = 1).fit)
        assertEquals(Fit.Great, matchHeadUnit(noPreouts.copy(preoutPairs = 3), ampCount = 2).fit)
    }

    @Test
    fun wiringKitFuseAgainstDraw() {
        val cca120 = WiringKitSpecs(powerGauge = 4, material = WireMaterial.Cca, fuseAmps = 120)
        assertEquals(Fit.Okay, matchWiringKit(cca120, drawAmps = 109).fit)
        assertEquals(Fit.Great, matchWiringKit(cca120.copy(material = WireMaterial.Ofc), drawAmps = 109).fit)
        assertEquals(Fit.Poor, matchWiringKit(cca120, drawAmps = 160).fit)
    }

    @Test
    fun subPowerAgainstBassLevel() {
        assertEquals(Fit.Great, matchSubToLevel(evl12d2, 1, BassLevel.Loud).fit)
        assertEquals(Fit.Okay, matchSubToLevel(evl12d2, 2, BassLevel.Loud).fit)
    }

    @Test
    fun boxStepWaitsForASub() {
        val build = Build(SystemGoal.AddBass, BassLevel.Loud)
        assertNull(matchForStep(BuildStep.Enclosure, box(BoxType.Ported, 2.0), build, emptyMap()))
    }

    private fun monoAmp(at4: Int, at2: Int, at1: Int) = AmplifierSpecs(
        channels = 1,
        ampClass = AmpClass.D,
        ratings = listOf(PowerRating(4.0, at4), PowerRating(2.0, at2), PowerRating(1.0, at1)),
    )

    private fun box(type: BoxType, netCuFt: Double, subCount: Int = 1) =
        EnclosureSpecs(subSizeInches = 12, subCount = subCount, boxType = type, netCuFt = netCuFt)
}

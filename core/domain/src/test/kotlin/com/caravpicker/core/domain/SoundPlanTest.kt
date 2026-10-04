package com.caravpicker.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundPlanTest {
    private val coax91 = SpeakerSpecs(SpeakerSize.SixHalf, SpeakerKind.Coaxial, rmsWatts = 60, ohms = 4.0, sensitivityDb = 91.0)
    private val component = coax91.copy(kind = SpeakerKind.Component, rmsWatts = 80)

    @Test
    fun headUnitPowerDropsTheSpeakerAmpAndItsWiring() {
        val build = Build(SystemGoal.BetterSound, powerSource = PowerSource.HeadUnit)
        assertEquals(listOf(BuildStep.HeadUnit, BuildStep.Speakers), build.steps)
        assertEquals(0, build.plannedAmpCount)
    }

    @Test
    fun ampPowerMakesTheAmpRequiredAndShowsThePowerCheck() {
        val build = Build(SystemGoal.BetterSound, powerSource = PowerSource.Amplifier)
        assertEquals(
            listOf(BuildStep.HeadUnit, BuildStep.Speakers, BuildStep.SpeakerAmp, BuildStep.WiringKit, BuildStep.PowerCheck),
            build.steps,
        )
        assertFalse(build.canSkip(BuildStep.SpeakerAmp))
        assertTrue(Build(SystemGoal.BetterSound).canSkip(BuildStep.SpeakerAmp))
    }

    @Test
    fun fullSystemOnHeadUnitPowerKeepsTheSubAmp() {
        val steps = Build(SystemGoal.FullSystem, BassLevel.Daily, powerSource = PowerSource.HeadUnit).steps
        assertFalse(BuildStep.SpeakerAmp in steps)
        assertTrue(BuildStep.SubAmp in steps && BuildStep.PowerCheck in steps)
    }

    @Test
    fun componentsLoudListeningOrAComingSubPointToAnAmp() {
        assertEquals(
            PowerPick(PowerSource.Amplifier, PowerReason.ComponentsNeedPower),
            recommendPower(SpeakerKind.Component, Loudness.Background, subLater = false),
        )
        assertEquals(PowerReason.LoudListening, recommendPower(SpeakerKind.Coaxial, Loudness.Loud, subLater = false).reason)
        assertEquals(PowerReason.SubLater, recommendPower(SpeakerKind.Coaxial, Loudness.TurnedUp, subLater = true).reason)
        assertEquals(
            PowerPick(PowerSource.HeadUnit, PowerReason.HeadUnitIsEnough),
            recommendPower(SpeakerKind.Coaxial, Loudness.TurnedUp, subLater = false),
        )
    }

    @Test
    fun onHeadUnitPowerSensitivityRanksSpeakers() {
        val build = Build(SystemGoal.BetterSound, speakerKind = SpeakerKind.Coaxial, powerSource = PowerSource.HeadUnit)
        assertEquals(Fit.Great, matchSpeaker(coax91, build)?.fit)
        assertEquals(Fit.Okay, matchSpeaker(coax91.copy(sensitivityDb = 88.0), build)?.fit)
        assertEquals(Fit.Poor, matchSpeaker(coax91.copy(sensitivityDb = 85.0), build)?.fit)
        assertEquals(Match(Fit.Okay, Note.NoSensitivity), matchSpeaker(coax91.copy(sensitivityDb = null), build))
    }

    @Test
    fun aRatingTakenAt283VoltsIsComparedPerWatt() {
        // 2.83 V is 2 W into 4 ohms and 4 W into 2 ohms, so those ratings read 3 and 6 dB high.
        val focal = component.copy(sensitivityDb = 92.0, sensitivityVolts = 2.83)
        assertEquals(89.0, focal.sensitivityPerWatt!!, 0.0)
        assertEquals(86.5, focal.copy(sensitivityDb = 92.5, ohms = 2.0).sensitivityPerWatt!!, 0.0)
        val build = Build(SystemGoal.BetterSound, speakerKind = SpeakerKind.Component, powerSource = PowerSource.HeadUnit)
        assertEquals(Match(Fit.Okay, Note.Sensitivity(89.0)), matchSpeaker(focal, build))
    }

    @Test
    fun aSpeakerOfTheOtherKindIsOnlyOkay() {
        val build = Build(SystemGoal.BetterSound, speakerKind = SpeakerKind.Component, powerSource = PowerSource.Amplifier)
        assertEquals(Match(Fit.Okay, Note.OtherKind(SpeakerKind.Coaxial, SpeakerKind.Component)), matchSpeaker(coax91, build))
        assertEquals(Fit.Great, matchSpeaker(component, build)?.fit)
        assertNull(matchSpeaker(coax91, Build(SystemGoal.BetterSound)))
    }

    @Test
    fun aLoneMidrangeIsAPoorFitForEitherPlan() {
        val build = Build(SystemGoal.BetterSound, speakerKind = SpeakerKind.Coaxial, powerSource = PowerSource.Amplifier)
        assertEquals(Fit.Poor, matchSpeaker(coax91.copy(kind = SpeakerKind.Midrange), build)?.fit)
    }

    @Test
    fun switchingToHeadUnitPowerDropsThePickedSpeakerAmp() {
        val build = Build(SystemGoal.BetterSound)
            .withPick(BuildStep.SpeakerAmp, "amp")
            .withPlan(SpeakerKind.Coaxial, PowerSource.HeadUnit)
        assertFalse(BuildStep.SpeakerAmp in build.picks)
        val skippedAmp = Build(SystemGoal.BetterSound).withSkip(BuildStep.SpeakerAmp)
        assertFalse(BuildStep.SpeakerAmp in skippedAmp.withPlan(SpeakerKind.Component, PowerSource.Amplifier).skipped)
    }

    @Test
    fun theBudgetAddsTheMiddlePricesOfEachStep() {
        fun part(id: String, cents: Int, specs: PartSpecs) = Product(id, "Brand", id, cents, "https://example.com", specs = specs)
        val radio = HeadUnitSpecs(DinSize.DoubleDin, preoutPairs = 2)
        val catalog = Catalog(
            updatedOn = "2026-10-03",
            products = listOf(
                part("r1", 100_00, radio),
                part("r2", 200_00, radio),
                part("r3", 300_00, radio),
                part("r4", 400_00, radio),
                part("c1", 50_00, coax91),
                part("k1", 500_00, component),
            ),
        )
        val build = Build(SystemGoal.BetterSound, speakerKind = SpeakerKind.Component, powerSource = PowerSource.HeadUnit)
        assertEquals(200_00..400_00, typicalPrice(catalog.products.take(4)))
        assertEquals(700_00..900_00, typicalCost(build, catalog))
    }

    @Test
    fun onHeadUnitPowerBuiltInWattsRankHeadUnits() {
        val strong = HeadUnitSpecs(DinSize.DoubleDin, preoutPairs = 3, rmsWattsPerChannel = 22)
        assertEquals(Match(Fit.Great, Note.BuiltInPower(22)), matchHeadUnit(strong, ampCount = 0, PowerSource.HeadUnit))
        assertEquals(Fit.Okay, matchHeadUnit(strong.copy(rmsWattsPerChannel = 14), ampCount = 0, PowerSource.HeadUnit).fit)
        assertEquals(Note.Preouts(3, 1), matchHeadUnit(strong, ampCount = 1, PowerSource.Amplifier).note)
    }
}

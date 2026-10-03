package com.caravpicker.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GuideTest {
    @Test
    fun bassBuildStartsWithTheSub() {
        val build = Build(SystemGoal.AddBass, BassLevel.Loud)
        assertEquals(BuildStep.Subwoofer, build.nextStep)
        assertEquals(5, build.steps.size)
    }

    @Test
    fun speakerOnlyBuildAddsWiringOnceAnAmpIsPicked() {
        val build = Build(SystemGoal.BetterSound)
        assertEquals(listOf(BuildStep.HeadUnit, BuildStep.Speakers, BuildStep.SpeakerAmp), build.steps)
        assertEquals(
            listOf(BuildStep.HeadUnit, BuildStep.Speakers, BuildStep.SpeakerAmp, BuildStep.WiringKit, BuildStep.PowerCheck),
            build.withPick(BuildStep.SpeakerAmp, "amp").steps,
        )
    }

    @Test
    fun skippingTheOptionalAmpFinishesASpeakerBuild() {
        val build = Build(SystemGoal.BetterSound)
            .withPick(BuildStep.HeadUnit, "radio")
            .withPick(BuildStep.Speakers, "speakers")
            .withSkip(BuildStep.SpeakerAmp)
        assertNull(build.nextStep)
        assertEquals(0, build.plannedAmpCount)
    }

    @Test
    fun fullSystemPlansTwoAmps() {
        assertEquals(2, Build(SystemGoal.FullSystem, BassLevel.Daily).plannedAmpCount)
    }

    @Test
    fun powerCheckCountsAsDoneOnceSeen() {
        val build = Build(SystemGoal.AddBass, BassLevel.Loud).copy(
            picks = mapOf(
                BuildStep.Subwoofer to "sub",
                BuildStep.Enclosure to "box",
                BuildStep.SubAmp to "amp",
                BuildStep.WiringKit to "kit",
            ),
        )
        assertEquals(BuildStep.PowerCheck, build.nextStep)
        assertNull(build.copy(powerChecked = true).nextStep)
    }
}

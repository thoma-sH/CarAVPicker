package com.caravpicker.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PowerTest {
    private val classD = AmplifierSpecs(1, AmpClass.D, listOf(PowerRating(1.0, 1200)))
    private val classAB = AmplifierSpecs(4, AmpClass.AB, listOf(PowerRating(4.0, 60)))

    @Test
    fun classDDrawUsesEightyPercentEfficiency() {
        assertEquals(108.7, drawAmps(classD, 1200), 0.1)
    }

    @Test
    fun classABDrawUsesSixtyPercentEfficiency() {
        assertEquals(29.0, drawAmps(classAB, 240), 0.1)
    }

    @Test
    fun budgetAddsSubAndSpeakerAmps() {
        val sub = SubwooferSpecs(12, rmsWatts = 1250, voiceCoils = 2, ohmsPerCoil = 2.0)
        val speaker = SpeakerSpecs(SpeakerSize.SixHalf, SpeakerKind.Coaxial, rmsWatts = 60, ohms = 4.0)
        val build = Build(SystemGoal.FullSystem, BassLevel.Loud, speakerPairs = 2)
        val picked = mapOf(
            BuildStep.Subwoofer to sub,
            BuildStep.SubAmp to classD,
            BuildStep.Speakers to speaker,
            BuildStep.SpeakerAmp to classAB,
        )
        assertEquals(PowerBudget(ampWatts = 1440, drawAmps = 138), powerBudget(build, picked))
    }

    @Test
    fun verdictBands() {
        assertEquals(PowerVerdict.Fine, powerVerdict(drawAmps = 65, alternatorAmps = 130))
        assertEquals(PowerVerdict.Tight, powerVerdict(drawAmps = 109, alternatorAmps = 130))
        assertEquals(PowerVerdict.OverAlternator, powerVerdict(drawAmps = 181, alternatorAmps = 130))
    }

    @Test
    fun adviceGrowsWithTheProblem() {
        assertEquals(listOf(PowerAdvice.Big3), powerAdvice(PowerVerdict.Fine, BassLevel.Daily))
        assertEquals(
            listOf(PowerAdvice.Big3, PowerAdvice.Alternator, PowerAdvice.Battery),
            powerAdvice(PowerVerdict.OverAlternator, BassLevel.Loud),
        )
        assertEquals(listOf(PowerAdvice.Big3, PowerAdvice.Battery), powerAdvice(PowerVerdict.Fine, BassLevel.Competition))
    }
}

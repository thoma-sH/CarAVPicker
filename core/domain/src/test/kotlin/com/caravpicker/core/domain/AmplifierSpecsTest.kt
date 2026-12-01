package com.caravpicker.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmplifierSpecsTest {
    private val monoAmp = AmplifierSpecs(
        channels = 1,
        ampClass = AmpClass.D,
        ratings = listOf(
            PowerRating(ohms = 4.0, rmsWatts = 400),
            PowerRating(ohms = 2.0, rmsWatts = 700),
            PowerRating(ohms = 1.0, rmsWatts = 1200),
        ),
    )

    @Test
    fun minimumOhmsIsLowestRatedLoad() {
        assertEquals(1.0, monoAmp.minimumOhms, 0.0)
    }

    @Test
    fun rmsAtReturnsRatingForThatLoad() {
        assertEquals(700, monoAmp.rmsAt(2.0))
    }

    @Test
    fun rmsAtUnratedLoadIsNull() {
        assertNull(monoAmp.rmsAt(0.5))
    }

    @Test
    fun fiveChannelAmpHasFourSpeakerChannelsAndASubChannel() {
        val fiveChannel = AmplifierSpecs(
            channels = 5,
            ampClass = AmpClass.D,
            ratings = listOf(PowerRating(ohms = 4.0, rmsWatts = 75), PowerRating(ohms = 2.0, rmsWatts = 100)),
            subRatings = listOf(PowerRating(ohms = 2.0, rmsWatts = 500)),
        )
        assertEquals(4, fiveChannel.speakerChannels)
        assertEquals(listOf(PowerRating(2.0, 500)), fiveChannel.subChannelRatings)
        assertEquals(true, fiveChannel.runsSubs)
        // A mono amp's own ratings are what it gives a sub, and every channel of it runs one.
        assertEquals(monoAmp.ratings, monoAmp.subChannelRatings)
        assertEquals(1, monoAmp.speakerChannels)
    }
}

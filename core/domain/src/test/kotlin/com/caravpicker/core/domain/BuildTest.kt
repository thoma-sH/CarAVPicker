package com.caravpicker.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class BuildTest {
    private fun part(specs: PartSpecs, priceCents: Int) = Product(
        id = "test-part",
        brand = "Test",
        model = "Part",
        priceCents = priceCents,
        sourceUrl = "https://www.knukonceptz.com/product/test/",
        specs = specs,
    )

    @Test
    fun wireGoesInByTheFoot() {
        val wire = part(WireSpecs(gauge = 0, use = WireUse.PowerGround, tinned = true), priceCents = 350)
        assertEquals(WIRE_STARTING_FEET, wire.startingQuantity)
        // 20 ft at $3.50 a foot.
        assertEquals(7_000, BuildLine(wire, WIRE_STARTING_FEET).totalCents)
    }

    @Test
    fun otherPartsStartAtOne() {
        val pair = part(SpeakerSpecs(SpeakerSize.SixHalf, SpeakerKind.Coaxial, rmsWatts = 50, ohms = 4.0), priceCents = 10_000)
        assertEquals(1, pair.startingQuantity)
    }
}

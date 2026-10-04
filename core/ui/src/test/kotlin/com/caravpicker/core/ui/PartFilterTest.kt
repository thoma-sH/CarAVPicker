package com.caravpicker.core.ui

import com.caravpicker.core.domain.AmpClass
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.BoxType
import com.caravpicker.core.domain.DinSize
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.PowerRating
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSize
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.WireMaterial
import com.caravpicker.core.domain.WiringKitSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PartFilterTest {
    private val evl12 = part("Skar Audio", "EVL-12 D2", sub(12))
    private val evl15 = part("Skar Audio", "EVL-15 D2", sub(15))
    private val sa12 = part("Sundown Audio", "SA-Series v.3 12\" D2", sub(12))
    private val all = listOf(evl15, sa12, evl12)

    @Test
    fun emptyFilterKeepsEverything() {
        assertEquals(all, all.filter(PartFilter()::matches))
        assertFalse(PartFilter().isActive)
    }

    @Test
    fun everyWordOfTheQueryHasToMatch() {
        assertEquals(listOf(evl12), all.filter(PartFilter(query = "skar 12")::matches))
        assertEquals(listOf(evl15, evl12), all.filter(PartFilter(query = " evl ")::matches))
    }

    @Test
    fun sizeAndBrandNarrowTogether() {
        val filter = PartFilter(size = "12\"", brand = "Skar Audio")
        assertTrue(filter.isActive)
        assertEquals(listOf(evl12), all.filter(filter::matches))
    }

    @Test
    fun optionsOnlyListValuesThatExistInReadingOrder() {
        val options = filterOptions(all)
        assertEquals(listOf("12\"", "15\""), options.sizes)
        assertEquals(listOf("Skar Audio", "Sundown Audio"), options.brands)
    }

    @Test
    fun sizeLabelsMatchHowPartsAreShopped() {
        assertEquals("12\"", sub(12).sizeLabel())
        assertEquals("6x9\"", SpeakerSpecs(SpeakerSize.SixByNine, SpeakerKind.Coaxial, rmsWatts = 50, ohms = 4.0).sizeLabel())
        assertEquals("Mono", amp(channels = 1).sizeLabel())
        assertEquals("4 ch", amp(channels = 4).sizeLabel())
        assertEquals("Double-DIN", HeadUnitSpecs(DinSize.DoubleDin, preoutPairs = 3).sizeLabel())
        assertEquals("10\"", EnclosureSpecs(10, subCount = 2, boxType = BoxType.Ported, netCuFt = 2.5).sizeLabel())
        assertEquals("1/0 AWG", WiringKitSpecs(0, WireMaterial.Ofc, fuseAmps = 250).sizeLabel())
    }

    @Test
    fun everyBrandGetsAChipInAlphabeticalOrder() {
        val speaker = SpeakerSpecs(SpeakerSize.SixHalf, SpeakerKind.Component, rmsWatts = 80, ohms = 4.0, sensitivityDb = 91.0)
        val speakers = listOf(
            part("Morel", "Maximo Ultra 602 MKII", speaker),
            part("Focal", "PS 165 F3E", speaker),
            part("JBL", "Club 6520", speaker),
        )
        assertEquals(listOf("Focal", "JBL", "Morel"), filterOptions(speakers).brands)
    }

    @Test
    fun ampSizesReadMonoFirst() {
        val amps = listOf(part("A", "Four", amp(4)), part("B", "Mono", amp(1)), part("C", "Two", amp(2)))
        assertEquals(listOf("Mono", "2 ch", "4 ch"), filterOptions(amps).sizes)
    }

    private fun sub(inches: Int) = SubwooferSpecs(sizeInches = inches, rmsWatts = 1000, voiceCoils = 2, ohmsPerCoil = 2.0)

    private fun amp(channels: Int) = AmplifierSpecs(channels, AmpClass.D, listOf(PowerRating(4.0, 100)))

    private fun part(brand: String, model: String, specs: PartSpecs) =
        Product(id = model.lowercase(), brand = brand, model = model, priceCents = 10_000, sourceUrl = "https://example.com", specs = specs)
}

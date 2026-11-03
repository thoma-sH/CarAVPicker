package com.caravpicker.core.ui

import com.caravpicker.core.domain.AmpClass
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.BoxType
import com.caravpicker.core.domain.DinSize
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.HeadUnitFeature
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.Offer
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.PowerRating
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSize
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.StoreRating
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TweeterKind
import com.caravpicker.core.domain.TweeterSpecs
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

    private val subFacets = PartCategory.Subwoofer.facets()

    @Test
    fun emptyFilterKeepsEverything() {
        assertEquals(all, all.filter { PartFilter().matches(it, subFacets) })
        assertFalse(PartFilter().isActive)
    }

    @Test
    fun everyWordOfTheQueryHasToMatch() {
        assertEquals(listOf(evl12), all.filter(PartFilter(query = "skar 12")::matchesQuery))
        assertEquals(listOf(evl15, evl12), all.filter(PartFilter(query = " evl ")::matchesQuery))
    }

    @Test
    fun choicesNarrowTogether() {
        val filter = PartFilter(choices = mapOf("size" to setOf("12\""), "brand" to setOf("Skar Audio")))
        assertTrue(filter.isActive)
        assertEquals(2, filter.facetCount)
        assertEquals(listOf(evl12), all.filter { filter.matches(it, subFacets) })
    }

    @Test
    fun twoOptionsOfOneFacetMeanEither() {
        val filter = PartFilter(choices = mapOf("size" to setOf("12\"", "15\"")))
        assertEquals(all, all.filter { filter.matches(it, subFacets) })
    }

    @Test
    fun aRangeDropsPartsWithoutTheNumber() {
        val boxes = listOf(
            part("Basshead Supply", "Dual 12 Ported", box(netCuFt = 4.0, tuningHz = 32.0)),
            part("Proline X", "Sealed 12", box(netCuFt = 1.0, tuningHz = null)),
            part("Gately Audio", "2.0cf", box(netCuFt = 2.0, tuningHz = 34.0)),
        )
        val facets = PartCategory.Enclosure.facets()
        val tuning = facets.first { it.key == "tuning" } as RangeFacet
        val filter = PartFilter().withRange(tuning, 30.0..33.0)
        assertEquals(listOf(boxes[0]), boxes.filter { filter.matches(it, facets) })
        assertEquals(PartFilter(), filter.withRange(tuning, null))
    }

    @Test
    fun featuresHaveToAllBeThere() {
        val wired = part("Pioneer", "DMH-W2770NEX", HeadUnitSpecs(DinSize.DoubleDin, 2, features = setOf(HeadUnitFeature.CarPlay)))
        val wireless = part(
            "Kenwood", "DMX958XR",
            HeadUnitSpecs(DinSize.DoubleDin, 3, features = setOf(HeadUnitFeature.CarPlay, HeadUnitFeature.WirelessCarPlay)),
        )
        val facets = PartCategory.HeadUnit.facets()
        val features = facets.first { it.key == "features" } as ChoiceFacet
        val filter = PartFilter().toggled(features, "CarPlay").toggled(features, "Wireless CarPlay")
        assertEquals(listOf(wireless), listOf(wired, wireless).filter { filter.matches(it, facets) })
        assertEquals(PartFilter(), filter.toggled(features, "CarPlay").toggled(features, "Wireless CarPlay"))
    }

    @Test
    fun optionsListEveryValueInReadingOrderWithCounts() {
        val states = facetStates(all, subFacets, PartFilter(choices = mapOf("brand" to setOf("Skar Audio"))))
        val sizes = states.first { it.facet.key == "size" } as ChoiceState
        // Each count uses the other filters, so the Sundown 12 doesn't count while only Skar is picked.
        assertEquals(listOf(ChoiceOption("12\"", 1, false), ChoiceOption("15\"", 1, false)), sizes.options)
        val brands = states.first { it.facet.key == "brand" } as ChoiceState
        assertEquals(listOf(ChoiceOption("Skar Audio", 2, true), ChoiceOption("Sundown Audio", 1, false)), brands.options)
    }

    @Test
    fun theStoreFilterKnowsEveryStoreThatSellsAPart() {
        val atTwoStores = evl12.copy(
            sourceUrl = "https://www.skaraudio.com/products/evl-12",
            offers = listOf(Offer("https://www.onlinecarstereo.com/CarAudio/p_1_Skar_EVL-12.aspx", 9_000)),
        )
        val store = subFacets.first { it.key == "store" } as ChoiceFacet
        assertTrue(PartFilter().toggled(store, "Online Car Stereo").matches(atTwoStores, subFacets))
        assertTrue(PartFilter().toggled(store, "Skar Audio").matches(atTwoStores, subFacets))
    }

    @Test
    fun facetsWithOneValueAreLeftOut() {
        val states = facetStates(listOf(evl12, sa12), subFacets, PartFilter())
        assertTrue(states.none { it.facet.key == "size" })
        assertTrue(states.any { it.facet.key == "brand" })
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
    fun ampChannelsReadMonoFirst() {
        val amps = listOf(part("A", "Four", amp(4)), part("B", "Mono", amp(1)), part("C", "Two", amp(2)))
        val channels = facetStates(amps, PartCategory.Amplifier.facets(), PartFilter()).first { it.facet.key == "size" } as ChoiceState
        assertEquals(listOf("Mono", "2 ch", "4 ch"), channels.options.map { it.value })
    }

    @Test
    fun vehicleMakesGroupTheirModels() {
        assertEquals("GM/Chevy", vehicleMake("2007-2013 Chevy/GM Crew Cab"))
        assertEquals("Toyota", vehicleMake("Tundra 2014-2021 CrewMax"))
        assertEquals("Ram/Dodge", vehicleMake("Dodge RAM 2019+ Heavy Duty 2500 / 3500"))
        assertEquals(null, vehicleMake(null))
    }

    @Test
    fun priceSortsComparePairs() {
        val single = part("DS18", "PRO-TW120", tweeter(soldSingly = true), priceCents = 6_000)
        val pair = part("CT Sounds", "PRO-4-TWT", tweeter(soldSingly = false), priceCents = 10_000)
        assertEquals(listOf(pair, single), listOf(single, pair).sortedFor(PartSort.PriceLow))
        assertEquals(listOf(single, pair), listOf(single, pair).sortedFor(PartSort.PriceHigh))
    }

    @Test
    fun topRatedPutsUnratedPartsLast() {
        val unrated = evl15
        val good = sa12.copy(rating = StoreRating(4.6, 40))
        val best = evl12.copy(rating = StoreRating(4.9, 12))
        assertEquals(listOf(best, good, unrated), listOf(unrated, good, best).sortedFor(PartSort.TopRated))
    }

    @Test
    fun equalStarsGoToTheMoreReviewedPart() {
        val few = evl12.copy(rating = StoreRating(5.0, 3))
        val many = sa12.copy(rating = StoreRating(5.0, 53))
        assertEquals(listOf(many, few), listOf(few, many).sortedFor(PartSort.TopRated))
        assertEquals(listOf(many, few, evl15), listOf(evl15, few, many).sortedFor(PartSort.MostReviewed))
    }

    @Test
    fun starsCompareAsShown() {
        val perfectFew = evl12.copy(rating = StoreRating(5.0, 6))
        val nearlyPerfectMany = sa12.copy(rating = StoreRating(4.98, 63))
        assertEquals(listOf(nearlyPerfectMany, perfectFew), listOf(perfectFew, nearlyPerfectMany).sortedFor(PartSort.TopRated))
        assertEquals("5.0", formatStars(4.98))
    }

    @Test
    fun nameSortIgnoresCase() {
        val lower = part("audiopipe", "TXX-BD2", sub(12))
        assertEquals(listOf(lower, evl12, evl15, sa12), (all + lower).sortedFor(PartSort.Name))
        assertFalse(PartFilter(sort = PartSort.Name).isActive)
    }

    private fun sub(inches: Int) = SubwooferSpecs(sizeInches = inches, rmsWatts = 1000, voiceCoils = 2, ohmsPerCoil = 2.0)

    private fun amp(channels: Int) = AmplifierSpecs(channels, AmpClass.D, listOf(PowerRating(4.0, 100)))

    private fun box(netCuFt: Double, tuningHz: Double?) =
        EnclosureSpecs(12, subCount = 2, boxType = if (tuningHz == null) BoxType.Sealed else BoxType.Ported, netCuFt = netCuFt, tuningHz = tuningHz)

    private fun tweeter(soldSingly: Boolean) =
        TweeterSpecs(TweeterKind.Horn, sizeInches = 4.0, rmsWatts = 60, ohms = 4.0, soldSingly = soldSingly)

    private fun part(brand: String, model: String, specs: PartSpecs, priceCents: Int = 10_000) =
        Product(id = model.lowercase(), brand = brand, model = model, priceCents = priceCents, sourceUrl = "https://example.com", specs = specs)
}

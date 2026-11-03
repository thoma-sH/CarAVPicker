package com.caravpicker.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoxFitTest {
    private val evl12 = SubwooferSpecs(
        sizeInches = 12,
        rmsWatts = 1250,
        voiceCoils = 2,
        ohmsPerCoil = 2.0,
        mountingDepthInches = 7.5,
        sealedCuFt = 1.25,
        portedCuFt = 2.0,
    )
    private val twoEvls = BuildSub(product("skar-evl-12-d2", "Skar Audio", "EVL-12 D2", evl12), evl12, count = 2)

    @Test
    fun aDualBoxNearTheSuggestedVolumeFits() {
        assertTrue(boxFits(box(subCount = 2, netCuFt = 4.2), twoEvls))
    }

    @Test
    fun sizeAndCountHaveToMatch() {
        assertFalse(boxFits(box(subCount = 2, netCuFt = 4.0, size = 15), twoEvls))
        assertFalse(boxFits(box(subCount = 1, netCuFt = 2.0), twoEvls))
    }

    @Test
    fun volumePerSubHasToBeNearTheSuggestion() {
        // 2.0 ft³ ported per sub, give or take a quarter: 1.5 to 2.5 per sub.
        assertFalse(boxFits(box(subCount = 2, netCuFt = 2.8), twoEvls))
        assertFalse(boxFits(box(subCount = 2, netCuFt = 5.4), twoEvls))
        assertTrue(boxFits(box(subCount = 2, netCuFt = 2.5, type = BoxType.Sealed), twoEvls))
    }

    @Test
    fun theSubHasToFitInsideTheBox() {
        assertFalse(boxFits(box(subCount = 2, netCuFt = 4.0, maxDepth = 7.0), twoEvls))
        assertTrue(boxFits(box(subCount = 2, netCuFt = 4.0, maxDepth = 8.0), twoEvls))
    }

    @Test
    fun aBoxCutForAnotherSubDoesNotFit() {
        assertTrue(boxFits(box(subCount = 2, netCuFt = 4.0, builtFor = BuiltFor("Skar Audio", "EVL-12")), twoEvls))
        assertFalse(boxFits(box(subCount = 2, netCuFt = 4.0, builtFor = BuiltFor("Sundown Audio", "SA-12")), twoEvls))
    }

    @Test
    fun aSubWithoutSuggestedVolumesSkipsThatCheck() {
        val bare = evl12.copy(sealedCuFt = null, portedCuFt = null)
        val sub = twoEvls.copy(specs = bare)
        assertTrue(boxFits(box(subCount = 2, netCuFt = 7.0), sub))
    }

    @Test
    fun theBuildSubIsTheFirstSubInTheBuild() {
        val amp = product("amp", "Skar Audio", "RP-1200.1D", AmplifierSpecs(1, AmpClass.D, listOf(PowerRating(1.0, 1200))))
        val lines = listOf(BuildLine(amp, 1), BuildLine(twoEvls.product, 2))
        assertEquals(twoEvls, findBuildSub(lines))
        assertNull(findBuildSub(listOf(BuildLine(amp, 1))))
    }

    private fun box(
        subCount: Int,
        netCuFt: Double,
        size: Int = 12,
        type: BoxType = BoxType.Ported,
        maxDepth: Double? = null,
        builtFor: BuiltFor? = null,
    ) = EnclosureSpecs(
        subSizeInches = size,
        subCount = subCount,
        boxType = type,
        netCuFt = netCuFt,
        mountingDepthInches = maxDepth,
        builtFor = builtFor,
    )

    private fun product(id: String, brand: String, model: String, specs: PartSpecs) =
        Product(id = id, brand = brand, model = model, priceCents = 30_000, sourceUrl = "https://www.skaraudio.com/x", specs = specs)
}

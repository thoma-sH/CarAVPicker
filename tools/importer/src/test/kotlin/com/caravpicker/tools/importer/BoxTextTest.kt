package com.caravpicker.tools.importer

import com.caravpicker.core.domain.BoxMaterial
import com.caravpicker.core.domain.BoxShape
import com.caravpicker.core.domain.BuiltFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Every string here was copied from a real box listing.
class BoxTextTest {
    @Test
    fun namedSizesInEveryOrder() {
        assertEquals(BoxSize(22.0, 13.0, 12.5), labeledBoxSize("Measures 22\"W X 13\"H X 12.5\"D – 14\" of port area"))
        assertEquals(BoxSize(23.25, 11.5, 13.25), labeledBoxSize("Dimensions/Weight: 11.5\" tall 23.25\" wide 13.25\" deep"))
        assertEquals(BoxSize(24.0, 9.75, 11.5), labeledBoxSize("Dimensions: 11.5\" Depth x 24\" Width x 9.75\" Height Tuning Frequency: 34 Hz"))
    }

    @Test
    fun theTallerHeightCountsAndMountingDepthDoesNot() {
        val truck = "Outside Dimensions: Width: 54 inches Front Height: 9 1/2 inches Rear Height: 8 inches Depth: 14 inches " +
            "Mounting Depth: 5.6 inches"
        assertEquals(BoxSize(54.0, 9.5, 14.0), labeledBoxSize(truck))
    }

    @Test
    fun sizesInARow() {
        assertEquals(BoxSize(32.0, 16.0, 14.2), boxSizeInRow("Two Separate Chambers | 32.00\" x 16\" x 8.38/14.20\" | Built in Tennessee"))
        assertEquals(BoxSize(30.0, 13.0, 19.5), boxSizeInRow("Width × Height × Depth 30.00\" × 13.00\" × 19.50\""))
        assertEquals(BoxSize(30.0, 13.0, 19.5), boxSizeInRow("Width �� Height 30.00\" �� 13.00\" �� 19.50\""))
        assertEquals(BoxSize(32.5, 16.0, 20.0), boxSizeInRow(" 32.5 x 20 x 16 Recommended subwoofers", lengthWidthHeight = true))
        assertNull(boxSizeInRow("11.5\" x 1.55\" port dimensions"))
    }

    @Test
    fun portAreaWrittenFourWays() {
        assertEquals(14.3, portArea("0.98622 cubic feet net enclosure | 14.3 sq inches of port")!!, 0.0)
        assertEquals(21.9, portArea("34.0 Hz tuning 30.7 Hz F3 anechoic 21.9 sq in port area")!!, 0.0)
        assertEquals(11.22, portArea("Port Information: Port Area: 11.22 square inches Port Depth: 23 1/2 inches")!!, 0.0)
        assertEquals(14.0, portArea("12.5\"D – 14\" of port area")!!, 0.0)
    }

    @Test
    fun materialShapeAndFractions() {
        assertEquals(BoxMaterial.Mdf, boxMaterial("3/4\" triple refined MDF construction"))
        assertEquals(BoxMaterial.Birch, boxMaterial("Stacked slot ported enclosure 1\" Russian Baltic Birch"))
        assertNull(boxMaterial("Choose MDF or Baltic birch"))
        assertEquals(BoxShape.Wedge, boxShape("Sealed 12\" Shallow Wedge Wide"))
        assertEquals(BoxShape.DownFire, boxShape("Single 12\" Sealed Long Universal Truck Downfire"))
        assertEquals(BoxShape.Standard, boxShape("Ported 15\" Professional Series"))
        assertEquals(9.5, looseInches("9 1/2 inches")!!, 0.0)
        assertEquals(5.5, looseInches("5 ½\"")!!, 0.0)
    }

    @Test
    fun builtForSplitsTheBrandOff() {
        assertEquals(BuiltFor("Sundown Audio", "NSV6"), builtFor("Sundown Audio NSV6"))
        assertEquals(BuiltFor("AudioControl", "EPICX8"), builtFor("AudioControl EPICX8 Triple"))
        assertEquals(BuiltFor("Rockford Fosgate", "P2D4-10"), builtFor("Rockford Fosgate P2D4-10"))
        assertEquals(BuiltFor("Kicker", "Solo X"), builtFor("Kicker Solo X"))
        assertEquals(BuiltFor("Sundown Audio", "X"), builtFor("Sundown X"))
        assertNull(builtFor("Sundown"))
    }
}

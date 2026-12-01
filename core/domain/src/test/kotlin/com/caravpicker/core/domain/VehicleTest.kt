package com.caravpicker.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleTest {
    private val silverado = Vehicle("Chevrolet", "Silverado 1500", 2016)
    private val truck = VehicleInfo(
        make = "Chevrolet",
        model = "Silverado 1500",
        yearFrom = 2014,
        yearTo = 2018,
        body = BodyStyle.Truck,
        stockAlternatorAmps = 150,
        boxSpace = BoxSpace("under the rear seat", widthInches = 55.0, heightInches = 8.5, depthInches = 13.0),
        aliases = listOf("Silverado"),
    )
    private val olderTruck = truck.copy(yearFrom = 2007, yearTo = 2013, stockAlternatorAmps = 145)

    private fun box(vehicle: String?) = EnclosureSpecs(12, 2, BoxType.Ported, 4.0, vehicle = vehicle)

    private fun sizedBox(width: Double, height: Double, depth: Double) =
        EnclosureSpecs(12, 1, BoxType.Sealed, 1.0, widthInches = width, heightInches = height, depthInches = depth)

    @Test
    fun infoIsPickedByYear() {
        val vehicles = listOf(olderTruck, truck)
        assertEquals(150, vehicleInfo(silverado, vehicles)?.stockAlternatorAmps)
        assertEquals(145, vehicleInfo(silverado.copy(year = 2010), vehicles)?.stockAlternatorAmps)
        assertNull(vehicleInfo(silverado.copy(year = 1995), vehicles))
        // A build saved before the app asked for the year has no generation to match.
        assertNull(vehicleInfo(silverado.copy(year = null), vehicles))
    }

    @Test
    fun pickerListsEachModelOnceAndItsYearsNewestFirst() {
        val vehicles = listOf(olderTruck, truck, truck.copy(make = "GMC", model = "Sierra 1500"))
        assertEquals(mapOf("Chevrolet" to listOf("Silverado 1500"), "GMC" to listOf("Sierra 1500")), vehicleMakes(vehicles))
        val years = vehicleYears("Chevrolet", "Silverado 1500", vehicles)
        assertEquals(2018, years.first())
        assertEquals(2007, years.last())
        assertEquals(12, years.size)
    }

    @Test
    fun universalBoxesFitAnyCar() {
        assertTrue(box(null).fits(silverado, truck))
    }

    @Test
    fun vehicleBoxNamesTheModelAndCoversTheYear() {
        assertTrue(box("2014-2018 Chevy Silverado & GMC Sierra Crew Cab").fits(silverado, truck))
        assertFalse(box("2007-2013 Chevy Silverado & GMC Sierra Crew Cab").fits(silverado, truck))
        assertFalse(box("Toyota Tundra 2014-2021 CrewMax").fits(silverado, truck))
    }

    @Test
    fun modelHasToBeAWholeWord() {
        // "CK" is a Chevrolet model, and "Pickup" shouldn't count as one.
        assertFalse(box("GM Single Cab Pickup").fits(Vehicle("Chevrolet", "CK"), null))
    }

    @Test
    fun alternatorMatchesTheStoresNameForTheCar() {
        val alternator = AlternatorSpecs(270, listOf(VehicleFit("GMC", "Sierra"), VehicleFit("Chevrolet", "Silverado", "2016 5.3L V8")))
        assertTrue(alternator.fits(silverado, truck))
        // Without the alias, "Silverado" isn't the "Silverado 1500" the user picked.
        assertFalse(alternator.fits(silverado, null))
        assertFalse(alternator.fits(Vehicle("Chevrolet", "Tahoe", 2016), null))
    }

    @Test
    fun alternatorListingWithYearsHasToCoverTheCar() {
        val oneYear = AlternatorSpecs(270, listOf(VehicleFit("Chevrolet", "Silverado", "2009 5.3L V8")))
        val range = AlternatorSpecs(270, listOf(VehicleFit("Chevrolet", "Silverado", "2014-2018")))
        val anyYear = AlternatorSpecs(270, listOf(VehicleFit("Chevrolet", "Silverado", "V8")))
        assertFalse(oneYear.fits(silverado, truck))
        assertTrue(range.fits(silverado, truck))
        assertTrue(anyYear.fits(silverado, truck))
    }

    @Test
    fun yearsAreReadFromAListing() {
        assertEquals(2007..2007, fitYears("2007 5.9L I6 Cummins Turbodiesel"))
        assertEquals(2004..2010, fitYears("2004-2010"))
        assertNull(fitYears("3.0L V6 OHV"))
    }

    @Test
    fun boxHasToGoInTheSpaceTurnedEitherWay() {
        val space = BoxSpace("in the trunk", widthInches = 38.0, heightInches = 16.0, depthInches = 30.0)
        assertEquals(true, boxFitsSpace(sizedBox(32.0, 15.0, 18.0), space))
        // 36 inches deep only goes in sideways.
        assertEquals(true, boxFitsSpace(sizedBox(20.0, 15.0, 36.0), space))
        assertEquals(false, boxFitsSpace(sizedBox(32.0, 18.0, 18.0), space))
        assertEquals(false, boxFitsSpace(sizedBox(40.0, 15.0, 32.0), space))
        assertNull(boxFitsSpace(box(null), space))
    }
}

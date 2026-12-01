package com.caravpicker.core.data

import com.caravpicker.core.domain.AlternatorSpecs
import com.caravpicker.core.domain.BodyStyle
import com.caravpicker.core.domain.Vehicle
import com.caravpicker.core.domain.vehicleInfo
import com.caravpicker.core.domain.vehicleMakes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the vehicles file the app ships with, the same way [CatalogFileTest] checks the catalog. */
class VehiclesFileTest {
    private val vehicles = decodeVehicles(File("src/main/assets/vehicles.json").readText())

    @Test
    fun fileHasTheCommonMakes() {
        val makes = vehicleMakes(vehicles)
        assertTrue(vehicles.size > 300)
        for (make in listOf("Chevrolet", "Ford", "Honda", "Toyota", "Nissan", "Jeep")) {
            assertTrue("$make is missing", make in makes)
        }
    }

    @Test
    fun generationsOfOneModelDontShareAYear() {
        val byModel = vehicles.groupBy { it.make to it.model }
        for ((model, generations) in byModel) {
            val sorted = generations.sortedBy { it.yearFrom }
            for (i in 0 until sorted.size - 1) {
                assertTrue("$model has two records for ${sorted[i].yearTo}", sorted[i].yearTo < sorted[i + 1].yearFrom)
            }
        }
    }

    @Test
    fun numbersAreInRange() {
        for (info in vehicles) {
            val name = "${info.make} ${info.model} ${info.yearFrom}"
            assertTrue(name, info.yearFrom in 1950..2026 && info.yearTo >= info.yearFrom)
            info.stockAlternatorAmps?.let { assertTrue("$name alternator", it in 25..400) }
            info.boxSpace?.let { space ->
                assertTrue("$name box space", space.widthInches in 10.0..80.0 && space.heightInches in 4.0..50.0 && space.depthInches in 5.0..80.0)
            }
        }
    }

    @Test
    fun everyAlternatorInTheCatalogHasACarToPick() {
        val catalog = decodeCatalog(File("src/main/assets/catalog.json").readText())
        val names = mutableSetOf<String>()
        for (info in vehicles) {
            for (make in listOf(info.make) + info.aliasMakes) {
                for (model in listOf(info.model) + info.aliases) names.add("$make $model".lowercase())
            }
        }
        for (product in catalog.products) {
            val specs = product.specs as? AlternatorSpecs ?: continue
            // A store can list a car the file doesn't have yet, but not every car on an alternator.
            assertTrue("${product.name} fits nothing in the vehicles file", specs.fits.any { "${it.make} ${it.model}".lowercase() in names })
        }
    }

    @Test
    fun aKnownTruckLooksRight() {
        val silverado = vehicleInfo(Vehicle("Chevrolet", "Silverado 1500", 2016), vehicles)
        assertEquals(BodyStyle.Truck, silverado?.body)
        assertEquals(150, silverado?.stockAlternatorAmps)
        assertEquals("under the rear seat", silverado?.boxSpace?.place)
    }
}

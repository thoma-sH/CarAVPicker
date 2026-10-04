package com.caravpicker.core.data

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.WiringKitSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

// The catalog comes from tools/importer. These checks catch a bad import or a hand edit.
class CatalogFileTest {
    private val catalog = decodeCatalog(File("src/main/assets/catalog.json").readText())
    private val kebabCase = Regex("[a-z0-9]+(-[a-z0-9]+)*")

    @Test
    fun idsAreUniqueKebabCase() {
        val ids = catalog.products.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        ids.forEach { assertTrue("bad id: $it", it.matches(kebabCase)) }
    }

    @Test
    fun catalogIsDeepInEveryCategory() {
        assertTrue("${catalog.products.size} parts", catalog.products.size >= 250)
        val minimums = mapOf(
            PartCategory.HeadUnit to 20,
            PartCategory.Speaker to 80,
            PartCategory.Subwoofer to 50,
            PartCategory.Amplifier to 30,
            PartCategory.Enclosure to 15,
            PartCategory.WiringKit to 8,
            PartCategory.Electrical to 4,
        )
        minimums.forEach { (category, minimum) ->
            val count = catalog.products.count { it.category == category }
            assertTrue("$category has $count parts", count >= minimum)
        }
    }

    @Test
    fun soundQualityBrandsAreIn() {
        mapOf("Focal" to 8, "Morel" to 6, "Infinity" to 5, "JBL" to 5).forEach { (brand, minimum) ->
            val count = catalog.products.count { it.brand == brand && it.specs is SpeakerSpecs }
            assertTrue("$brand has $count speakers", count >= minimum)
        }
    }

    @Test
    fun handEnteredSpeakersListSensitivity() {
        // Focal and Morel come from spec sheets by hand, and the walkthrough ranks them by sensitivity.
        // Both brands measure it at 2.83 V, which the ranking corrects for.
        catalog.products
            .filter { it.brand == "Focal" || it.brand == "Morel" }
            .forEach {
                val specs = it.specs as? SpeakerSpecs
                assertTrue(it.id, specs?.sensitivityDb != null && specs.sensitivityVolts == 2.83)
            }
    }

    @Test
    fun noBossParts() {
        catalog.products.forEach { assertTrue(it.id, !it.brand.contains(Regex("""\bboss\b""", RegexOption.IGNORE_CASE))) }
    }

    @Test
    fun pricesArePositive() {
        catalog.products.forEach { assertTrue(it.id, it.priceCents > 0) }
    }

    @Test
    fun sourcesUseHttps() {
        catalog.products.forEach { assertTrue(it.id, it.sourceUrl.startsWith("https://")) }
    }

    @Test
    fun everyPartHasAnHttpsPhoto() {
        catalog.products.forEach { assertTrue(it.id, it.imageUrl?.startsWith("https://") == true) }
    }

    @Test
    fun specsArePlausible() {
        catalog.products.forEach { product ->
            val plausible = when (val specs = product.specs) {
                is SubwooferSpecs -> specs.rmsWatts in 50..5000 && specs.voiceCoils in 1..2 && specs.ohmsPerCoil in 0.5..8.0
                is AmplifierSpecs -> specs.ratings.isNotEmpty() && specs.ratings.all { it.ohms in AMP_LOADS && it.rmsWatts > 0 }
                is SpeakerSpecs -> specs.rmsWatts in 5..1000 && specs.ohms in 2.0..8.0 && (specs.sensitivityDb ?: 90.0) in 80.0..105.0
                is HeadUnitSpecs -> specs.preoutPairs in 0..4 && (specs.preoutVolts ?: 2.0) in 1.0..10.0
                is EnclosureSpecs -> specs.netCuFt in 0.2..15.0 && specs.subCount in 1..4
                is WiringKitSpecs -> specs.powerGauge in GAUGES && specs.fuseAmps in 20..500
                is Big3KitSpecs -> specs.gauge in GAUGES
            }
            assertTrue("${product.id}: ${product.specs}", plausible)
        }
    }

    @Test
    fun updatedOnIsIsoDate() {
        LocalDate.parse(catalog.updatedOn)
    }

    private companion object {
        val AMP_LOADS = setOf(0.5, 1.0, 2.0, 4.0)
        val GAUGES = setOf(0, 1, 2, 4, 8)
    }
}

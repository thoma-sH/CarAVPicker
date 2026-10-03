package com.caravpicker.core.data

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.PartCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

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
    fun everyCategoryHasAtLeastThreeParts() {
        PartCategory.entries.forEach { category ->
            val count = catalog.products.count { it.category == category }
            assertTrue("$category has $count parts", count >= 3)
        }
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
    fun amplifiersHaveRatings() {
        catalog.products.map { it.specs }.filterIsInstance<AmplifierSpecs>().forEach {
            assertTrue(it.ratings.isNotEmpty())
        }
    }

    @Test
    fun updatedOnIsIsoDate() {
        LocalDate.parse(catalog.updatedOn)
    }
}

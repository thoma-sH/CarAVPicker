package com.caravpicker.core.data

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TweeterSpecs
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
        assertTrue("${catalog.products.size} parts", catalog.products.size >= 2_300)
        val minimums = mapOf(
            PartCategory.HeadUnit to 45,
            PartCategory.Speaker to 280,
            PartCategory.Tweeter to 40,
            PartCategory.Subwoofer to 280,
            PartCategory.Amplifier to 100,
            PartCategory.Enclosure to 1_700,
            PartCategory.WiringKit to 8,
            PartCategory.Electrical to 3,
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
    fun headUnitsComeFromMoreThanPioneer() {
        mapOf("Kenwood" to 8, "Alpine" to 2, "Sony" to 2).forEach { (brand, minimum) ->
            val count = catalog.products.count { it.brand == brand && it.specs is HeadUnitSpecs }
            assertTrue("$brand has $count head units", count >= minimum)
        }
    }

    @Test
    fun newSubBrandsAreIn() {
        // Online Car Stereo carries the brands that don't sell online themselves; American Bass and PRV sell direct.
        mapOf("JL Audio" to 5, "Kicker" to 25, "Rockford Fosgate" to 8, "American Bass" to 50).forEach { (brand, minimum) ->
            val count = catalog.products.count { it.brand == brand && it.specs is SubwooferSpecs }
            assertTrue("$brand has $count subs", count >= minimum)
        }
        val prv = catalog.products.count { it.brand == "PRV Audio" && it.specs is TweeterSpecs }
        assertTrue("PRV Audio has $prv tweeters", prv >= 15)
    }

    @Test
    fun priceTablesArePlausible() {
        val shared = catalog.products.filter { it.offers.isNotEmpty() }
        assertTrue("${shared.size} parts at more than one store", shared.size >= 2)
        shared.forEach { part ->
            val stores = part.atEveryStore().map { it.store }
            assertTrue("${part.id} lists a store twice or one the app doesn't know", null !in stores && stores.size == stores.toSet().size)
            part.offers.forEach { offer ->
                assertTrue(part.id, offer.priceCents >= part.priceCents && offer.sourceUrl.startsWith("https://"))
            }
        }
    }

    @Test
    fun enclosuresComeFromTheBoxBuilders() {
        mapOf(
            "Proline X" to 1_000, "Basshead Supply" to 300, "SoundSkins" to 80, "Gately Audio" to 40, "Tru Spec" to 12,
            "Down4Sound" to 15, "Skar Audio" to 15,
        ).forEach { (brand, minimum) ->
            val count = catalog.products.count { it.brand == brand && it.specs is EnclosureSpecs }
            assertTrue("$brand has $count enclosures", count >= minimum)
        }
    }

    @Test
    fun down4SoundIsInEveryCategoryItMakes() {
        val minimums = mapOf(
            PartCategory.Speaker to 40,
            PartCategory.Tweeter to 1,
            PartCategory.Subwoofer to 25,
            PartCategory.Amplifier to 15,
            PartCategory.Enclosure to 15,
            PartCategory.WiringKit to 4,
            PartCategory.Electrical to 1,
        )
        minimums.forEach { (category, minimum) ->
            val count = catalog.products.count { it.brand == "Down4Sound" && it.category == category }
            assertTrue("Down4Sound has $count in $category", count >= minimum)
        }
    }

    @Test
    fun boxDetailsArePlausible() {
        catalog.products.mapNotNull { it.specs as? EnclosureSpecs }.forEach { box ->
            assertTrue("$box", listOfNotNull(box.widthInches, box.heightInches, box.depthInches).all { it in 3.0..80.0 })
            assertTrue("$box", (box.portAreaSqIn ?: 50.0) in 5.0..400.0)
            assertTrue("$box", box.builtFor == null || box.builtFor!!.model.isNotBlank())
        }
    }

    @Test
    fun handEnteredSpeakersListSensitivity() {
        // Focal and Morel come from spec sheets by hand. Both brands measure sensitivity at 2.83 V,
        // which the part page has to say so it compares fairly with 1 W ratings.
        catalog.products
            .filter { it.brand == "Focal" || it.brand == "Morel" }
            .forEach {
                val specs = it.specs as? SpeakerSpecs
                assertTrue(it.id, specs?.sensitivityDb != null && specs.sensitivityVolts == 2.83)
            }
    }

    @Test
    fun competitionGearIsDeepToo() {
        val proMids = catalog.products.filter { (it.specs as? SpeakerSpecs)?.kind == SpeakerKind.Midrange }
        assertTrue("${proMids.size} pro audio mids", proMids.size >= 25)
        assertTrue("Down4Sound mids", proMids.count { it.brand == "Down4Sound" } >= 6)
        val bigSubs = catalog.products.count { ((it.specs as? SubwooferSpecs)?.rmsWatts ?: 0) >= 2_000 }
        assertTrue("$bigSubs subs at 2,000 W RMS or more", bigSubs >= 20)
    }

    @Test
    fun storeRatingsArePlausible() {
        val rated = catalog.products.filter { it.rating != null }
        assertTrue("${rated.size} parts with store ratings", rated.size >= 180)
        rated.forEach {
            val rating = it.rating!!
            assertTrue(it.id, rating.stars in 1.0..5.0 && rating.count >= 1)
        }
    }

    @Test
    fun everyPartCanBeBought() {
        // Every part comes from a store the app knows. Shopify stores always get a cart id; the
        // rest are Skar, which has no cart link, and Down4Sound parts that need a choice made first.
        catalog.products.forEach { assertTrue("${it.id} at ${it.sourceUrl}", it.store != null) }
        catalog.products.filter { it.store?.hasCheckoutLinks == true }.forEach { assertTrue("${it.id} has no cart id", it.cartId != null) }
        val straightToCart = catalog.products.count { part -> part.store?.addToCartUrl(part) != null }
        assertTrue("$straightToCart of ${catalog.products.size} go straight to a cart", straightToCart >= catalog.products.size * MIN_CART_SHARE)
    }

    @Test
    fun noBossOrRockvilleParts() {
        val excluded = Regex("""\b(?:boss|rockville)\b""", RegexOption.IGNORE_CASE)
        catalog.products.forEach { assertTrue(it.id, !it.brand.contains(excluded) && "rockvilleaudio" !in it.sourceUrl) }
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
                is TweeterSpecs -> specs.rmsWatts in 10..1000 && specs.ohms in 2.0..16.0 && specs.sizeInches in 0.5..5.0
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
        const val MIN_CART_SHARE = 0.85
        val AMP_LOADS = setOf(0.5, 1.0, 2.0, 4.0)
        val GAUGES = setOf(0, 1, 2, 4, 8)
    }
}

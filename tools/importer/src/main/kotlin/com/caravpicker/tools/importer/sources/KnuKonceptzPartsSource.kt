package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.FuseKind
import com.caravpicker.core.domain.FuseSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.WireMaterial
import com.caravpicker.core.domain.WiringKitSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.WooProduct
import com.caravpicker.tools.importer.feet
import com.caravpicker.tools.importer.fuseRatings
import com.caravpicker.tools.importer.fuseStyle
import com.caravpicker.tools.importer.gauge
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.powerSpecs
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.requireOfc
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.storeJson
import com.caravpicker.tools.importer.storeRating

/**
 * KnuKonceptz's install parts besides wire: OFC amp kits, fuses, fuse holders, distribution
 * blocks and battery terminals, each from its own category of the store's API. A fuse is one
 * listing with the rating as a choice, so every rating becomes its own part at the listing's
 * price. Most of these have a choice to make, so the parts link to their page.
 */
class KnuKonceptzPartsSource : Source {
    override val name = "KnuKonceptz install parts"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        val seen = mutableSetOf<Long>()
        for (category in listOf(AMP_KITS, FUSES, FUSE_HOLDERS, BLOCKS, BATTERY_TERMINALS)) {
            val url = "$SITE/wp-json/wc/store/v1/products?category=$category&per_page=100"
            for (product in storeJson.decodeFromString<List<WooProduct>>(http.get(url))) {
                // The fused battery terminal is filed under two categories.
                if (!seen.add(product.id)) continue
                val title = plainText(product.name)
                val ratings = product.attributes.firstOrNull { it.name == "Amps" }?.terms.orEmpty()
                when {
                    !product.inStock || !product.purchasable -> result.skip(title, "out of stock")
                    category == FUSES && ratings.isNotEmpty() -> for (rating in ratings) {
                        result.add("$title ${rating.name} A") { part(product, "$title ${rating.name}A", fuse(title, rating.name)) }
                    }
                    category == AMP_KITS -> result.add(title) { part(product, title.substringBefore(" Complete").substringBefore(" Power Amp"), kit(product, title)) }
                    else -> result.add(title) { part(product, title, powerSpecs(title, plainText(product.description))) }
                }
            }
        }
        return result
    }

    private fun part(product: WooProduct, model: String, specs: PartSpecs): Product {
        // KnuKonceptz files a few aluminum parts under "CCA", which the catalog leaves out everywhere.
        val material = product.attributes.firstOrNull { it.name == "Material" }?.terms.orEmpty()
        if (material.any { it.name.contains("CCA") }) skip("copper-clad aluminum")
        return Product(
            id = productId("knukonceptz", model),
            brand = "KnuKonceptz",
            model = model,
            priceCents = product.prices.price.toIntOrNull() ?: skip("no price"),
            sourceUrl = product.permalink,
            imageUrl = product.images.firstOrNull()?.src,
            specs = specs,
            rating = storeRating(product.averageRating.toDoubleOrNull(), product.reviewCount),
        )
    }

    private fun fuse(title: String, amps: String) = FuseSpecs(
        kind = FuseKind.Fuse,
        style = fuseStyle(title) ?: skip("fuse style not stated"),
        amps = amps.toIntOrNull() ?: skip("no fuse rating"),
    )

    /** Only the Kolossus kits are OFC. A kit whose fuse is picked on the page has no one rating to list. */
    private fun kit(product: WooProduct, title: String): WiringKitSpecs {
        val text = plainText(product.description)
        requireOfc(text)
        return WiringKitSpecs(
            powerGauge = gauge(title) ?: skip("no wire gauge"),
            material = WireMaterial.Ofc,
            fuseAmps = fuseRatings(text).singleOrNull() ?: skip("the fuse is picked on the page"),
            powerLengthFeet = feet(text),
        )
    }

    private companion object {
        const val SITE = "https://www.knukonceptz.com"
        const val AMP_KITS = 603
        const val FUSES = 601
        const val FUSE_HOLDERS = 605
        const val BLOCKS = 602
        const val BATTERY_TERMINALS = 604
    }
}

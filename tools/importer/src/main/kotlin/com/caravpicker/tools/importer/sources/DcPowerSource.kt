package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AlternatorSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.pageUrl
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.vehicleFit

/**
 * DC Power builds high-output alternators. Its Shopify store lists one part number many times,
 * once per vehicle, like "270 Amp XP High Output Alternator (GMC Sierra 2.7L)". The importer
 * groups the listings by part number, so each alternator is one part with every vehicle it fits.
 */
class DcPowerSource : Source {
    override val name = "DC Power"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        // A LinkedHashMap keeps the part numbers in feed order, so the report reads the same each run.
        val byPartNumber = linkedMapOf<String, MutableList<Listing>>()
        for (product in http.shopifyProducts(STORE)) {
            val item = product.title.take(70)
            val title = TITLE.matchEntire(product.title)
            val sku = product.variants.first().sku.orEmpty()
            // The plain cast finish is the cheapest choice and needs no other option picked.
            val variant = product.variants.filter { it.available }.minByOrNull { it.priceCents() }
            when {
                product.productType in KITS -> result.skip(item, "bracket or cable kit")
                title == null -> result.skip(item, "title doesn't name one vehicle")
                variant == null -> result.skip(item, "out of stock")
                // A few listings say 370 Amp while the part number says 270, so neither can be trusted.
                "-${title.groupValues[1]}-" !in "$sku-" -> result.skip(item, "part number and title give different amps")
                else -> {
                    val listing = Listing(product, variant, title.groupValues[1].toInt(), title.groupValues[2], title.groupValues[3])
                    byPartNumber.getOrPut(partNumber(sku)) { mutableListOf() }.add(listing)
                }
            }
        }
        for ((number, listings) in byPartNumber) {
            result.add(number) { part(number, listings) }
        }
        return result
    }

    private fun part(number: String, listings: List<Listing>): Product {
        val fits = listings.mapNotNull { vehicleFit(it.vehicle) }.distinct()
        if (fits.isEmpty()) skip("no vehicle could be read")
        // The same part can cost a little more for some vehicles; the part shows the lowest price.
        val cheapest = listings.minBy { it.variant.priceCents() }
        val model = "${cheapest.amps} Amp ${cheapest.series} ($number)"
        return Product(
            id = productId("dc-power", number),
            brand = name,
            model = model,
            priceCents = cheapest.variant.priceCents(),
            sourceUrl = cheapest.product.pageUrl(STORE),
            imageUrl = cheapest.product.photoUrl(cheapest.variant),
            specs = AlternatorSpecs(amps = cheapest.amps, fits = fits),
            cartId = cheapest.variant.id.toString(),
        )
    }

    /** One vehicle's listing of a part number, with its cheapest variant. */
    private class Listing(
        val product: ShopifyProduct,
        val variant: ShopifyVariant,
        val amps: Int,
        val series: String,
        val vehicle: String,
    )

    private companion object {
        const val STORE = "https://dcpowerinc.com"
        val KITS = setOf("Bracket Kits", "Cable Kits")

        // "270 Amp XP High Output Alternator (GMC Sierra 2.7L)": amps, series and vehicle.
        val TITLE = Regex("""(\d+) Amp (XP|HP) High Output Alternator \((.+)\)""")

        /** "21883-270-XP-1" and "11198-270-XP3" → "21883-270-XP" and "11198-270-XP": the last number is the variant. */
        fun partNumber(sku: String): String = sku.uppercase().replace(Regex("""-?\d+$"""), "")
    }
}

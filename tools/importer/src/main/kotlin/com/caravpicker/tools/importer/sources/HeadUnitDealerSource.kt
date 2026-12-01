package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.dinSize
import com.caravpicker.tools.importer.headUnitFeatures
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.preoutCount
import com.caravpicker.tools.importer.preoutVolts
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.variantUrl
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * Car Toys and Pro Audio Center are Shopify dealers for the big head unit brands. Their feeds mix
 * receivers in with everything else, so a part counts as a head unit by its title. Marine,
 * vehicle-specific, open-box and refurbished units are left out. The specs come from the
 * description: "Pre-Outs: 3", "4V Pre-Outs", "Built-in Amplifier: 16W RMS x 4".
 */
class HeadUnitDealerSource(override val name: String, private val site: String) : Source {

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(site)) {
            val brand = BRANDS[product.vendor] ?: continue
            if (!HEAD_UNIT.containsMatchIn(product.title)) continue
            if (NOT_LISTED.containsMatchIn("${product.title} ${product.productType}")) continue
            val variant = product.variants.firstOrNull { it.available }
            if (variant == null) result.skip(product.title, "out of stock") else result.add(product.title) { part(product, variant, brand) }
        }
        return result
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, brand: String): Product {
        val text = plainText(product.bodyHtml)
        // The model code is the first word with both letters and digits: "Pioneer DMH-W3000NEX
        // Digital Media Receiver", "UTE-63BT Alpine Single DIN…". Sizes like 6.8" have no letters.
        val model = product.title.split(' ').map { it.trim(',', '|') }
            .firstOrNull { word -> word.any(Char::isDigit) && word.any(Char::isLetter) }
            ?: skip("no model code in the title")
        return Product(
            id = productId(brand.lowercase(), model),
            brand = brand,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.variantUrl(site, variant),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = HeadUnitSpecs(
                dinSize = dinSize(product.tags.joinToString(" ")) ?: dinSize(product.productType) ?: dinSize(product.title)
                    ?: dinSize(text) ?: skip("chassis size not stated"),
                preoutPairs = preoutCount(text) ?: skip("preouts not listed"),
                preoutVolts = preoutVolts(text),
                rmsWattsPerChannel = BUILT_IN_RMS.find("${product.title} $text")?.groupValues?.get(1)?.toInt(),
                features = headUnitFeatures("${product.title} $text"),
            ),
        )
    }

    private companion object {
        /** The big five head unit brands, by the name each store gives them. */
        val BRANDS = mapOf("Pioneer" to "Pioneer", "Kenwood" to "Kenwood", "Alpine" to "Alpine", "Sony" to "Sony", "JVC" to "JVC")
        val HEAD_UNIT = Regex("""receiver|radio|head unit|media player""", IGNORE_CASE)
        val NOT_LISTED = Regex(
            """marine|boat|powersport|motorcycle|direct replacement|open box|refurbished|package|bundle|remote control|""" +
                """cable|sleeve|cage|harness|\bfor (?:jeep|19\d\d|20\d\d)|wrangler|\bpkg\b""",
            IGNORE_CASE,
        )

        // "18W RMS x 4", the built-in amp's rating per channel.
        val BUILT_IN_RMS = Regex("""(\d+)\s*w(?:atts)?\s*rms\s*x\s*4\b""", IGNORE_CASE)
    }
}

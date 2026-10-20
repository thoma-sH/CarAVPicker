package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.boxMaterial
import com.caravpicker.tools.importer.boxType
import com.caravpicker.tools.importer.builtFor
import com.caravpicker.tools.importer.cubicFeet
import com.caravpicker.tools.importer.hertz
import com.caravpicker.tools.importer.labeledBoxSize
import com.caravpicker.tools.importer.pageUrl
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.portArea
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.subCount
import com.caravpicker.tools.importer.subSize
import kotlin.math.roundToInt
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * Basshead Supply builds a ported box for each popular sub ("Sundown Audio Dual 15\" NSV6 Ported
 * Enclosure"), including the ones American Bass sells. The title has the count, size and type,
 * and every description has the same two lines: "8.5 cubic feet net enclosure", "30.0 hz tuning".
 */
class BassheadSupplySource : Source {
    override val name = "Basshead Supply"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(STORE)) {
            if (product.productType != "Subwoofer Enclosures") continue
            val model = product.title.removeSuffix("Enclosure").trim()
            val variant = product.variants.firstOrNull { it.available }
            if (variant == null) result.skip(model, "out of stock") else result.add(model) { part(product, variant, model) }
        }
        return result
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, model: String): Product {
        val text = plainText(product.bodyHtml)
        val size = labeledBoxSize(text)
        val specs = EnclosureSpecs(
            subSizeInches = subSize(product.title) ?: skip("no whole-inch sub size"),
            subCount = subCount(product.title) ?: skip("no sub count"),
            boxType = boxType(product.title) ?: skip("box type not stated"),
            // Some pages print the volume to six places, like "4.209897 cubic feet".
            netCuFt = cubicFeet(Regex("""[\d.]+\s*cubic\s*feet\s*net""", IGNORE_CASE).find(text)?.value)
                ?.let { (it * 100).roundToInt() / 100.0 } ?: skip("no net volume"),
            tuningHz = hertz(Regex("""[\d.]+\s*hz\s*tuning""", IGNORE_CASE).find(text)?.value),
            portAreaSqIn = portArea(text)?.let { (it * 10).roundToInt() / 10.0 },
            widthInches = size?.width,
            heightInches = size?.height,
            depthInches = size?.depth,
            material = boxMaterial(text),
            builtFor = builtFor(BUILT_FOR.find(text)?.groupValues?.get(1)),
        )
        return Product(
            id = productId("basshead", model),
            brand = name,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.pageUrl(STORE),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = specs,
        )
    }

    private companion object {
        const val STORE = "https://bassheadsupply.com"

        // "Custom built enclosure specifically for the Sundown Audio XV4 8\" subwoofer."
        val BUILT_FOR = Regex("""specifically for the (.+?) \d+(?:\.\d+)?\s*["”]\s*subwoofer""", IGNORE_CASE)
    }
}

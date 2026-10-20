package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.BoxType
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.boxMaterial
import com.caravpicker.tools.importer.boxShape
import com.caravpicker.tools.importer.boxSizeInRow
import com.caravpicker.tools.importer.boxType
import com.caravpicker.tools.importer.builtFor
import com.caravpicker.tools.importer.number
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
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * Tru Spec's prefab boxes, sold by GP Car Audio. Each one is cut for a sub ("Kicker Solo X 12\"
 * L7X") and lists "Width × Height × Depth", "Net Internal Volume", "Tuning Frequency" and
 * "Port Area" rows. A title without a count word is a single box.
 */
class TruSpecSource : Source {
    override val name = "Tru Spec"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts("$STORE/collections/tru-spec-prefab-enclosures")) {
            val variant = product.variants.firstOrNull { it.available }
            val model = product.title.replace(Regex("""^tru spec\s+""", IGNORE_CASE), "").trim()
            if (variant == null) result.skip(model, "out of stock") else result.add(model) { part(product, variant, model) }
        }
        return result
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, model: String): Product {
        val text = plainText(product.bodyHtml)
        val size = boxSizeInRow(text)
        val tuning = number(Regex("""tuning frequency\s*:?\s*\d+(?:\.\d+)?""", IGNORE_CASE).find(text)?.value)
        val port = portArea(text)
        return Product(
            id = productId("tru-spec", model),
            brand = name,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.pageUrl(STORE),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = EnclosureSpecs(
                subSizeInches = subSize(product.title) ?: skip("no whole-inch sub size"),
                subCount = subCount(product.title) ?: 1,
                boxType = if (tuning != null || port != null) BoxType.Ported else boxType(text) ?: skip("box type not stated"),
                netCuFt = number(Regex("""net internal volume\s*:?\s*\d+(?:\.\d+)?""", IGNORE_CASE).find(text)?.value)
                    ?: skip("no net volume"),
                tuningHz = tuning,
                portAreaSqIn = port,
                widthInches = size?.width,
                heightInches = size?.height,
                depthInches = size?.depth,
                material = boxMaterial(Regex("""material\s*:\s*\w+""", IGNORE_CASE).find(text)?.value),
                shape = boxShape(product.title),
                builtFor = builtFor(BUILT_FOR.find(product.title)?.let { match -> match.groupValues[1].ifEmpty { match.groupValues[2] } }),
            ),
        )
    }

    private companion object {
        const val STORE = "https://gpcaraudio.com"

        // "…Prefab Dual Kicker Solo X 12\" L7X…" or "…Subwoofer Enclosure Sundown X".
        val BUILT_FOR = Regex("""(?i:prefab)\s+(?:(?i:single|dual|triple|quad)\s+)?([A-Z][\w ]+?)\s+\d+["”]|(?i:enclosure)\s+(?:for\s+)?([A-Z][\w ]+)$""")
    }
}

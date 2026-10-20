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
import com.caravpicker.tools.importer.boxType
import com.caravpicker.tools.importer.cubicFeet
import com.caravpicker.tools.importer.labeledBoxSize
import com.caravpicker.tools.importer.number
import com.caravpicker.tools.importer.pageUrl
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.portArea
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.subSize
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * Gately Audio's production boxes are slot ported and named by their size: "4.0cf - 2 x 12\" Subs
 * Back Port Back", "Sundown 4 x 12\" 9.0 cf". The JL Audio boxes give the volume in the
 * description instead. Many come with a choice of subs; only the box on its own is listed.
 */
class GatelySource : Source {
    override val name = "Gately Audio"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(STORE)) {
            if (!product.productType.startsWith("Production Enclosures") && !product.productType.startsWith("JL Audio Specific")) continue
            val model = product.title.replace(Regex("""\s+"""), " ").trim()
            val variant = product.variants.firstOrNull { it.available && (it.label == null || BOX_ONLY.containsMatchIn(it.title)) }
            if (variant == null) result.skip(model, "out of stock, or only sold with subs") else result.add(model) { part(product, variant, model) }
        }
        return result
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, model: String): Product {
        val text = plainText(product.bodyHtml)
        val size = labeledBoxSize(text)
        val layout = Regex("""(\d)\s*x\s*(?:JL\s*)?(\d+(?:\.\d+)?\s*["”])""", IGNORE_CASE).find(product.title)
        val specs = EnclosureSpecs(
            subSizeInches = subSize(layout?.groupValues?.get(2) ?: product.title) ?: skip("no whole-inch sub size"),
            subCount = layout?.groupValues?.get(1)?.toInt() ?: 1,
            boxType = if (Regex("""\bport""", IGNORE_CASE).containsMatchIn("${product.title} $text")) BoxType.Ported else boxType(text) ?: skip("box type not stated"),
            netCuFt = cubicFeetOrCf(product.title) ?: cubicFeetOrCf(text) ?: skip("no box volume"),
            tuningHz = TUNING.find(text)?.groupValues?.get(1)?.toDouble(),
            portAreaSqIn = portArea(text),
            mountingDepthInches = number(Regex("""mounting depth\s*:?\s*[\d.]+""", IGNORE_CASE).find(text)?.value),
            widthInches = size?.width,
            heightInches = size?.height,
            depthInches = size?.depth,
            material = boxMaterial(text),
        )
        return Product(
            id = productId("gately", model),
            brand = name,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.pageUrl(STORE),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = specs,
        )
    }

    /** Gately writes "4.0cf" or "9.0 cf" in titles, and "1.85 Cubic Feet" in descriptions. */
    private fun cubicFeetOrCf(text: String): Double? =
        Regex("""(\d*\.?\d+)\s*cf\b""", IGNORE_CASE).find(text)?.groupValues?.get(1)?.toDouble() ?: cubicFeet(text)

    private companion object {
        const val STORE = "https://gatelyaudio.com"
        val BOX_ONLY = Regex("""just the enclosure""", IGNORE_CASE)

        // "Tunes to 34hrz", "Tuned to 32hz".
        val TUNING = Regex("""tune[sd]?\s*to\s*(\d+(?:\.\d+)?)\s*h\w*z""", IGNORE_CASE)
    }
}

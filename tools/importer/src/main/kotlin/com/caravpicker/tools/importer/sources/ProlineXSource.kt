package com.caravpicker.tools.importer.sources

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
import com.caravpicker.tools.importer.cubicFeet
import com.caravpicker.tools.importer.hertz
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
 * Audio Intensity sells Proline X boxes, each cut for one sub: "JL Audio 12TW3 Box: Ported 12\"
 * Shallow Down Fire Enclosure", "AudioControl EPICX8 Triple Box: Sealed 8\" Wedge Enclosure".
 * Boxes for more than one sub give a "Net Total"; single boxes just say "1.52 cu ft net". A
 * multi-sub box that doesn't say whether its figure is per sub or the total is left out. Carpet
 * color is a variant, so the cheapest one in stock is listed.
 */
class ProlineXSource : Source {
    override val name = "Proline X"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(STORE)) {
            if (!product.productType.startsWith("Subwoofer Enclosure")) continue
            val title = TITLE.matchEntire(product.title.trim())
            val variant = product.variants.filter { it.available }.minByOrNull { it.priceCents() }
            when {
                title == null || "loaded" in product.title.lowercase() -> result.skip(product.title, "vehicle-specific or loaded box")
                variant == null -> result.skip(product.title, "out of stock")
                else -> result.add(product.title) { part(product, variant, title) }
            }
        }
        return result
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, title: MatchResult): Product {
        val (madeFor, type, size, style) = title.destructured
        val count = subCount(madeFor) ?: 1
        val model = "$madeFor $type $size\" $style".trim()
        val text = plainText(product.bodyHtml)
        val outside = boxSizeInRow(text)
        val specs = EnclosureSpecs(
            subSizeInches = subSize("$size\"") ?: skip("no whole-inch sub size"),
            subCount = count,
            boxType = boxType(type) ?: skip("box type not stated"),
            netCuFt = netVolume(text, count) ?: skip("doesn't say if the volume is per sub or the total"),
            tuningHz = hertz(Regex("""tuned\s*(?:to|at)?\s*[\d.]+\s*hz|[\d.]+\s*hz\s*tuning""", IGNORE_CASE).find(text)?.value),
            portAreaSqIn = portArea(text),
            widthInches = outside?.width,
            heightInches = outside?.height,
            depthInches = outside?.depth,
            material = boxMaterial(text),
            shape = boxShape(style),
            builtFor = builtFor(madeFor),
        )
        return Product(
            id = productId("proline-x", model),
            brand = name,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.pageUrl(STORE),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = specs,
        )
    }

    /**
     * "3.00 ft3 Net Total", "1.000 ft3 Net per Driver", or "0.98 ft3 Net per Chamber" with the
     * chambers counted ("3 Sealed Chambers"). A plain "2.81 cu ft net" is the total for a single
     * box, or for a multi-sub box that says its subs share one chamber.
     */
    private fun netVolume(text: String, count: Int): Double? {
        Regex("""[\d.]+\s*$VOLUME\s*net\s*total""", IGNORE_CASE).find(text)?.let { return cubicFeet(it.value) }
        Regex("""[\d.]+\s*$VOLUME\s*net\s*per\s*driver""", IGNORE_CASE).find(text)?.let { match -> return cubicFeet(match.value)?.times(count) }
        Regex("""[\d.]+\s*$VOLUME\s*net\s*per\s*chamber""", IGNORE_CASE).find(text)?.let { match ->
            val chambers = CHAMBERS.find(text)?.groupValues?.get(1)?.lowercase()?.let { COUNT_WORDS[it] ?: it.toInt() } ?: return null
            return cubicFeet(match.value)?.times(chambers)
        }
        if (count > 1 && !SHARED.containsMatchIn(text)) return null
        return cubicFeet(Regex("""[\d.]+\s*$VOLUME\s*net""", IGNORE_CASE).find(text)?.value)
    }

    private companion object {
        const val STORE = "https://audiointensity.com"
        const val VOLUME = """(?:cu\.?\s*ft|ft3|ft³|cubic\s*feet)"""
        val TITLE = Regex("""(.+?) Box: (Sealed|Ported|Bandpass) (\d+(?:\.\d+)?)" (.*?)\s*Enclosure""")
        val COUNT_WORDS = mapOf("two" to 2, "three" to 3, "four" to 4)
        val CHAMBERS = Regex("""\b(\d|two|three|four)\s+(?:sealed\s+|ported\s+|separate\s+)?chambers\b""", IGNORE_CASE)
        val SHARED = Regex(
            """shared\s+chamber|cu\s*ft\s*net\s*shared|holds\s+(?:two|three|four)\b[^.]{0,60}?\bin\s+[\d.]+\s*cubic\s*feet\s*net""",
            IGNORE_CASE,
        )
    }
}

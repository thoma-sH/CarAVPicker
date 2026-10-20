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
import com.caravpicker.tools.importer.boxType
import com.caravpicker.tools.importer.cubicFeet
import com.caravpicker.tools.importer.hertz
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.subCount
import com.caravpicker.tools.importer.subSize
import com.caravpicker.tools.importer.variantUrl
import org.jsoup.Jsoup
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * SoundSkins builds universal boxes and boxes for one truck, like "Toyota Tundra 2007-2023 Double
 * Cab Dual 10\" Sealed". Each listing has a spec table with one column per variant, headed by
 * the variant's SKU, so the specs are read from the column of the variant being listed.
 */
class SoundSkinsSource : Source {
    override val name = "SoundSkins"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(STORE)) {
            if (product.productType != "Enclosure") continue
            val columns = specColumns(product.bodyHtml)
            val variant = product.variants.filter { it.available && (columns.size == 1 || it.sku in columns) }.minByOrNull { it.priceCents() }
            val item = product.title.substringAfter('|').trim()
            when {
                columns.isEmpty() -> result.skip(item, "no spec table")
                variant == null -> result.skip(item, "out of stock")
                else -> result.add(item) { part(product, variant, columns) }
            }
        }
        return result
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, columns: Map<String, Map<String, String>>): Product {
        val specs = columns[variant.sku] ?: columns.values.first()
        // "Dodge RAM Enclosures - 2019+ Heavy Duty Single 8\" Ported - Premium USA Made…" → the part before "- Premium".
        val title = product.title.substringAfter('|').split(Regex("""\s*-\s*premium""", IGNORE_CASE)).first()
            .replace(Regex("""\s*enclosures\s*-\s*""", IGNORE_CASE), " ").trim()
        val layout = LAYOUT.find(title) ?: LAYOUT.find(variant.title) ?: skip("no sub count and size")
        val vehicle = title.take(layout.range.first).trim().takeUnless { it.isEmpty() || "universal" in title.lowercase() }
        val model = variant.title.replace(Regex("""\s+"""), " ").trim()
        return Product(
            id = productId("soundskins", model),
            brand = name,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.variantUrl(STORE, variant),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = EnclosureSpecs(
                subSizeInches = subSize(layout.groupValues[2] + "\"") ?: skip("no whole-inch sub size"),
                subCount = subCount(layout.groupValues[1]) ?: skip("no sub count"),
                boxType = boxType(variant.title) ?: boxType(title) ?: skip("box type not stated"),
                netCuFt = cubicFeet(specs["air space"]?.replace("³", "3")) ?: skip("no air space"),
                tuningHz = hertz(specs["tuning frequency"]),
                mountingDepthInches = inches(specs["mounting depth"]),
                widthInches = inches(specs["width"]),
                heightInches = inches(specs["height"]),
                depthInches = inches(specs["depth"]),
                material = boxMaterial(plainText(product.bodyHtml)),
                shape = boxShape(title),
                vehicle = vehicle,
            ),
        )
    }

    /** Spec rows by column: SKU (or the only column) → lowercase label → value. */
    private fun specColumns(html: String?): Map<String, Map<String, String>> {
        val table = Jsoup.parse(html.orEmpty()).selectFirst("table") ?: return emptyMap()
        val headers = table.select("thead th, tr:first-child th").drop(1).map { it.text().trim() }
        val columns = headers.associateWith { mutableMapOf<String, String>() }
        for (row in table.select("tbody tr")) {
            val cells = row.select("td").map { it.text().trim() }
            if (cells.size < 2) continue
            headers.forEachIndexed { index, sku -> cells.getOrNull(index + 1)?.let { columns.getValue(sku)[cells[0].lowercase()] = it } }
        }
        return columns
    }

    private companion object {
        const val STORE = "https://soundskinsglobal.com"

        // "Dual 10\"", "Single Sealed 8\"", "Quad 8\" Ported".
        val LAYOUT = Regex("""\b(single|dual|triple|quad)\s+(?:sealed\s+|ported\s+)?(\d+(?:\.\d+)?)\s*["”]""", IGNORE_CASE)
    }
}

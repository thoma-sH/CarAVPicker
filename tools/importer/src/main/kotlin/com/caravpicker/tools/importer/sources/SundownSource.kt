package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.SpecTable
import com.caravpicker.tools.importer.ampClass
import com.caravpicker.tools.importer.ampClassInModel
import com.caravpicker.tools.importer.ampRatings
import com.caravpicker.tools.importer.channelCount
import com.caravpicker.tools.importer.cubicFeet
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.number
import com.caravpicker.tools.importer.ohms
import com.caravpicker.tools.importer.pageUrl
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.ratingsInText
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.soldSingly
import com.caravpicker.tools.importer.soldSinglyInText
import com.caravpicker.tools.importer.speakerKind
import com.caravpicker.tools.importer.speakerSize
import com.caravpicker.tools.importer.subSize
import com.caravpicker.tools.importer.tweeterKind
import com.caravpicker.tools.importer.variantUrl
import com.caravpicker.tools.importer.voiceCoils
import com.caravpicker.tools.importer.voiceCoilsInCode
import com.caravpicker.tools.importer.watts
import com.caravpicker.tools.importer.wattsPerSpeaker
import org.jsoup.Jsoup
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * Sundown's feed has prices and stock. Amp ratings are in the feed's description text; sub and
 * speaker specs are in a table on each product page, with a column per model ("D2 Model").
 */
class SundownSource : Source {
    override val name = "Sundown Audio"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(STORE)) {
            val type = product.productType
            val columns by lazy { specColumns(http, product) }
            val build: (ShopifyVariant) -> Product = when {
                type.endsWith("Subwoofer") -> { variant -> subwoofer(product, variant, columns) }
                type.endsWith("Speakers") -> { variant -> speaker(product, variant, columns) }
                type == "Tweeters" -> { variant -> tweeter(product, variant, columns) }
                type.contains("Amplifier") -> { variant -> amplifier(product, variant) }
                else -> continue
            }
            if (isOffTopic(product)) {
                result.skip(product.title, "used, refurbished, marine or another brand")
                continue
            }
            for (variant in product.variants) {
                val item = "${product.title} ${variant.label.orEmpty()}".trim()
                if (variant.available) result.add(item) { build(variant) } else result.skip(item, "out of stock")
            }
        }
        return result
    }

    private fun subwoofer(product: ShopifyProduct, variant: ShopifyVariant, columns: Map<String, SpecTable>): Product {
        val table = columnFor(columns, variant) ?: skip("no spec table for this model")
        val coils = voiceCoils(variant.label) ?: voiceCoilsInCode(variant.sku) ?: skip("no voice coil spec")
        return part(
            product, variant, "${seriesName(product.title)} ${coils.code}",
            SubwooferSpecs(
                sizeInches = subSize(product.productType) ?: skip("no whole-inch size"),
                rmsWatts = watts(table["RMS Power"]) ?: skip("no RMS rating"),
                voiceCoils = coils.count,
                ohmsPerCoil = coils.ohms,
                mountingDepthInches = inches(table["Mounting Depth"]),
                sealedCuFt = cubicFeet(table["Sealed Enclosure"]),
                portedCuFt = cubicFeet(table["Ported Enclosure"]),
            ),
        )
    }

    private fun speaker(product: ShopifyProduct, variant: ShopifyVariant, columns: Map<String, SpecTable>): Product {
        val table = columnFor(columns, variant) ?: skip("no spec table for this model")
        val code = modelCode(product.title) ?: skip("no model code in the title")
        val model = listOfNotNull(code, variant.label.takeIf { product.variants.size > 1 }).joinToString(" ")
        val kind = speakerKind(product.title) ?: skip("not a coaxial, component or midrange speaker")
        return part(
            product, variant, model,
            SpeakerSpecs(
                size = speakerSize(product.productType) ?: skip("size not listed"),
                kind = kind,
                rmsWatts = wattsPerSpeaker(table["Power (RMS)", "RMS Power"]) ?: skip("no RMS rating"),
                ohms = ohms(table["Nominal Impedance"]) ?: ohms(variant.label) ?: skip("no impedance"),
                sensitivityDb = number(table["Sensitivity"]),
                mountingDepthInches = inches(table["Mounting Depth"]),
                soldSingly = soldSinglyInText(plainText(product.bodyHtml))
                    ?: if (kind == SpeakerKind.Midrange) skip(NOT_SINGLE_OR_PAIR) else false,
            ),
        )
    }

    private fun tweeter(product: ShopifyProduct, variant: ShopifyVariant, columns: Map<String, SpecTable>): Product {
        val table = columnFor(columns, variant) ?: skip("no spec table for this model")
        val code = modelCode(product.title) ?: skip("no model code in the title")
        val model = listOfNotNull(code, variant.label.takeIf { product.variants.size > 1 }).joinToString(" ")
        return part(
            product, variant, model,
            TweeterSpecs(
                kind = tweeterKind(product.title)
                    ?: product.title.takeUnless { it.contains("driver", ignoreCase = true) }?.let { tweeterKind(plainText(product.bodyHtml)) }
                    ?: skip("tweeter type not stated"),
                sizeInches = inches(table["Outer Diameter", "Size", "Nominal Size"]) ?: inches(product.title) ?: skip("size not listed"),
                rmsWatts = watts(table["Power (RMS)", "RMS Power"]) ?: skip("no RMS rating"),
                ohms = ohms(table["Nominal Impedance"]) ?: ohms(variant.label) ?: skip("no impedance"),
                sensitivityDb = number(table["Sensitivity"]),
                soldSingly = soldSinglyInText(plainText(product.bodyHtml)) ?: soldSingly(product.title) ?: skip(NOT_SINGLE_OR_PAIR),
            ),
        )
    }

    private fun amplifier(product: ShopifyProduct, variant: ShopifyVariant): Product {
        val model = modelCode(product.title) ?: skip("no model code in the title")
        val channels = channelCount(product.productType) ?: skip("channel count not listed")
        val text = plainText(product.bodyHtml)
        val ratings = ampRatings(ratingsInText(text), channels) ?: skip("two different ratings for one load")
        return part(
            product, variant, model,
            AmplifierSpecs(
                channels = channels,
                ampClass = ampClass("${product.title} $text") ?: ampClassInModel(model),
                ratings = ratings.ifEmpty { skip("no RMS ratings") },
            ),
        )
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, model: String, specs: PartSpecs) =
        Product(
            id = productId("sundown", model),
            brand = name,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.variantUrl(STORE, variant),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = specs,
        )

    /** Each column of the page's spec tables, by header: "D2 Model", "NeoPro-8 4 Ω", or just the model. */
    private fun specColumns(http: Http, product: ShopifyProduct): Map<String, SpecTable> {
        val columns = linkedMapOf<String, MutableList<Pair<String, String>>>()
        for (table in Jsoup.parse(http.get(product.pageUrl(STORE))).select("table.ia-spec-table")) {
            val rows = table.select("tr")
            val headers = rows.firstOrNull()?.select("th, td")?.drop(1)?.map { it.text() } ?: continue
            for (row in rows.drop(1)) {
                val cells = row.select("th, td").map { it.text() }
                val label = cells.firstOrNull() ?: continue
                headers.forEachIndexed { i, header ->
                    cells.getOrNull(i + 1)?.let { columns.getOrPut(header) { mutableListOf() } += label to it }
                }
            }
        }
        return columns.mapValues { SpecTable(it.value) }
    }

    /** The only column, or the one whose header names the same coils ("D2") or impedance ("4 Ω"). */
    private fun columnFor(columns: Map<String, SpecTable>, variant: ShopifyVariant): SpecTable? {
        if (columns.size == 1) return columns.values.single()
        val coils = voiceCoils(variant.label) ?: voiceCoilsInCode(variant.sku)
        val ohms = ohms(variant.label)
        return columns.entries.firstOrNull { (header, _) ->
            if (coils != null) voiceCoils(header) == coils else ohms != null && ohms(header) == ohms
        }?.value
    }

    private fun isOffTopic(product: ShopifyProduct): Boolean =
        "yardsale" in product.tags || "Marine" in product.tags ||
            Regex("""\bused\b|refurbished|powersports|marine|stereo integrity""", IGNORE_CASE).containsMatchIn(product.title)

    private companion object {
        const val NOT_SINGLE_OR_PAIR = "doesn't say if it's sold single or in pairs"
        const val STORE = "https://sundownaudio.com"

        /** "SA-Series v.3 12" Subwoofer" → "SA-Series v.3 12"". Titles without a size lose wattage and "Subwoofer". */
        fun seriesName(title: String): String {
            val name = title.removePrefix("Sundown Audio").trim()
            val inch = name.indexOf('"')
            return if (inch > 0) name.substring(0, inch + 1) else name.replace(Regex("""\s*\b\d+W\b|\s*\bSubwoofers?\b"""), "").trim()
        }

        /** "SAEv4-2000.1D Amplifier" → "SAEv4-2000.1D", "NeoPro-8 v.4 8" Pro Audio…" → "NeoPro-8 v.4". */
        fun modelCode(title: String): String? {
            val words = title.removePrefix("Sundown Audio").trim().split(' ')
            val index = words.indexOfFirst { word -> word.any { it.isDigit() } }
            if (index < 0) return null
            val version = words.getOrNull(index + 1)?.takeIf { it.matches(Regex("""[vV]\.?\d+""")) }
            return listOfNotNull(words[index], version).joinToString(" ")
        }
    }
}

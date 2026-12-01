package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.WireSpecs
import com.caravpicker.core.domain.WireUse
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.WooProduct
import com.caravpicker.tools.importer.WooTerm
import com.caravpicker.tools.importer.gauge
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.requireOfc
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.storeJson
import com.caravpicker.tools.importer.storeRating
import com.caravpicker.tools.importer.wireMaterial
import com.caravpicker.tools.importer.wireUse
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * KnuKonceptz makes OFC power, speaker and remote wire and sells most of it by the foot. Its
 * WooCommerce Store API lists each wire once, with gauge, color and length as choices. Each gauge
 * becomes its own part, priced from a "By the Foot" choice, which the API returns by its own id.
 * Color is still the shopper's choice, so the parts link to their page.
 */
class KnuKonceptzSource : Source {
    override val name = "KnuKonceptz"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        val products = storeJson.decodeFromString<List<WooProduct>>(http.get("$SITE/wp-json/wc/store/v1/products?search=wire&per_page=100"))
        for (product in products) {
            val title = plainText(product.name)
            val lengths = termsOf(product, "Length (Feet)")
            when {
                lengths.none { it.slug == BY_THE_FOOT } -> result.skip(title, "not sold by the foot")
                termsOf(product, "Application").none { it.name == "Car" } -> result.skip(title, "not made for cars")
                else -> for (gauge in termsOf(product, "Gauge")) {
                    result.add("$title ${gauge.name}") { part(http, product, title, gauge) }
                }
            }
        }
        return result
    }

    private fun termsOf(product: WooProduct, attribute: String): List<WooTerm> =
        product.attributes.firstOrNull { it.name == attribute }?.terms.orEmpty()

    private fun part(http: Http, product: WooProduct, title: String, gauge: WooTerm): Product {
        // The title is surest when it names the copper; some descriptions bring up CCA only to compare.
        requireOfc(if (wireMaterial(title) != null) title else plainText(product.description))
        // Plain gauges only, like "4" or "1/0". "12/4" is four-conductor speaker cable.
        if (!gauge.name.matches(Regex("""\d+|[1-4]/0"""))) skip("not a single-conductor gauge")
        val awg = gauge("${gauge.name} AWG") ?: skip("no wire gauge")
        val choices = product.variations.filter { variation ->
            variation.attributes.any { it.name == "Gauge" && it.value == gauge.slug } &&
                variation.attributes.any { it.name == "Length (Feet)" && it.value == BY_THE_FOOT }
        }
        // The first color in stock gives the price.
        val foot = choices.asSequence().take(COLORS_TRIED)
            .map { storeJson.decodeFromString<WooProduct>(http.get("$SITE/wp-json/wc/store/v1/products/${it.id}")) }
            .firstOrNull { it.inStock && it.purchasable }
            ?: skip(if (choices.isEmpty()) "this gauge isn't sold by the foot" else "out of stock")
        val model = "${title.replace(NOT_IN_NAME, "").trim()} ${gauge.name} AWG"
        return Product(
            id = productId("knukonceptz", model),
            brand = name,
            model = model,
            priceCents = foot.prices.price.toIntOrNull() ?: skip("no price"),
            // This link opens the page with the gauge and "By the Foot" already picked.
            sourceUrl = foot.permalink,
            imageUrl = (foot.images.firstOrNull() ?: product.images.firstOrNull())?.src,
            specs = WireSpecs(
                gauge = awg,
                // Wire 8 gauge or thicker that doesn't say otherwise is power and ground wire.
                use = wireUse(title) ?: if (awg <= 8) WireUse.PowerGround else skip("wire use not stated"),
                tinned = "tinned" in title.lowercase(),
            ),
            rating = storeRating(product.averageRating.toDoubleOrNull(), product.reviewCount),
        )
    }

    private companion object {
        const val SITE = "https://www.knukonceptz.com"
        const val BY_THE_FOOT = "by-the-foot"
        const val COLORS_TRIED = 3

        // The series name ends where the description starts: "Kolossus Flex Tinned OFC Battery
        // Power/Ground Wire" → "Kolossus Flex", "Kord Ultra Flex Oxygen Free Copper Speaker Wire" → "Kord Ultra Flex".
        val NOT_IN_NAME = Regex("""\s+(?:\d+\s+gauge|oxygen|ofc|tinned|copper|battery|power|speaker|primary|blue|red|black)\b.*""", IGNORE_CASE)
    }
}

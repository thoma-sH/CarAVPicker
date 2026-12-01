package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.TweeterKind
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.WooProduct
import com.caravpicker.tools.importer.dspSpecs
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.number
import com.caravpicker.tools.importer.ohms
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.storeJson
import com.caravpicker.tools.importer.storeRating
import com.caravpicker.tools.importer.watts

/**
 * PRV Audio runs on WooCommerce, whose Store API lists products with their specs as attributes,
 * like "Impedance" = "4 Ohm", plus the price and reviews. The tweeters and the DSPs are read.
 * PRV names its pairs in the title ("TW350Ti-4 SLIM (PAIR)"); everything else is sold one at a time.
 */
class PrvAudioSource : Source {
    override val name = "PRV Audio"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        readDsps(http, result)
        var page = 1
        while (true) {
            val url = "$STORE/wp-json/wc/store/v1/products?category=$TWEETERS&per_page=$PAGE_SIZE&page=$page"
            val products = storeJson.decodeFromString<List<WooProduct>>(http.get(url))
            for (product in products) {
                val title = plainText(product.name)
                if (!product.inStock || !product.purchasable) result.skip(title, "out of stock") else result.add(title) { part(product, title) }
            }
            // A short page is the last one.
            if (products.size < PAGE_SIZE) break
            page++
        }
        return result
    }

    /** PRV names its DSPs by their channels: the "DSP 2.8X" takes 2 in and sends 8 out. */
    private fun readDsps(http: Http, result: SourceResult) {
        val url = "$STORE/wp-json/wc/store/v1/products?category=$PROCESSORS&per_page=$PAGE_SIZE"
        for (product in storeJson.decodeFromString<List<WooProduct>>(http.get(url))) {
            val title = plainText(product.name)
            if (!title.startsWith("DSP") || title.contains("open box", ignoreCase = true)) continue
            if (!product.inStock || !product.purchasable) {
                result.skip(title, "out of stock")
                continue
            }
            result.add(title) {
                Product(
                    id = productId("prv", title),
                    brand = name,
                    model = title,
                    priceCents = product.prices.price.toIntOrNull() ?: skip("no price"),
                    sourceUrl = product.permalink,
                    imageUrl = product.images.firstOrNull()?.src,
                    specs = dspSpecs(title, plainText(product.description)),
                    rating = storeRating(product.averageRating.toDoubleOrNull(), product.reviewCount),
                    cartId = product.id.toString(),
                )
            }
        }
    }

    private fun part(product: WooProduct, title: String): Product {
        val attributes = product.attributes.associate { it.name to it.terms.joinToString(", ") { term -> term.name } }
        val pair = title.contains("PAIR", ignoreCase = true)
        val model = title.replace(Regex("""\(\s*pair\s*\)""", RegexOption.IGNORE_CASE), "").trim()
        return Product(
            id = productId("prv", model),
            brand = name,
            model = model,
            priceCents = product.prices.price.toIntOrNull() ?: skip("no price"),
            sourceUrl = product.permalink,
            imageUrl = product.images.firstOrNull()?.src,
            specs = TweeterSpecs(
                kind = when {
                    title.contains("bullet", ignoreCase = true) -> TweeterKind.Bullet
                    attributes["Diaphragm Material"].orEmpty().contains("dome", ignoreCase = true) -> TweeterKind.Dome
                    // The rest are PRV's compression super tweeters, with the horn built in.
                    else -> TweeterKind.Horn
                },
                // PRV sizes its tweeters by voice coil, the way compression drivers are sold.
                sizeInches = inches(attributes["Voice Coil Diameter"]) ?: skip("size not listed"),
                // The continuous rating. PRV's "program power" is twice that, the way pro audio rates peaks.
                rmsWatts = watts(attributes["Nominal Power Handling"]) ?: skip("no RMS rating"),
                ohms = ohms(attributes["Impedance"]) ?: skip("no impedance"),
                sensitivityDb = number(attributes["Sensitivity (1W/1M)"]),
                soldSingly = !pair,
            ),
            rating = storeRating(product.averageRating.toDoubleOrNull(), product.reviewCount),
            cartId = product.id.toString(),
        )
    }

    private companion object {
        const val STORE = "https://prvaudio.com"
        const val TWEETERS = 90
        const val PROCESSORS = 95
        const val PAGE_SIZE = 100
    }
}

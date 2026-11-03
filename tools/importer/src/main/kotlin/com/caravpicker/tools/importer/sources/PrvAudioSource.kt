package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.TweeterKind
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.number
import com.caravpicker.tools.importer.ohms
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.storeJson
import com.caravpicker.tools.importer.storeRating
import com.caravpicker.tools.importer.watts
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * PRV Audio runs on WooCommerce, whose Store API lists products with their specs as attributes,
 * like "Impedance" = "4 Ohm", plus the price and reviews. Only the tweeters are read for now.
 * PRV names its pairs in the title ("TW350Ti-4 SLIM (PAIR)"); everything else is sold one at a time.
 */
class PrvAudioSource : Source {
    override val name = "PRV Audio"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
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
        const val PAGE_SIZE = 100
    }
}

// The fields of the WooCommerce Store API's product list that the importer reads.

@Serializable
private class WooProduct(
    val id: Long,
    val name: String,
    val permalink: String,
    val prices: WooPrices,
    val images: List<WooImage> = emptyList(),
    val attributes: List<WooAttribute> = emptyList(),
    @SerialName("is_in_stock") val inStock: Boolean = false,
    @SerialName("is_purchasable") val purchasable: Boolean = false,
    @SerialName("average_rating") val averageRating: String = "0",
    @SerialName("review_count") val reviewCount: Int = 0,
)

/** Prices come in cents, as text. */
@Serializable
private class WooPrices(val price: String)

@Serializable
private class WooImage(val src: String)

@Serializable
private class WooAttribute(val name: String, val terms: List<WooTerm> = emptyList())

@Serializable
private class WooTerm(val name: String)

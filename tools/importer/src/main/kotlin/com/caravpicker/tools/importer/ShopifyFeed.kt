package com.caravpicker.tools.importer

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Sundown, DS18, Pioneer, CT Sounds and World Wide Stereo run on Shopify, which publishes every
// product with its variants, prices and stock at /products.json (or /collections/<name>/products.json).

@Serializable
class ShopifyProduct(
    val title: String,
    val handle: String,
    val vendor: String = "",
    @SerialName("product_type") val productType: String = "",
    val tags: List<String> = emptyList(),
    @SerialName("body_html") val bodyHtml: String? = null,
    val variants: List<ShopifyVariant>,
    val images: List<ShopifyImage> = emptyList(),
)

@Serializable
class ShopifyVariant(
    val id: Long,
    val title: String,
    val sku: String? = null,
    val price: String,
    val available: Boolean = false,
    @SerialName("featured_image") val featuredImage: ShopifyImage? = null,
) {
    /** The variant's own name, or null for single-variant products ("Default Title"). */
    val label: String? get() = title.takeUnless { it == "Default Title" }
}

@Serializable
class ShopifyImage(val src: String)

@Serializable
private class ShopifyPage(val products: List<ShopifyProduct>)

/** Every product in a Shopify store's public feed, read 250 at a time. */
fun Http.shopifyProducts(store: String): List<ShopifyProduct> {
    val products = mutableListOf<ShopifyProduct>()
    var page = 1
    while (true) {
        val batch = storeJson.decodeFromString<ShopifyPage>(get("$store/products.json?limit=250&page=$page")).products
        if (batch.isEmpty()) return products
        products += batch
        page++
    }
}

fun ShopifyProduct.pageUrl(store: String) = "$store/products/$handle"

/** Links straight to the variant when the product has more than one. */
fun ShopifyProduct.variantUrl(store: String, variant: ShopifyVariant) =
    pageUrl(store) + if (variants.size > 1) "?variant=${variant.id}" else ""

/** The variant's photo, or the product's first one, asked for at 600 px wide. */
fun ShopifyProduct.photoUrl(variant: ShopifyVariant): String? {
    val src = (variant.featuredImage ?: images.firstOrNull())?.src ?: return null
    return src + (if ('?' in src) "&" else "?") + "width=600"
}

fun ShopifyVariant.priceCents(): Int = cents(price.toDouble())

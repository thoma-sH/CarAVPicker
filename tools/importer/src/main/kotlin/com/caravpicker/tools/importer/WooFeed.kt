package com.caravpicker.tools.importer

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// The fields of the WooCommerce Store API (/wp-json/wc/store/v1/products) that the importer reads.

@Serializable
class WooProduct(
    val id: Long,
    val name: String,
    val permalink: String,
    val prices: WooPrices,
    val description: String = "",
    val images: List<WooImage> = emptyList(),
    val attributes: List<WooAttribute> = emptyList(),
    val variations: List<WooVariation> = emptyList(),
    @SerialName("is_in_stock") val inStock: Boolean = false,
    @SerialName("is_purchasable") val purchasable: Boolean = false,
    @SerialName("average_rating") val averageRating: String = "0",
    @SerialName("review_count") val reviewCount: Int = 0,
)

/** Prices come in cents, as text. */
@Serializable
class WooPrices(val price: String)

@Serializable
class WooImage(val src: String)

@Serializable
class WooAttribute(val name: String, val terms: List<WooTerm> = emptyList())

/** An attribute's value, like "1/0", with the [slug] variations use for it, like "1-0". */
@Serializable
class WooTerm(val name: String, val slug: String = "")

/** One set of choices of a variable product. Its price and stock come from its own product page. */
@Serializable
class WooVariation(val id: Long, val attributes: List<WooChoice> = emptyList())

/** A variation's choice for one attribute, written as the term's slug. Null when any value will do. */
@Serializable
class WooChoice(val name: String, val value: String? = null)

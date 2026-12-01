package com.caravpicker.core.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Catalog(
    val updatedOn: String,
    val products: List<Product>,
)

@Serializable
data class Product(
    val id: String,
    val brand: String,
    val model: String,
    /** List price on [Catalog.updatedOn]. */
    val priceCents: Int,
    /** Manufacturer or store page the specs were copied from. */
    val sourceUrl: String,
    val imageUrl: String? = null,
    val specs: PartSpecs,
    /** Shopper reviews on the [sourceUrl] store, if it shows any. */
    val rating: StoreRating? = null,
    /** The store's own id for this part in its add-to-cart link: a Shopify variant id or a product number. */
    val cartId: String? = null,
    /** Choices the store wants before it adds the part, like "No signature", as form field to value. */
    val cartOptions: Map<String, String> = emptyMap(),
    /** Other stores that sell the same part. The fields above are the cheapest store's. */
    val offers: List<Offer> = emptyList(),
    /** Where the part sits from budget to competition. Set by hand in the importer's tiers file. */
    val tier: Tier? = null,
) {
    val category: PartCategory get() = specs.category
    val name: String get() = "$brand $model"
    val store: Store? get() = Store.of(sourceUrl)

    /** The price of a pair for drivers sold one at a time, so they compare fairly with pairs. */
    val pairPriceCents: Int get() = if (specs.pricedPerDriver) priceCents * 2 else priceCents

    /** This part at every store that sells it, cheapest first, for the price table. */
    fun atEveryStore(): List<Product> {
        val listings = mutableListOf(this)
        for (offer in offers) {
            listings.add(
                copy(
                    priceCents = offer.priceCents,
                    sourceUrl = offer.sourceUrl,
                    rating = offer.rating,
                    cartId = offer.cartId,
                    cartOptions = offer.cartOptions,
                    offers = emptyList(),
                ),
            )
        }
        return listings.sortedBy { it.priceCents }
    }
}

@Serializable
data class StoreRating(val stars: Double, val count: Int)

/**
 * Sound quality (SQ) parts aim for clean, accurate sound; SPL parts aim for loud bass. The
 * budget and mid-level tiers have both, the top tier is high-end SQ or competition SPL.
 */
@Serializable
enum class Tier {
    @SerialName("Budget SQ") BudgetSq,
    @SerialName("Budget SPL") BudgetSpl,
    @SerialName("Mid-level SQ") MidSq,
    @SerialName("Mid-level SPL") MidSpl,
    @SerialName("High-end SQ") HighEndSq,
    @SerialName("Competition SPL") CompetitionSpl,
}

/** Another store's listing of a part: its page, price, reviews and cart id. */
@Serializable
data class Offer(
    val sourceUrl: String,
    val priceCents: Int,
    val rating: StoreRating? = null,
    val cartId: String? = null,
    val cartOptions: Map<String, String> = emptyMap(),
)

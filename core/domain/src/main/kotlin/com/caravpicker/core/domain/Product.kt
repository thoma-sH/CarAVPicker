package com.caravpicker.core.domain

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
) {
    val category: PartCategory get() = specs.category
    val name: String get() = "$brand $model"
    val store: Store? get() = Store.of(sourceUrl)

    /** The price of a pair for drivers sold one at a time, so they compare fairly with pairs. */
    val pairPriceCents: Int get() = if (specs.pricedPerDriver) priceCents * 2 else priceCents
}

@Serializable
data class StoreRating(val stars: Double, val count: Int)

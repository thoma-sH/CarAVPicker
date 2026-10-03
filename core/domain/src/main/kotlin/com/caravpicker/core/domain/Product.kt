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
) {
    val category: PartCategory get() = specs.category
    val name: String get() = "$brand $model"
}

package com.caravpicker.core.domain

interface CatalogRepository {
    suspend fun catalog(): Catalog

    suspend fun products(category: PartCategory): List<Product> =
        catalog().products.filter { it.category == category }

    suspend fun product(id: String): Product? =
        catalog().products.find { it.id == id }
}

package com.caravpicker.core.ui

import com.caravpicker.core.domain.Product

/** What a shopper narrowed a parts list down to. The default filter lets everything through. */
data class PartFilter(
    val query: String = "",
    val size: String? = null,
    val brand: String? = null,
) {
    val isActive: Boolean get() = query.isNotBlank() || size != null || brand != null

    /** Every word of the query has to appear in the name, so "skar 12" finds the Skar 12s. */
    fun matches(product: Product): Boolean =
        (size == null || product.specs.sizeLabel() == size) &&
            (brand == null || product.brand == brand) &&
            query.split(' ').filter { it.isNotBlank() }.all { product.name.contains(it, ignoreCase = true) }
}

/** The size and brand chips worth showing: only values at least one of the parts has. */
data class FilterOptions(val sizes: List<String>, val brands: List<String>)

fun filterOptions(products: List<Product>) = FilterOptions(
    sizes = products.sortedBy { it.specs.sizeOrder() }.map { it.specs.sizeLabel() }.distinct(),
    brands = products.map { it.brand }.distinct().sorted(),
)

package com.caravpicker.core.domain

import kotlinx.coroutines.flow.StateFlow

/** The parts a user has picked, as product id to quantity, in the order they were added. */
interface BuildRepository {
    val quantities: StateFlow<Map<String, Int>>

    /** Sets how many of a part the build has. Zero takes it out. */
    suspend fun setQuantity(productId: String, quantity: Int)
}

data class BuildLine(val product: Product, val quantity: Int) {
    val totalCents: Int get() = product.priceCents * quantity
}

/** The build's parts that are still in the catalog. Parts dropped by a catalog refresh are left out. */
fun buildLines(quantities: Map<String, Int>, catalog: Catalog): List<BuildLine> {
    val byId = catalog.products.associateBy { it.id }
    return quantities.mapNotNull { (id, quantity) -> byId[id]?.let { BuildLine(it, quantity) } }
}

/** One store's share of a build. Each store takes payment on its own site, so each is its own checkout. */
data class StoreOrder(val store: Store, val lines: List<BuildLine>) {
    val totalCents: Int get() = lines.sumOf { it.totalCents }
    val checkoutUrl: String? get() = store.checkoutUrl(lines)
}

fun storeOrders(lines: List<BuildLine>): List<StoreOrder> =
    lines.groupBy { it.product.store }.mapNotNull { (store, storeLines) -> store?.let { StoreOrder(it, storeLines) } }

/** Drivers sold one at a time go in two at a time, since nobody runs one door speaker. */
val Product.startingQuantity: Int get() = if (specs.pricedPerDriver) 2 else 1

package com.caravpicker.core.domain

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/** The parts a user has picked, as product id to quantity in the order they were added, and their car. */
interface BuildRepository {
    val quantities: StateFlow<Map<String, Int>>

    /** The ids of the parts the user has already ordered, so the build doubles as a checklist. */
    val ordered: StateFlow<Set<String>>

    /** The car the build goes in, or null until the user picks one. */
    val vehicle: StateFlow<Vehicle?>

    /** Sets how many of a part the build has. Zero takes it out. */
    suspend fun setQuantity(productId: String, quantity: Int)

    suspend fun setVehicle(vehicle: Vehicle?)

    /** Checks parts off as ordered, or back on with [isOrdered] false. */
    suspend fun setOrdered(productIds: List<String>, isOrdered: Boolean)
}

/** What the build file holds: the car, each part's quantity in the order the parts were added, and the parts ordered so far. */
@Serializable
data class SavedBuild(
    val vehicle: Vehicle? = null,
    val items: Map<String, Int> = emptyMap(),
    val ordered: Set<String> = emptySet(),
)

data class BuildLine(val product: Product, val quantity: Int, val ordered: Boolean = false) {
    val totalCents: Int get() = product.priceCents * quantity
}

/** The build's parts that are still in the catalog. Parts dropped by a catalog refresh are left out. */
fun buildLines(quantities: Map<String, Int>, catalog: Catalog, ordered: Set<String> = emptySet()): List<BuildLine> {
    val byId = catalog.products.associateBy { it.id }
    return quantities.mapNotNull { (id, quantity) -> byId[id]?.let { BuildLine(it, quantity, id in ordered) } }
}

/** One store's share of a build. Each store takes payment on its own site, so each is its own checkout. */
data class StoreOrder(val store: Store, val lines: List<BuildLine>) {
    val totalCents: Int get() = lines.sumOf { it.totalCents }
    val checkoutUrl: String? get() = store.checkoutUrl(lines)
}

fun storeOrders(lines: List<BuildLine>): List<StoreOrder> =
    lines.groupBy { it.product.store }.mapNotNull { (store, storeLines) -> store?.let { StoreOrder(it, storeLines) } }

/**
 * Drivers sold one at a time go in two at a time, since nobody runs one door speaker. Wire goes
 * in by the foot, starting at about one run from the battery to the trunk.
 */
val Product.startingQuantity: Int
    get() = when {
        specs.soldByTheFoot -> WIRE_STARTING_FEET
        specs.pricedPerDriver -> 2
        else -> 1
    }

const val WIRE_STARTING_FEET = 20

package com.caravpicker.core.ui

import com.caravpicker.core.domain.Product
import kotlin.math.roundToInt

/**
 * What a shopper narrowed a parts list down to, and the order to show it in. [choices] holds the
 * picked options of each [ChoiceFacet] by key, [ranges] the narrowed [RangeFacet]s. The default
 * lets everything through.
 */
data class PartFilter(
    val query: String = "",
    val choices: Map<String, Set<String>> = emptyMap(),
    val ranges: Map<String, ClosedFloatingPointRange<Double>> = emptyMap(),
    val sort: PartSort = PartSort.PriceLow,
) {
    /** How many facets are narrowing the list. The search and the sort don't count. */
    val facetCount: Int get() = choices.count { it.value.isNotEmpty() } + ranges.size

    val isActive: Boolean get() = query.isNotBlank() || facetCount > 0

    /** Every word of the query has to appear in the name, so "skar 12" finds the Skar 12s. */
    fun matchesQuery(product: Product): Boolean =
        query.split(' ').filter { it.isNotBlank() }.all { product.name.contains(it, ignoreCase = true) }

    fun matches(product: Product, facets: List<Facet>): Boolean = matchesQuery(product) && facets.all { passes(it, product) }

    fun passes(facet: Facet, product: Product): Boolean = when (facet) {
        is ChoiceFacet -> {
            val picked = choices[facet.key]
            if (picked.isNullOrEmpty()) {
                true
            } else {
                val values = facet.values(product)
                if (facet.matchAll) values.containsAll(picked) else values.any { it in picked }
            }
        }
        is RangeFacet -> {
            val range = ranges[facet.key]
            range == null || facet.value(product)?.let { it >= range.start - EPSILON && it <= range.endInclusive + EPSILON } == true
        }
    }

    fun toggled(facet: ChoiceFacet, option: String): PartFilter {
        val picked = choices[facet.key].orEmpty()
        val next = if (option in picked) picked - option else picked + option
        return copy(choices = if (next.isEmpty()) choices - facet.key else choices + (facet.key to next))
    }

    /** A null range, or one that covers every part, takes the facet off. */
    fun withRange(facet: RangeFacet, range: ClosedFloatingPointRange<Double>?): PartFilter =
        copy(ranges = if (range == null) ranges - facet.key else ranges + (facet.key to range))

    fun cleared(): PartFilter = copy(choices = emptyMap(), ranges = emptyMap())

    private companion object {
        const val EPSILON = 1e-6
    }
}

enum class PartSort { PriceLow, PriceHigh, TopRated, MostReviewed, Name }

/**
 * Prices compare per pair, so a tweeter sold singly doesn't look half price. Stars compare as
 * shown, to one decimal, so 4.98 from 63 reviews ranks above 5.0 from 6. Parts with no store
 * rating go after the rated ones, cheapest first.
 */
fun List<Product>.sortedFor(sort: PartSort): List<Product> = when (sort) {
    PartSort.PriceLow -> sortedBy { it.pairPriceCents }
    PartSort.PriceHigh -> sortedByDescending { it.pairPriceCents }
    PartSort.TopRated -> sortedWith(
        compareByDescending<Product> { product -> product.rating?.let { (it.stars * 10).roundToInt() } ?: 0 }
            .thenByDescending { it.rating?.count ?: 0 }
            .thenBy { it.pairPriceCents },
    )
    PartSort.MostReviewed -> sortedWith(compareByDescending<Product> { it.rating?.count ?: 0 }.thenBy { it.pairPriceCents })
    PartSort.Name -> sortedBy { it.name.lowercase() }
}

/** What the filter sheet shows for one facet. */
sealed interface FacetState {
    val facet: Facet
}

/** [count] is how many parts the option would show, given everything else that's picked. */
data class ChoiceOption(val value: String, val count: Int, val selected: Boolean)

data class ChoiceState(override val facet: ChoiceFacet, val options: List<ChoiceOption>) : FacetState

data class RangeState(
    override val facet: RangeFacet,
    val bounds: ClosedFloatingPointRange<Double>,
    val selected: ClosedFloatingPointRange<Double>,
) : FacetState

/**
 * The facets worth showing for [products]: choices with two or more options, and ranges whose
 * parts differ. Each option's count uses every other facet and the search, the way a shop's
 * filters do, so picking it never leads to an empty list unless its count says 0.
 */
fun facetStates(products: List<Product>, facets: List<Facet>, filter: PartFilter): List<FacetState> {
    val searched = products.filter(filter::matchesQuery)
    // passes[i][f]: product i gets past facet f. A product counts for facet f when it passes all the others.
    val passes = searched.map { product -> BooleanArray(facets.size) { filter.passes(facets[it], product) } }
    return facets.mapIndexedNotNull { index, facet ->
        val others = searched.filterIndexed { i, _ -> passes[i].withIndex().all { (f, ok) -> ok || f == index } }
        when (facet) {
            is ChoiceFacet -> choiceState(facet, products, others, filter)
            is RangeFacet -> rangeState(facet, products, filter)
        }
    }
}

private fun choiceState(facet: ChoiceFacet, all: List<Product>, others: List<Product>, filter: PartFilter): ChoiceState? {
    val order = mutableMapOf<String, Double>()
    for (product in all) {
        for (value in facet.values(product)) order[value] = minOf(order[value] ?: Double.MAX_VALUE, facet.order(product))
    }
    if (order.size < 2) return null
    val counts = others.flatMap(facet.values).groupingBy { it }.eachCount()
    val picked = filter.choices[facet.key].orEmpty()
    val options = order.keys
        .sortedWith(compareBy<String> { order.getValue(it) }.thenBy(NaturalOrder) { it })
        .map { ChoiceOption(it, counts[it] ?: 0, it in picked) }
    return ChoiceState(facet, options)
}

private fun rangeState(facet: RangeFacet, all: List<Product>, filter: PartFilter): RangeState? {
    val values = all.mapNotNull(facet.value)
    val low = values.minOrNull() ?: return null
    val high = values.maxOrNull() ?: return null
    if (high - low < facet.step) return null
    val bounds = low..high
    return RangeState(facet, bounds, filter.ranges[facet.key] ?: bounds)
}

/** Sorts "8\"" before "10\"" and "2 pairs" before "12 pairs" by reading leading numbers as numbers. */
private object NaturalOrder : Comparator<String> {
    private val number = Regex("""^\d+(?:\.\d+)?""")

    override fun compare(a: String, b: String): Int {
        val x = number.find(a)?.value?.toDouble()
        val y = number.find(b)?.value?.toDouble()
        return if (x != null && y != null && x != y) x.compareTo(y) else a.compareTo(b, ignoreCase = true)
    }
}

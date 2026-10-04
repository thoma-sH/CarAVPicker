package com.caravpicker.tools.importer

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.WiringKitSpecs

/** How many parts of each kind the catalog aims for. */
val TARGETS = mapOf(
    PartCategory.HeadUnit to 30,
    PartCategory.Speaker to 100,
    PartCategory.Subwoofer to 70,
    PartCategory.Amplifier to 55,
    PartCategory.Enclosure to 30,
    PartCategory.WiringKit to 15,
    PartCategory.Electrical to 6,
)

/**
 * Picks the catalog from everything the stores offered: the [keep] parts first, then an even
 * share for each brand, spread across that brand's sizes and prices.
 */
fun select(parts: List<Product>, keep: Set<String>): List<Product> =
    parts.groupBy { it.category }
        .flatMap { (category, inCategory) -> pick(inCategory, TARGETS.getValue(category), keep) }
        .sortedWith(compareBy({ it.category }, { it.id }))

private fun pick(parts: List<Product>, target: Int, keep: Set<String>): List<Product> {
    val (kept, rest) = parts.partition { it.id in keep }
    val brands = rest.groupBy { it.brand }.values.map { brand -> brand.sortedWith(compareBy({ it.spreadKey() }, { it.priceCents })) }
    val shares = fairShares(brands.map { it.size }, (target - kept.size).coerceAtLeast(0))
    return kept + brands.zip(shares).flatMap { (brand, share) -> brand.evenlySpaced(share) }
}

/** Splits [total] across lists of the given [sizes] as evenly as each list's size allows. */
internal fun fairShares(sizes: List<Int>, total: Int): List<Int> {
    val shares = MutableList(sizes.size) { 0 }
    var left = total
    val smallestFirst = sizes.indices.sortedBy { sizes[it] }
    smallestFirst.forEachIndexed { done, index ->
        shares[index] = minOf(sizes[index], left / (sizes.size - done))
        left -= shares[index]
    }
    return shares
}

/** [count] items spread evenly through the list, so a sorted list gives a mix of sizes and prices. */
internal fun <T> List<T>.evenlySpaced(count: Int): List<T> =
    if (count >= size) this else List(count) { this[(2 * it + 1) * size / (2 * count)] }

/** Orders a brand's parts so even spacing covers every size: subs by size, amps by channels then power. */
private fun Product.spreadKey(): Double = when (val specs = specs) {
    is SubwooferSpecs -> specs.sizeInches.toDouble()
    is SpeakerSpecs -> specs.size.ordinal * 10.0 + specs.kind.ordinal
    is AmplifierSpecs -> specs.channels * 100_000.0 + specs.ratings.maxOf { it.rmsWatts }
    is EnclosureSpecs -> specs.subSizeInches * 10.0 + specs.subCount
    is HeadUnitSpecs -> specs.dinSize.ordinal.toDouble()
    is WiringKitSpecs -> specs.powerGauge.toDouble()
    is Big3KitSpecs -> specs.gauge.toDouble()
}

package com.caravpicker.core.domain

/** The middle half of the prices, in cents: what most of these parts cost. Null when empty. */
fun typicalPrice(products: List<Product>): IntRange? {
    val prices = products.map { it.priceCents }.sorted()
    if (prices.isEmpty()) return null
    return prices[prices.size / 4]..prices[prices.size * 3 / 4]
}

/** A rough range for the whole build, adding up the typical price of each step's parts. */
fun typicalCost(build: Build, catalog: Catalog): IntRange {
    var low = 0
    var high = 0
    build.steps.forEach { step ->
        val range = typicalPrice(catalog.products.filter { it.category == step.category && suitsPlan(step, it.specs, build) })
        if (range != null) {
            low += range.first * build.quantityOf(step)
            high += range.last * build.quantityOf(step)
        }
    }
    return low..high
}

private fun suitsPlan(step: BuildStep, specs: PartSpecs, build: Build): Boolean = when (step) {
    BuildStep.Speakers -> build.speakerKind == null || (specs as? SpeakerSpecs)?.kind == build.speakerKind
    BuildStep.SubAmp -> (specs as? AmplifierSpecs)?.channels == 1
    BuildStep.SpeakerAmp -> ((specs as? AmplifierSpecs)?.channels ?: 0) >= build.speakerPairs * 2
    else -> true
}

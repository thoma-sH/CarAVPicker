package com.caravpicker.tools.importer

import com.caravpicker.core.domain.Catalog
import com.caravpicker.core.domain.Product
import com.caravpicker.tools.importer.sources.CtSoundsSource
import com.caravpicker.tools.importer.sources.Down4SoundSource
import com.caravpicker.tools.importer.sources.Ds18Source
import com.caravpicker.tools.importer.sources.PioneerSource
import com.caravpicker.tools.importer.sources.SkarSource
import com.caravpicker.tools.importer.sources.SundownSource
import com.caravpicker.tools.importer.sources.WorldWideStereoSource
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

// Rebuilds the app's parts catalog from the stores. Run from the repo root:
//   ./gradlew :tools:importer:run

private val CATALOG_FILE = File("core/data/src/main/assets/catalog.json")
private val CURATED_FILE = File("tools/importer/curated.json")
private val CACHE_DIR = File("tools/importer/build/importer-cache")

private val catalogJson = Json { prettyPrint = true }

@Serializable
private class Curated(
    /** Parts the app listed before the importer. They stay while a store still sells them. */
    val keepIds: Set<String>,
    /** Importer id → the id that part already had, so those ids don't change. */
    val renamedIds: Map<String, String>,
    /** Parts no store feed supplies, entered by hand. */
    val products: List<Product>,
)

fun main() {
    val curated = storeJson.decodeFromString<Curated>(CURATED_FILE.readText())
    val http = Http(CACHE_DIR)
    val sources = listOf(
        SkarSource(), SundownSource(), Ds18Source(), PioneerSource(), CtSoundsSource(), Down4SoundSource(),
        WorldWideStereoSource(),
    )
    val results = sources.map { source ->
        println("Reading ${source.name}...")
        source.load(http)
    }

    val offered = (results.flatMap { it.products } + curated.products)
        .map { part -> curated.renamedIds[part.id]?.let { part.copy(id = it) } ?: part }
        .groupBy { it.id }
        .map { (_, colors) -> colors.minBy { it.priceCents } } // colors of one model share an id
    val rejected = offered.mapNotNull { part -> problemWith(part)?.let { part to it } }.toMap()
    // Hand-entered parts are always in; the stores fill the rest.
    val keep = curated.keepIds + curated.products.map { it.id }
    val catalog = select(offered - rejected.keys, keep)

    CATALOG_FILE.writeText(catalogJson.encodeToString(Catalog(LocalDate.now().toString(), catalog)) + "\n")
    printReport(results, rejected, catalog, keep, http.requestCount)
}

private fun printReport(
    results: List<SourceResult>,
    rejected: Map<Product, String>,
    catalog: List<Product>,
    keepIds: Set<String>,
    requestCount: Int,
) {
    println()
    for (result in results) {
        println("${result.source}: ${result.products.size} parts read, ${result.skipped.size} left out")
        result.skipped.groupBy { it.reason }.entries.sortedByDescending { it.value.size }.forEach { (reason, skips) ->
            val examples = skips.take(3).joinToString { it.item } + if (skips.size > 3) ", ..." else ""
            println("    ${skips.size} x $reason ($examples)")
        }
    }
    if (rejected.isNotEmpty()) {
        println("Failed the final checks:")
        rejected.forEach { (part, problem) -> println("    ${part.id}: $problem") }
    }
    println()
    println("Catalog: ${catalog.size} parts")
    catalog.groupBy { it.category }.forEach { (category, parts) ->
        val brands = parts.groupingBy { it.brand }.eachCount().entries.joinToString { "${it.key} ${it.value}" }
        println("    $category ${parts.size} ($brands)")
    }
    val gone = keepIds - catalog.map { it.id }.toSet()
    if (gone.isNotEmpty()) println("Earlier parts no longer offered: ${gone.joinToString()}")
    println("Fetched $requestCount pages. Pages fetched earlier today came from the cache.")
}

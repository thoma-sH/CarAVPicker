package com.caravpicker.tools.importer

import com.caravpicker.core.domain.Catalog
import com.caravpicker.core.domain.Offer
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.Store
import com.caravpicker.core.domain.pricedPerDriver
import com.caravpicker.tools.importer.sources.AmericanBassSource
import com.caravpicker.tools.importer.sources.BassheadSupplySource
import com.caravpicker.tools.importer.sources.CtSoundsSource
import com.caravpicker.tools.importer.sources.Down4SoundSource
import com.caravpicker.tools.importer.sources.Ds18Source
import com.caravpicker.tools.importer.sources.GatelySource
import com.caravpicker.tools.importer.sources.MassiveAudioSource
import com.caravpicker.tools.importer.sources.OnlineCarStereoSource
import com.caravpicker.tools.importer.sources.PioneerSource
import com.caravpicker.tools.importer.sources.ProlineXSource
import com.caravpicker.tools.importer.sources.PrvAudioSource
import com.caravpicker.tools.importer.sources.SkarSource
import com.caravpicker.tools.importer.sources.SoundSkinsSource
import com.caravpicker.tools.importer.sources.SundownSource
import com.caravpicker.tools.importer.sources.TruSpecSource
import com.caravpicker.tools.importer.sources.WorldWideStereoSource
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.URI
import java.time.LocalDate

// Rebuilds the app's parts catalog from the stores. Run from the repo root:
//   ./gradlew :tools:importer:run

private val CATALOG_FILE = File("core/data/src/main/assets/catalog.json")
private val CURATED_FILE = File("tools/importer/curated.json")
private val CACHE_DIR = File("tools/importer/build/importer-cache")

private val catalogJson = Json { prettyPrint = true }

// These stores show Judge.me reviews on the product page but not in their feeds.
private val JUDGE_ME_HOSTS = setOf("sundownaudio.com", "ds18.com", "www.ctsounds.com")

@Serializable
private class Curated(
    /** Parts the app listed before the importer. The report names any that a store stopped selling. */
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
        WorldWideStereoSource(), MassiveAudioSource(), GatelySource(), BassheadSupplySource(), ProlineXSource(),
        SoundSkinsSource(), TruSpecSource(), OnlineCarStereoSource(), AmericanBassSource(), PrvAudioSource(),
    )
    val results = sources.map { source ->
        println("Reading ${source.name}...")
        source.load(http)
    }

    val listings = (results.flatMap { it.products } + curated.products.map(::withCartIdFromUrl))
        .map { part -> curated.renamedIds[part.id]?.let { part.copy(id = it) } ?: part }
    val rejected = listings.mapNotNull { part -> problemWith(part)?.let { part to it } }.toMap()
    val keep = curated.keepIds + curated.products.map { it.id }
    // Only parts that made the catalog get their review page read, which keeps the run short.
    val catalog = select(withOtherStores(listings - rejected.keys)).map { withJudgeMeRating(it, http) }

    CATALOG_FILE.writeText(catalogJson.encodeToString(Catalog(LocalDate.now().toString(), catalog)) + "\n")
    printReport(results, rejected, catalog, keep, http.requestCount)
}

/**
 * Listings with the same id are one part. Colors of a model share an id, and so do a speaker's
 * single and pair listings and the same part at two stores. The cheapest way to buy a pair
 * becomes the part, and the cheapest listing at each other store goes in its price table.
 */
private fun withOtherStores(listings: List<Product>): List<Product> {
    val parts = mutableListOf<Product>()
    for (sameId in listings.groupBy { it.id }.values) {
        val sorted = sameId.sortedBy { it.pairPriceCents }
        val cheapest = sorted.first()
        val offers = mutableListOf<Offer>()
        val storesSeen = mutableSetOf(cheapest.store)
        for (other in sorted.drop(1)) {
            // A store selling singles can't share a price table with one selling pairs.
            if (other.store in storesSeen || other.specs.pricedPerDriver != cheapest.specs.pricedPerDriver) continue
            storesSeen.add(other.store)
            offers.add(Offer(other.sourceUrl, other.priceCents, other.rating, other.cartId, other.cartOptions))
        }
        parts.add(cheapest.copy(offers = offers))
    }
    return parts
}

/** Abt and Online Car Stereo put the number their cart takes right in the page address. */
private fun withCartIdFromUrl(part: Product): Product {
    val id = when (part.store) {
        Store.Abt -> Regex("""/p/(\d+)\.html""").find(part.sourceUrl)
        Store.OnlineCarStereo -> Regex("""/p_(\d+)_""").find(part.sourceUrl)
        else -> null
    }
    return if (id == null) part else part.copy(cartId = id.groupValues[1])
}

private fun withJudgeMeRating(part: Product, http: Http): Product {
    if (part.rating != null || URI(part.sourceUrl).host !in JUDGE_ME_HOSTS) return part
    val page = try {
        http.get(part.sourceUrl)
    } catch (e: SkipException) {
        return part
    } catch (e: IOException) {
        // A store dropping the connection costs the part its rating, not the whole run.
        println("    no rating for ${part.id}: ${e.message}")
        return part
    }
    return part.copy(rating = judgeMeRating(page))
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
    println("Catalog: ${catalog.size} parts, ${catalog.count { it.rating != null }} with store ratings")
    println("    ${catalog.count { it.offers.isNotEmpty() }} parts sold at more than one store")
    catalog.groupBy { it.category }.forEach { (category, parts) ->
        val brands = parts.groupingBy { it.brand }.eachCount().entries.joinToString { "${it.key} ${it.value}" }
        println("    $category ${parts.size} ($brands)")
    }
    catalog.groupBy { URI(it.sourceUrl).host }.forEach { (host, parts) ->
        val inCart = parts.count { part -> part.store?.addToCartUrl(part) != null }
        println("    $host: ${parts.count { it.rating != null }} of ${parts.size} rated, $inCart with add-to-cart links")
    }
    val gone = keepIds - catalog.map { it.id }.toSet()
    if (gone.isNotEmpty()) println("Earlier parts no longer offered: ${gone.joinToString()}")
    println("Fetched $requestCount pages. Pages fetched earlier today came from the cache.")
}

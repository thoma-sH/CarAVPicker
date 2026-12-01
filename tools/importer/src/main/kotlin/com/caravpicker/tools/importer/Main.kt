package com.caravpicker.tools.importer

import com.caravpicker.core.domain.AlternatorSpecs
import com.caravpicker.core.domain.Catalog
import com.caravpicker.core.domain.Offer
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.Store
import com.caravpicker.core.domain.StoreRating
import com.caravpicker.core.domain.pricedPerDriver
import com.caravpicker.tools.importer.sources.AmericanBassSource
import com.caravpicker.tools.importer.sources.AudioControlSource
import com.caravpicker.tools.importer.sources.BassheadSupplySource
import com.caravpicker.tools.importer.sources.CtSoundsSource
import com.caravpicker.tools.importer.sources.DcPowerSource
import com.caravpicker.tools.importer.sources.DealerAmpSource
import com.caravpicker.tools.importer.sources.Down4SoundSignalSource
import com.caravpicker.tools.importer.sources.Down4SoundSource
import com.caravpicker.tools.importer.sources.Ds18Source
import com.caravpicker.tools.importer.sources.GatelySource
import com.caravpicker.tools.importer.sources.HeadUnitDealerSource
import com.caravpicker.tools.importer.sources.KnuKonceptzPartsSource
import com.caravpicker.tools.importer.sources.KnuKonceptzSource
import com.caravpicker.tools.importer.sources.MassiveAudioSource
import com.caravpicker.tools.importer.sources.MechmanSource
import com.caravpicker.tools.importer.sources.ModelIn
import com.caravpicker.tools.importer.sources.NvxSource
import com.caravpicker.tools.importer.sources.OnlineCarStereoSource
import com.caravpicker.tools.importer.sources.PioneerSource
import com.caravpicker.tools.importer.sources.ProlineXSource
import com.caravpicker.tools.importer.sources.PrvAudioSource
import com.caravpicker.tools.importer.sources.SignalSource
import com.caravpicker.tools.importer.sources.SkarSource
import com.caravpicker.tools.importer.sources.SkyHighPowerSource
import com.caravpicker.tools.importer.sources.SkyHighSource
import com.caravpicker.tools.importer.sources.SoundSkinsSource
import com.caravpicker.tools.importer.sources.SundownSource
import com.caravpicker.tools.importer.sources.TitleDealerSource
import com.caravpicker.tools.importer.sources.TruSpecSource
import com.caravpicker.tools.importer.sources.WorldWideStereoSource
import com.caravpicker.tools.importer.sources.XsPowerSource
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.URI
import java.time.LocalDate

// Rebuilds the app's parts catalog from the stores. Run from the repo root:
//   ./gradlew :tools:importer:run

private val CATALOG_FILE = File("core/data/src/main/assets/catalog.json")
private val CURATED_FILE = File("tools/importer/curated.json")
private val TIERS_FILE = File("tools/importer/tiers.json")
private val CACHE_DIR = File("tools/importer/build/importer-cache")
private val TRY_OUT_FILE = File("tools/importer/build/try-out.json")
private val VEHICLES_FILE = File("core/data/src/main/assets/vehicles.json")

private val catalogJson = Json { prettyPrint = true }

// These stores show Judge.me reviews on the product page but not in their feeds.
private val JUDGE_ME_HOSTS = setOf("sundownaudio.com", "ds18.com", "www.ctsounds.com")

// On 2026-11-30 all three stores answered review pages with "busy" for minutes at a time, so the
// run keeps each part's rating from the last catalog instead. Set to true to read the pages again.
private const val READ_REVIEW_PAGES = false

@Serializable
private class Curated(
    /** Parts the app listed before the importer. The report names any that a store stopped selling. */
    val keepIds: Set<String>,
    /** Importer id → the id that part already had, so those ids don't change. */
    val renamedIds: Map<String, String>,
    /** Parts no store feed supplies, entered by hand. */
    val products: List<Product>,
)

/** A car in the app's vehicles file, with the other names stores use for its make and model. */
@Serializable
private class ListedCar(
    val make: String,
    val model: String,
    val aliases: List<String> = emptyList(),
    val aliasMakes: List<String> = emptyList(),
)

fun main(args: Array<String>) {
    val curated = storeJson.decodeFromString<Curated>(CURATED_FILE.readText())
    val tiers = storeJson.decodeFromString<List<TierRule>>(TIERS_FILE.readText())
    val http = Http(CACHE_DIR)
    val sources = listOf(
        SkarSource(), SundownSource(), Ds18Source(), PioneerSource(), CtSoundsSource(), Down4SoundSource(),
        WorldWideStereoSource(), MassiveAudioSource(), GatelySource(), BassheadSupplySource(), ProlineXSource(),
        SoundSkinsSource(), TruSpecSource(), OnlineCarStereoSource(), AmericanBassSource(), PrvAudioSource(),
        HeadUnitDealerSource("Car Toys", "https://www.cartoys.com"),
        HeadUnitDealerSource("Pro Audio Center", "https://proaudiocenter.com"),
        SkyHighSource(), KnuKonceptzSource(), KnuKonceptzPartsSource(), SkyHighPowerSource(), DcPowerSource(), MechmanSource(),
        XsPowerSource(),
        AudioControlSource(), SignalSource("AudioControl", "https://www.audiocontrol.com", brand = "AudioControl"),
        NvxSource(), SignalSource("NVX", "https://nvx.com", brand = "NVX"),
        SignalSource("DS18", "https://ds18.com", brand = "DS18", modelIn = ModelIn.Vendor),
        SignalSource("Stetsom", "https://stetsomusa.com", brand = "Stetsom"),
        SignalSource("Taramps", "https://www.tarampsusa.com", brand = "Taramps"),
        SignalSource("Scosche", "https://www.scosche.com", brand = "Scosche", modelIn = ModelIn.Sku),
        SignalSource("Massive Audio", "https://www.massiveaudio.com", brand = "Massive Audio"),
        SignalSource("CT Sounds", "https://www.ctsounds.com", brand = "CT Sounds"),
        SignalSource("Car Toys", "https://www.cartoys.com"), DealerAmpSource(),
        SignalSource("Pro Audio Center", "https://proaudiocenter.com"), TitleDealerSource(), Down4SoundSignalSource(),
    )
    // With names on the command line, only those stores are read, and the parts go to a file in
    // the build folder instead of the catalog: ./gradlew :tools:importer:run --args="Mechman".
    val tryOut = args.isNotEmpty()
    val results = sources.filter { source -> !tryOut || args.any { source.name.contains(it, ignoreCase = true) } }.map { source ->
        println("Reading ${source.name}...")
        // A store that keeps refusing the importer (HTTP 403 or 429) is left out of this run
        // instead of stopping it. The report names the store so it can be read again another day.
        try {
            source.load(http)
        } catch (e: IllegalStateException) {
            println("    ${source.name} left out: ${e.message}")
            SourceResult(source.name).apply { skip("the whole store", e.message.orEmpty()) }
        }
    }

    // A store that refused this run keeps the parts it had in the last catalog, at their last
    // prices, so one bad day doesn't empty its shelf. The next run reads them fresh again.
    val last = lastCatalog()
    val keptFromLast = if (tryOut || last == null) {
        emptyList()
    } else {
        last.products.filter { URI(it.sourceUrl).host in http.refusedHosts }
    }
    for (host in http.refusedHosts) {
        println("$host refused this run: ${keptFromLast.count { URI(it.sourceUrl).host == host }} parts kept from the last catalog")
    }

    val listings = (results.flatMap { it.products } + keptFromLast + curated.products.map(::withCartIdFromUrl))
        .map { part -> curated.renamedIds[part.id]?.let { part.copy(id = it) } ?: part }
    val cars = listedCars()
    val rejected = listings.mapNotNull { part -> (problemWith(part) ?: carProblem(part, cars))?.let { part to it } }.toMap()
    val keep = curated.keepIds + curated.products.map { it.id }
    val lastRatings = lastRatings(last)
    // Stores whose review pages stayed busy. Their other parts don't ask again.
    val busyHosts = mutableSetOf<String>()
    // Only parts that made the catalog get their review page read, which keeps the run short.
    val catalog = select(withOtherStores(listings - rejected.keys))
        .map { withJudgeMeRating(it, http, lastRatings, busyHosts) }
        .map { it.copy(tier = tierOf(it, tiers)) }

    val file = if (tryOut) TRY_OUT_FILE else CATALOG_FILE
    file.writeText(catalogJson.encodeToString(Catalog(LocalDate.now().toString(), catalog)) + "\n")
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

/** Every "make model" the app's vehicle picker can lead to, in lowercase. Empty when the file isn't there. */
private fun listedCars(): Set<String> {
    val names = mutableSetOf<String>()
    if (!VEHICLES_FILE.exists()) return names
    for (car in storeJson.decodeFromString<List<ListedCar>>(VEHICLES_FILE.readText())) {
        for (make in listOf(car.make) + car.aliasMakes) {
            for (model in listOf(car.model) + car.aliases) names.add("$make $model".lowercase())
        }
    }
    return names
}

/**
 * The app shows alternators only for the car a shopper picks, so one that fits none of the
 * cars in the vehicles file could never be shown. It's left out until the file has one of its cars.
 */
private fun carProblem(part: Product, cars: Set<String>): String? {
    val specs = part.specs as? AlternatorSpecs ?: return null
    if (cars.isEmpty() || specs.fits.any { "${it.make} ${it.model}".lowercase() in cars }) return null
    return "fits no car in the app's vehicles file"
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

/**
 * Reads the part's Judge.me rating from its page. When the page can't be read today, the part
 * keeps the rating it had in the last catalog, from [lastRatings].
 */
private fun withJudgeMeRating(part: Product, http: Http, lastRatings: Map<String, StoreRating>, busyHosts: MutableSet<String>): Product {
    val host = URI(part.sourceUrl).host
    if (part.rating != null || host !in JUDGE_ME_HOSTS) return part
    if (!READ_REVIEW_PAGES || host in busyHosts) return part.copy(rating = lastRatings[part.id])
    val page = try {
        http.get(part.sourceUrl)
    } catch (e: SkipException) {
        return part
    } catch (e: IOException) {
        // A store dropping the connection costs the part its new rating, not the whole run.
        println("    no rating for ${part.id}: ${e.message}")
        return part.copy(rating = lastRatings[part.id])
    } catch (e: IllegalStateException) {
        // A store still busy after every pause would cost minutes per part, so it isn't asked again.
        println("    $host stayed busy, so its parts keep their ratings from the last catalog")
        busyHosts.add(host)
        return part.copy(rating = lastRatings[part.id])
    }
    return part.copy(rating = judgeMeRating(page))
}

/** The catalog this run replaces, or null when there isn't one or it can't be read. */
private fun lastCatalog(): Catalog? {
    if (!CATALOG_FILE.exists()) return null
    return try {
        storeJson.decodeFromString<Catalog>(CATALOG_FILE.readText())
    } catch (e: SerializationException) {
        println("The last catalog couldn't be read, so nothing carries over from it: ${e.message}")
        null
    }
}

/** Each part's store rating in the last catalog, by part id. */
private fun lastRatings(last: Catalog?): Map<String, StoreRating> {
    val ratings = mutableMapOf<String, StoreRating>()
    if (last == null) return ratings
    for (part in last.products) {
        part.rating?.let { ratings[part.id] = it }
    }
    return ratings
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

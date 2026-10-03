package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.WiringKitSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.ampClass
import com.caravpicker.tools.importer.ampClassInModel
import com.caravpicker.tools.importer.ampRatings
import com.caravpicker.tools.importer.amps
import com.caravpicker.tools.importer.cableFeet
import com.caravpicker.tools.importer.cents
import com.caravpicker.tools.importer.channelCount
import com.caravpicker.tools.importer.fuseRatings
import com.caravpicker.tools.importer.gauge
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.ratingsInText
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.storeJson
import com.caravpicker.tools.importer.wireMaterial
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jsoup.Jsoup
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * Down4Sound's shop lists its own amps, Big 3 kits and wiring kits. Each color is its own page,
 * so the importer opens one page per model, trying the next color when one is sold out.
 */
class Down4SoundSource : Source {
    override val name = "Down4Sound"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (colors in productUrls(http).groupBy(::modelKey).values) {
            result.add(colors.first().removePrefix("$SITE/").trim('/')) {
                val listing = colors.asSequence().take(COLORS_TRIED).map { listingAt(http, it) }.firstOrNull { it.inStock }
                    ?: skip("out of stock")
                product(listing)
            }
        }
        return result
    }

    private fun productUrls(http: Http): List<String> {
        val sitemaps = Regex("""<loc>([^<]*type=products[^<]*)</loc>""").findAll(http.get("$SITE/xmlsitemap.php"))
            .map { it.groupValues[1].replace("&amp;", "&") }
        return sitemaps.flatMap { Regex("""<loc>([^<]+)</loc>""").findAll(http.get(it)).map { match -> match.groupValues[1] } }
            .filter { url ->
                val slug = url.removePrefix("$SITE/").lowercase()
                slug.startsWith("down4sound-") && WANTED.any { it in slug } && UNWANTED.none { it in slug }
            }
            .distinct()
            .toList()
    }

    private fun listingAt(http: Http, url: String): Listing {
        val ld = Jsoup.parse(http.get(url)).select("script[type=application/ld+json]").asSequence()
            .mapNotNull { runCatching { storeJson.parseToJsonElement(it.data()) }.getOrNull() as? JsonObject }
            .firstOrNull { (it["@type"] as? JsonPrimitive)?.content == "Product" && "offers" in it }
            ?: skip("no product data on the page")
        val product = runCatching { storeJson.decodeFromJsonElement(LdProduct.serializer(), ld) }
            .getOrElse { skip("unreadable product data") }
        val offer = product.offers ?: skip("no price")
        val image = when (val image = product.image) {
            is JsonArray -> (image.firstOrNull() as? JsonPrimitive)?.content
            is JsonPrimitive -> image.content
            else -> null
        }
        return Listing(
            url = url,
            name = product.name,
            code = modelCode(product.mpn ?: product.sku ?: skip("no part number")),
            text = plainText(product.description),
            priceCents = cents(offer.price?.content?.toDoubleOrNull() ?: skip("no price")),
            inStock = offer.availability.orEmpty().endsWith("InStock"),
            imageUrl = image?.replace(Regex("/stencil/[^/]+/"), "/stencil/600x600/"),
        )
    }

    private fun product(listing: Listing): Product {
        val specs: PartSpecs = when {
            "BIG 3" in listing.name.uppercase() -> big3Kit(listing)
            "KIT" in listing.name.uppercase() -> wiringKit(listing)
            else -> amplifier(listing)
        }
        return Product(
            id = productId("down4sound", listing.code),
            brand = name,
            model = listing.code,
            priceCents = listing.priceCents,
            sourceUrl = listing.url,
            imageUrl = listing.imageUrl,
            specs = specs,
        )
    }

    private fun amplifier(listing: Listing): AmplifierSpecs {
        val found = ratingsInText(listing.text)
        val channels = channelCount(listing.name) ?: found.mapNotNull { it.channels }.distinct().singleOrNull()
            ?: 1.takeIf { Regex("""\bmonoblock\b""", IGNORE_CASE).containsMatchIn(listing.text) }
            ?: skip("no channel count")
        val ratings = ampRatings(found, channels) ?: skip("two different ratings for one load")
        return AmplifierSpecs(
            channels = channels,
            ampClass = ampClass("${listing.name} ${listing.text}") ?: ampClassInModel(listing.code) ?: skip("class not stated"),
            ratings = ratings.ifEmpty { skip("no RMS ratings") },
            fuseAmps = Regex("""fuse rating:?\s*([^.]{0,40})""", IGNORE_CASE).find(listing.text)?.let { amps(it.groupValues[1]) },
        )
    }

    private fun big3Kit(listing: Listing) = Big3KitSpecs(
        gauge = gauge(listing.name) ?: gauge(listing.text) ?: skip("no wire gauge"),
        material = wireMaterial(listing.name) ?: skip("wire material not stated"),
        powerCableFeet = cableFeet(listing.text, "power") ?: skip("no power cable length"),
        groundCableFeet = cableFeet(listing.text, "ground") ?: skip("no ground cable length"),
    )

    private fun wiringKit(listing: Listing): WiringKitSpecs {
        val fuses = fuseRatings(listing.text)
        return WiringKitSpecs(
            powerGauge = gauge(listing.name) ?: gauge(listing.text) ?: skip("no wire gauge"),
            material = wireMaterial(listing.name) ?: skip("wire material not stated"),
            fuseAmps = fuses.singleOrNull() ?: skip(if (fuses.isEmpty()) "no fuse rating" else "names two different fuses"),
            powerLengthFeet = cableFeet(listing.text, "power"),
        )
    }

    private class Listing(
        val url: String,
        val name: String,
        val code: String,
        val text: String,
        val priceCents: Int,
        val inStock: Boolean,
        val imageUrl: String?,
    )

    private companion object {
        const val SITE = "https://www.down4soundshop.com"
        const val COLORS_TRIED = 3
        val WANTED = listOf("amplifier", "big-3", "install-kit")
        val UNWANTED = listOf("pigtail", "fan", "tuning", "used", "bass-max")
        val COLOR_WORDS = setOf(
            "black", "white", "silver", "gloss", "blue", "green", "red", "orange", "purple", "teal", "gray", "grey",
            "camo", "pink", "titanium", "mexican", "lime", "clear", "elite", "dip", "power", "ground",
        )

        /** The page address without its color words, so all colors of one model group together. */
        fun modelKey(url: String): String = url.lowercase().split('-', '/').filterNot { it in COLOR_WORDS }.joinToString("-")

        /** "JP23V2-BKG" → "JP23V2", "D4S-BIG3OFC-RDBK" → "BIG3OFC": the color code comes off. */
        fun modelCode(partNumber: String): String =
            partNumber.trim('-', ' ').removePrefix("D4S-").replace(Regex("-[A-Z]{1,5}$"), "")
    }
}

@Serializable
private class LdProduct(
    val name: String = "",
    val sku: String? = null,
    val mpn: String? = null,
    val description: String = "",
    val image: JsonElement? = null,
    val offers: LdOffer? = null,
)

@Serializable
private class LdOffer(val price: JsonPrimitive? = null, val availability: String? = null)

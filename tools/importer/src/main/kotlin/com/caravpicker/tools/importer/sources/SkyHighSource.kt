package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.WireMaterial
import com.caravpicker.core.domain.WireSpecs
import com.caravpicker.core.domain.WireUse
import com.caravpicker.core.domain.WiringKitSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.cableFeet
import com.caravpicker.tools.importer.cents
import com.caravpicker.tools.importer.fuseRatings
import com.caravpicker.tools.importer.gauge
import com.caravpicker.tools.importer.imageOf
import com.caravpicker.tools.importer.ldRating
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.productData
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.requireOfc
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.text
import com.caravpicker.tools.importer.wireUse
import kotlinx.serialization.json.JsonObject
import org.jsoup.Jsoup
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * Sky High Car Audio sells its own OFC wire by the foot, plus OFC amp kits and Big 3 kits. It runs
 * on BigCommerce like Down4Sound, so each product page has schema.org product data. Every part
 * makes the shopper pick a color, so the parts link to their page instead of the cart.
 */
class SkyHighSource : Source {
    override val name = "Sky High Car Audio"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (url in productUrls(http)) {
            result.add(url.removePrefix("$SITE/").trim('/')) { part(http, url) }
        }
        return result
    }

    /** Sky High's own OFC parts. Its CCA wire, "E-Series" wire and other brands' wire are left out. */
    private fun productUrls(http: Http): List<String> {
        val sitemap = http.get("$SITE/xmlsitemap.php?type=products&page=1")
        return Regex("""<loc>([^<]+)</loc>""").findAll(sitemap).map { it.groupValues[1] }
            .filter { url ->
                val slug = url.removePrefix("$SITE/").lowercase()
                val byTheFoot = "by-the-foot" in slug || "-1ft-" in slug
                val kit = ("amp-kit" in slug || "big-3" in slug) && "dual" !in slug
                slug.startsWith("sky-high-car-audio-") && "ofc" in slug && "cca" !in slug && (byTheFoot || kit)
            }
            .distinct()
            .toList()
    }

    private fun part(http: Http, url: String): Product {
        val page = Jsoup.parse(http.get(url))
        val data = productData(page) ?: skip("no product data on the page")
        val offer = data["offers"] as? JsonObject ?: skip("no price")
        if (offer.text("availability")?.endsWith("InStock") != true) skip("out of stock")
        // Some names have no-break spaces: "1/0 OFC Amp Kit".
        val title = data.text("name").orEmpty().replace(' ', ' ')
        val text = plainText(data.text("description"))
        val model = title.removePrefix("Sky High Car Audio").replace(Regex("""\s*-?\s*(?:by the foot|1ft-\d+ft)\s*$""", IGNORE_CASE), "").trim()
        val specs: PartSpecs = when {
            "big 3" in title.lowercase() -> big3Kit(title, text)
            "kit" in title.lowercase() -> wiringKit(title, text)
            else -> wire(title)
        }
        return Product(
            id = productId("sky-high", model),
            brand = name,
            model = model,
            // A wire page that also sells longer lengths starts at its 1 ft price.
            priceCents = cents((offer.text("price") ?: offer.text("minPrice"))?.toDoubleOrNull() ?: skip("no price")),
            sourceUrl = url,
            imageUrl = imageOf(data)?.replace(Regex("/stencil/[^/]+/"), "/stencil/600x600/"),
            specs = specs,
            rating = ldRating(data["aggregateRating"] as? JsonObject),
        )
    }

    private fun wire(title: String): WireSpecs {
        requireOfc(title)
        val gauge = gauge(title) ?: skip("no wire gauge")
        return WireSpecs(
            gauge = gauge,
            // The power wire pages don't say so; anything 8 gauge or thicker is power and ground wire.
            use = wireUse(title) ?: if (gauge <= 8) WireUse.PowerGround else skip("wire use not stated"),
            tinned = "tinned" in title.lowercase(),
        )
    }

    /** "17 Feet of 1/0 Gauge OFC Power Wire ... ANL Fuse Holder with 400A Fuse". */
    private fun wiringKit(title: String, text: String): WiringKitSpecs {
        requireOfc(title)
        val fuses = fuseRatings(text)
        return WiringKitSpecs(
            powerGauge = gauge(title) ?: skip("no wire gauge"),
            material = WireMaterial.Ofc,
            fuseAmps = fuses.singleOrNull() ?: skip(if (fuses.isEmpty()) "no fuse rating" else "names two different fuses"),
            powerLengthFeet = cableFeet(text, "power"),
        )
    }

    private fun big3Kit(title: String, text: String): Big3KitSpecs {
        requireOfc(title)
        return Big3KitSpecs(
            gauge = gauge(title) ?: skip("no wire gauge"),
            material = WireMaterial.Ofc,
            powerCableFeet = cableFeet(text, "power") ?: skip("no power cable length"),
            groundCableFeet = cableFeet(text, "ground") ?: skip("no ground cable length"),
        )
    }

    private companion object {
        const val SITE = "https://skyhighcaraudio.com"
    }
}

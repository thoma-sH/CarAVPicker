package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.BatterySpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.cents
import com.caravpicker.tools.importer.imageOf
import com.caravpicker.tools.importer.ldRating
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.powerSpecs
import com.caravpicker.tools.importer.productData
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.text
import kotlinx.serialization.json.JsonObject
import org.jsoup.Jsoup

/**
 * Sky High Car Audio's power and install parts: Full Throttle AGM and Limitless Lithium car
 * batteries, plus fuses, fuse holders, distribution blocks and terminals from Sky High itself,
 * SMD (Steve Meade Designs) and SoundQubed. It reads the same sitemap as [SkyHighSource].
 */
class SkyHighPowerSource : Source {
    override val name = "Sky High Car Audio power parts"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (url in productUrls(http)) {
            result.add(url.removePrefix("$SITE/").trim('/')) { part(http, url) }
        }
        return result
    }

    private fun productUrls(http: Http): List<String> {
        val sitemap = http.get("$SITE/xmlsitemap.php?type=products&page=1")
        return Regex("""<loc>([^<]+)</loc>""").findAll(sitemap).map { it.groupValues[1] }
            .filter { url ->
                val slug = url.removePrefix("$SITE/").lowercase()
                val battery = BATTERIES.any { it in slug }
                val install = INSTALL_PARTS.any { it in slug }
                (battery || install) && LEFT_OUT.none { it in slug }
            }
            .distinct()
            .toList()
    }

    private fun part(http: Http, url: String): Product {
        val page = Jsoup.parse(http.get(url))
        val data = productData(page) ?: skip("no product data on the page")
        val offer = data["offers"] as? JsonObject ?: skip("no price")
        if (offer.text("availability")?.endsWith("InStock") != true) skip("out of stock")
        val brand = brandOf((data["brand"] as? JsonObject)?.text("name"))
        // Some names have no-break spaces or doubled spaces: "SMD -  6-Spot XL2 ANL Fuse Block".
        val title = data.text("name").orEmpty().replace(Regex("""[\s ]+"""), " ").trim()
        val options = page.select("select[name^=attribute] option").joinToString(" | ") { it.text() }
        val specs = powerSpecs(title, plainText(data.text("description")), options)
        val model = if (specs is BatterySpecs) batteryModel(title) else title.replace(BRAND_PREFIX, "").trim()
        // Most pages make the shopper pick a color, a size or a fuse rating first; those link to their page.
        val hasChoices = page.select("[name^=attribute]").isNotEmpty()
        return Product(
            id = productId(if (brand == "Sky High Car Audio") "sky-high" else brand, model),
            brand = brand,
            model = model,
            // A page that sells several pack sizes starts at its smallest one.
            priceCents = cents((offer.text("price") ?: offer.text("minPrice"))?.toDoubleOrNull() ?: skip("no price")),
            sourceUrl = url,
            imageUrl = imageOf(data)?.replace(Regex("/stencil/[^/]+/"), "/stencil/600x600/"),
            specs = specs,
            rating = ldRating(data["aggregateRating"] as? JsonObject),
            cartId = page.selectFirst("input[name=product_id]")?.attr("value")?.takeIf { it.isNotBlank() && !hasChoices },
        )
    }

    /** The store's long brand names shortened, and only the brands this source is meant to read. */
    private fun brandOf(name: String?): String = when (name) {
        "Sky High Car Audio", "SMD", "SoundQubed" -> name
        "Full Throttle Batteries" -> "Full Throttle"
        "Limitless Lithium Batteries and Chargers" -> "Limitless Lithium"
        else -> skip("brand ${name ?: "not stated"} isn't read here")
    }

    /**
     * "Full Throttle FT825-34 (Group 34) High Performance AGM Car Audio Battery" → "FT825-34" and
     * "Limitless Lithium NoLi Sodium 12Ah Battery" → "NoLi Sodium 12Ah": the name stops before the
     * group size or the marketing words.
     */
    private fun batteryModel(title: String): String =
        title.replace(BRAND_PREFIX, "").split(Regex("""\s+(?:\(|High\b|Battery\b)""")).first().trim()

    private companion object {
        const val SITE = "https://skyhighcaraudio.com"

        val BRAND_PREFIX = Regex("""^(?:Sky High Car Audio|SHCA|SMD|SoundQubed|Full Throttle|Limitless Lithium)\s*-?\s*""")

        // Full Throttle's FT car audio line and Limitless Lithium's car batteries. Full Throttle's
        // FTSX and FTSZ "starting series" are powersports batteries, so their slugs don't match.
        val BATTERIES = listOf("full-throttle-ft", "limitless-lithium-noli", "pro-56-audio-battery")
        val INSTALL_PARTS = listOf(
            "fuse", "distribution-block", "distro-block", "ground-block", "grounding-bar", "positive-block",
            "ring-terminal", "ferrule", "heat-shrink", "battery-terminal", "battery-clamps", "side-post",
        )

        // B-stock, other brands, speaker and RCA hardware, alternator lugs, reducers and tools.
        // "copy-of-" pages are kept: the store copies a page to start a new part, like a 4 pack
        // from a 2 pack. A copy with the same name gets the same id and is merged in Main.
        val LEFT_OUT = listOf(
            "b-stock", "ds18", "kicker", "ssv", "polaris", "marine", "led-ring", "diaphragm", "speaker-terminal", "rca",
            "alternator", "amp-input", "adapter", "expansion-block", "crimper", "relay", "install-pack", "block-cover",
            "insulated-aluminum",
        )
    }
}

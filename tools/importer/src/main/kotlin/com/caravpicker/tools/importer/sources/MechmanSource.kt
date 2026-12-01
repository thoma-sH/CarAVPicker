package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AlternatorSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.VehicleFit
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.SkipException
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.cents
import com.caravpicker.tools.importer.number
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.skip
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * Mechman builds high-output alternators. Its titles name the engine family more than the car
 * ("320 Amp Alternator for Honda 3.5L"), but its BigCommerce store files each one under every
 * vehicle it fits: Alternators > Honda > Odyssey > 3.5L > 2005 - 2010. The importer reads each
 * of those year pages and turns the page's breadcrumbs into a fit for the alternators listed there.
 */
class MechmanSource : Source {
    override val name = "Mechman"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        // A LinkedHashMap keeps the alternators in the order they were first seen.
        val listings = linkedMapOf<String, Listing>()
        for (url in yearPages(http)) {
            val page = try {
                Jsoup.parse(http.get(url))
            } catch (e: SkipException) {
                continue
            }
            val fit = fitOf(page) ?: continue
            for (item in page.select("li.product")) {
                val link = item.selectFirst(".shortlistItem-title a") ?: continue
                val listing = listings.getOrPut(link.attr("href")) { Listing(link.text().trim(), link.attr("href"), item) }
                listing.fits.add(fit)
            }
        }
        for (listing in listings.values) {
            if (NOT_AN_ALTERNATOR.containsMatchIn(listing.title)) {
                result.skip(listing.title, "not a car alternator")
            } else {
                result.add(listing.title) { part(listing) }
            }
        }
        return result
    }

    /** The category pages that end in a range of years, which are the ones that list alternators. */
    private fun yearPages(http: Http): List<String> {
        val sitemap = http.get("$SITE/xmlsitemap.php?type=categories&page=1")
        return Regex("""<loc>([^<]+)</loc>""").findAll(sitemap).map { it.groupValues[1] }
            .filter { YEAR_PAGE.containsMatchIn(it) }
            .distinct()
            .toList()
    }

    /** "Home > SHOP > Alternators > Honda > Odyssey > 3.5L > 2005 - 2010" → Honda Odyssey, "2005-2010 3.5L". */
    private fun fitOf(page: Document): VehicleFit? {
        val crumbs = page.select("ul.breadcrumbs li.breadcrumb").map { it.text().trim() }
        val vehicle = crumbs.dropWhile { it != "Alternators" }.drop(1)
        if (vehicle.size < 3 || vehicle[0] in NOT_CARS) return null
        val details = vehicle.drop(2)
        val years = details.firstOrNull { YEARS.matches(it) }?.replace(" ", "") ?: return null
        val engine = details.filterNot { YEARS.matches(it) }.joinToString(" ")
        return VehicleFit(vehicle[0].removeSuffix(" Trucks"), modelName(vehicle[1]), "$years $engine".trim())
    }

    /**
     * Mechman's name for a model, written the way the rest of the catalog writes it:
     * "Silverado / 1500 / LS engine" → "Silverado" and "Stratus (Sedan Only)" → "Stratus".
     */
    private fun modelName(name: String): String =
        MODEL_NAMES[name] ?: name.substringBefore(" / ").substringBefore(" (").trim()

    private fun part(listing: Listing): Product {
        val amps = AMPS.find(listing.title)?.groupValues?.get(1)?.toInt() ?: skip("output not in the title")
        // Finishes of one alternator are separate pages. Taking the color out of the name gives
        // them one id, so the catalog keeps the cheapest finish.
        val model = listing.title.replace(FINISH, " ").replace(Regex("""\s+"""), " ").trim().trim('-').trim()
        val price = number(listing.item.selectFirst(".price--withoutTax")?.text()?.removePrefix("$")) ?: skip("no price")
        return Product(
            id = productId("mechman", model),
            brand = name,
            model = model,
            priceCents = cents(price),
            // Every alternator asks the shopper to confirm the vehicle first, so it links to its page.
            sourceUrl = listing.url,
            imageUrl = listing.item.selectFirst("img.card-image")?.attr("src"),
            specs = AlternatorSpecs(amps = amps, fits = listing.fits.distinct()),
        )
    }

    /** One alternator's row on a category page, with every vehicle whose page listed it. */
    private class Listing(val title: String, val url: String, val item: Element) {
        val fits = mutableListOf<VehicleFit>()
    }

    private companion object {
        const val SITE = "https://www.mechman.com"

        // ".../2005-2009-5/", ".../1995-2001/" and ".../2001-2007-early-4/".
        val YEAR_PAGE = Regex("""/(?:19|20)\d\d(?:-(?:19|20)\d\d)?(?:-[a-z0-9-]+)?/$""")
        val YEARS = Regex("""(?:19|20)\d\d(?:\s*-\s*(?:19|20)\d\d)?""")
        val AMPS = Regex("""\b(\d{3})\s*-?\s*a(?:mps?)?\b""", IGNORE_CASE)
        val NOT_CARS = setOf("Polaris", "Can-Am", "Mercury Marine")

        // Names that differ from DC Power's only in spelling, so one vehicle isn't listed twice.
        val MODEL_NAMES = mapOf(
            "Silverado 2500/3500 Gas & Diesel" to "Silverado",
            "S-10 Truck / Blazer" to "S-10",
            "Astro" to "Astro Van",
            "Town & Country" to "Town and Country",
            "CRV" to "CR-V",
            "F150 Raptor" to "F-150 Raptor",
            "F250/F350 Super Duty" to "F-250 Super Duty",
            "F250/F350 Non-Super Duty" to "F-250",
            "1500 Pickup" to "1500",
            "2500 Pickup" to "2500",
            "3500 Pickup" to "3500",
            "Tc" to "TC",
            "Solara" to "Camry Solara",
        )
        val NOT_AN_ALTERNATOR = Regex(
            """bracket|\bkit\b|pulley|harness|module|marine|b-?stock|display|\b(?:24|48)[- ]?v(?:olt)?\b|rebuild|engine stand|^(?!.*\balt(?:ernator)?\b)""",
            IGNORE_CASE,
        )
        val FINISH = Regex(
            """\b(?:dark blue|black|red|blue|gold|green|orange|pink|purple|yellow|chrome|polished|machined|natural)\b(?:\s+(?:finish|anodized))?""",
            IGNORE_CASE,
        )
    }
}

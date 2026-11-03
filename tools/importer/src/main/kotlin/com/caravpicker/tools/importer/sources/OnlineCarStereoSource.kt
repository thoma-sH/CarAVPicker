package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.DinSize
import com.caravpicker.core.domain.HeadUnitFeature
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.PowerRating
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.SkipException
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.SpecTable
import com.caravpicker.tools.importer.amps
import com.caravpicker.tools.importer.cents
import com.caravpicker.tools.importer.classField
import com.caravpicker.tools.importer.cubicFeet
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.ldRating
import com.caravpicker.tools.importer.ohms
import com.caravpicker.tools.importer.preoutPairs
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.storeJson
import com.caravpicker.tools.importer.subSize
import com.caravpicker.tools.importer.volts
import com.caravpicker.tools.importer.watts
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/**
 * Online Car Stereo is a dealer for brands that don't sell online themselves, like JL Audio,
 * Kicker and Rockford Fosgate, and for most head unit brands. Each product page has the price,
 * stock and reviews in its schema.org product data, and a list of "Key : Value" spec lines.
 * The importer reads head units from the all-brands list and subs and amps from each brand's list.
 */
class OnlineCarStereoSource : Source {
    override val name = "Online Car Stereo"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        val headUnits = productLinks(http, "$SITE/all/products/112/In-Dash_Receivers.aspx", HEAD_UNIT_BRANDS)
        for ((url, brand) in headUnits) read(http, result, url, brand, PartCategory.HeadUnit)
        for ((pathName, brand) in SUB_AND_AMP_BRANDS) {
            // The list pages write the brand with dashes, the product links with underscores.
            val inLinks = mapOf(pathName.replace('-', '_') to brand)
            val subs = productLinks(http, "$SITE/brands/$pathName/18/$pathName-Car-Subwoofers.aspx", inLinks)
            for ((url, _) in subs) read(http, result, url, brand, PartCategory.Subwoofer)
            val amps = productLinks(http, "$SITE/brands/$pathName/117/$pathName-Car-Amplifiers.aspx", inLinks)
            for ((url, _) in amps) read(http, result, url, brand, PartCategory.Amplifier)
        }
        return result
    }

    /**
     * Every product page a list links to, page by page, with its brand. A brand shows in a link
     * as "p_53677_Kenwood_DNR476S.aspx", and only the given brands are kept. The list ends at a
     * page with no links it hasn't seen, or at a missing page, which is how some lists end.
     */
    private fun productLinks(http: Http, listUrl: String, brands: Map<String, String>): Map<String, String> {
        val links = linkedMapOf<String, String>()
        val seen = mutableSetOf<String>()
        // Page 0 and page 1 are the same first page.
        for (page in 1..MAX_LIST_PAGES) {
            val html = try {
                http.get("$listUrl?RowIndex=0&PageNum=$page")
            } catch (e: SkipException) {
                break
            }
            var newLinks = 0
            for (match in PRODUCT_LINK.findAll(html)) {
                val url = SITE + match.groupValues[1]
                if (!seen.add(url)) continue
                newLinks++
                val brand = brands.entries.firstOrNull { match.groupValues[2].startsWith(it.key + "_") } ?: continue
                links[url] = brand.value
            }
            if (newLinks == 0) break
        }
        return links
    }

    private fun read(http: Http, result: SourceResult, url: String, brand: String, category: PartCategory) {
        val item = url.substringAfterLast('/').removeSuffix(".aspx")
        result.add(item) {
            val page = Jsoup.parse(http.get(url))
            val data = productData(page) ?: skip("no product data on the page")
            val offer = data["offers"] as? JsonObject ?: skip("no price")
            if (offer.text("availability")?.endsWith("InStock") != true) skip("out of stock")
            val model = data.text("mpn") ?: skip("no part number")
            val specs = specLines(page)
            Product(
                id = productId(brand.lowercase(), model),
                brand = brand,
                model = model,
                priceCents = cents(offer.text("price")?.toDoubleOrNull() ?: skip("no price")),
                sourceUrl = url,
                imageUrl = imageOf(data),
                specs = when (category) {
                    PartCategory.HeadUnit -> headUnit(specs)
                    PartCategory.Subwoofer -> subwoofer(specs)
                    else -> amplifier(specs)
                },
                rating = ldRating(data["aggregateRating"] as? JsonObject),
                cartId = Regex("""/p_(\d+)_""").find(url)?.groupValues?.get(1),
            )
        }
    }

    private fun headUnit(specs: SpecTable): PartSpecs {
        val features = mutableSetOf<HeadUnitFeature>()
        val carPlay = specs["Apple CarPlay", "CarPlay"].orEmpty()
        val androidAuto = specs["Android Auto"].orEmpty()
        if (carPlay.startsWith("Yes", ignoreCase = true) || carPlay.contains("wireless", ignoreCase = true)) features.add(HeadUnitFeature.CarPlay)
        if (carPlay.contains("wireless", ignoreCase = true)) features.add(HeadUnitFeature.WirelessCarPlay)
        if (androidAuto.startsWith("Yes", ignoreCase = true) || androidAuto.contains("wireless", ignoreCase = true)) features.add(HeadUnitFeature.AndroidAuto)
        if (androidAuto.contains("wireless", ignoreCase = true)) features.add(HeadUnitFeature.WirelessAndroidAuto)
        if (specs["Bluetooth"].orEmpty().startsWith("Yes", ignoreCase = true)) features.add(HeadUnitFeature.Bluetooth)
        return HeadUnitSpecs(
            dinSize = when (specs["DIN"]?.trim()) {
                "1" -> DinSize.SingleDin
                "2" -> DinSize.DoubleDin
                else -> skip("chassis size not stated")
            },
            preoutPairs = preoutsIn(specs["Preamp Outputs"]) ?: skip("preouts not listed"),
            preoutVolts = volts(specs["Preamp Voltage"]),
            rmsWattsPerChannel = watts(specs["RMS Power (Manufacturer)", "RMS Power (CTA-2006)"]),
            features = features,
        )
    }

    private fun subwoofer(specs: SpecTable): SubwooferSpecs {
        val coils = when (specs["Number of Voice Coils"]?.lowercase()) {
            "single" -> 1
            "dual" -> 2
            else -> skip("no voice coil count")
        }
        return SubwooferSpecs(
            sizeInches = subSize(specs["Diameter", "Size"]) ?: skip("no whole-inch size"),
            rmsWatts = watts(specs["RMS Power Handling"]) ?: skip("no RMS rating"),
            voiceCoils = coils,
            ohmsPerCoil = ohms(specs["Impedance"]) ?: skip("no impedance"),
            mountingDepthInches = inches(specs["Mounting Depth"]),
            sealedCuFt = cubicFeet(specs["Suggested Sealed Box Volume"]),
            portedCuFt = cubicFeet(specs["Suggested Ported Box Volume"]),
        )
    }

    /**
     * The "Watts x Channels" lines follow the CTA-2006 standard, where the plain "RMS Power
     * Output" is measured at 4 ohms: "RMS Power Output (Watts x Channels): 75 x 4" and "Power
     * at 2 Ohms (Watts x Channels): 100 x 4".
     */
    private fun amplifier(specs: SpecTable): AmplifierSpecs {
        val channels = specs["Number of Channels"]?.trim()?.toIntOrNull() ?: skip("no channel count")
        val ratings = mutableListOf<PowerRating>()
        val loads = listOf(
            4.0 to specs["RMS Power Output (Watts x Channels)"],
            2.0 to specs["Power at 2 Ohms (Watts x Channels)"],
            1.0 to specs["Power at 1 Ohm (Watts x Channels)"],
        )
        for ((ohms, line) in loads) {
            val match = line?.let { WATTS_BY_CHANNELS.find(it) } ?: continue
            val watts = match.groupValues[1].replace(",", "").toInt()
            if (match.groupValues[2].toInt() != channels) skip("rating is for a different channel count")
            ratings.add(PowerRating(ohms, watts))
        }
        if (ratings.isEmpty()) skip("no RMS ratings")
        return AmplifierSpecs(
            channels = channels,
            ampClass = classField(specs["Amplifier Class"]),
            ratings = ratings,
            fuseAmps = amps(specs["Fuse Rating"]),
        )
    }

    /** "Front, Rear & Sub" → 3 pairs, "6-channel" → 3, "None" → 0. */
    private fun preoutsIn(text: String?): Int? {
        if (text == null) return null
        if (text.trim().equals("none", ignoreCase = true) || text.trim().equals("no", ignoreCase = true)) return 0
        val named = Regex("""front|rear|sub""", RegexOption.IGNORE_CASE).findAll(text).count()
        return if (named > 0) named else preoutPairs(text)
    }

    /** The lines of the "SPECIFICATIONS" panel, split at their first colon. Long sentences aren't spec lines. */
    private fun specLines(page: Document): SpecTable {
        val rows = mutableListOf<Pair<String, String>>()
        for (line in page.select("div.tab-pane li")) {
            val text = line.text()
            val colon = text.indexOf(':')
            if (colon in 1..MAX_LABEL_LENGTH) rows.add(text.substring(0, colon) to text.substring(colon + 1))
        }
        return SpecTable(rows)
    }

    private fun productData(page: Document): JsonObject? {
        for (script in page.select("script[type=application/ld+json]")) {
            val data = runCatching { storeJson.parseToJsonElement(script.data()) }.getOrNull() as? JsonObject ?: continue
            if (data.text("@type") == "Product") return data
        }
        return null
    }

    private fun imageOf(data: JsonObject): String? = when (val image = data["image"]) {
        is JsonArray -> (image.firstOrNull() as? JsonPrimitive)?.content
        is JsonPrimitive -> image.content
        else -> null
    }

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.content

    private companion object {
        const val SITE = "https://www.onlinecarstereo.com"
        const val MAX_LIST_PAGES = 80
        const val MAX_LABEL_LENGTH = 45

        // "/CarAudio/p_53677_Kenwood_DNR476S.aspx": the link, then everything after the number.
        val PRODUCT_LINK = Regex("""href="(/CarAudio/p_\d+_([^"/]+)\.aspx)"""")
        val WATTS_BY_CHANNELS = Regex("""(\d[\d,]*)\s*x\s*(\d)""")

        /** How each brand is written in the site's addresses, and its name in the catalog. */
        val HEAD_UNIT_BRANDS = mapOf("Kenwood" to "Kenwood", "JVC" to "JVC", "Pioneer" to "Pioneer", "Alpine" to "Alpine", "Sony" to "Sony")
        val SUB_AND_AMP_BRANDS = mapOf(
            "JL-Audio" to "JL Audio",
            "Kicker" to "Kicker",
            "Rockford-Fosgate" to "Rockford Fosgate",
            "PowerBass" to "PowerBass",
        )
    }
}

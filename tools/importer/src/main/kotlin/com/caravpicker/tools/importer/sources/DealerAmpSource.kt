package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AmpClass
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.PowerRating
import com.caravpicker.core.domain.Product
import com.caravpicker.tools.importer.AMP_LOADS
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.SpecTable
import com.caravpicker.tools.importer.ampClass
import com.caravpicker.tools.importer.amps
import com.caravpicker.tools.importer.channelCount
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.ratingsInText
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.tableRows
import com.caravpicker.tools.importer.variantUrl
import com.caravpicker.tools.importer.watts
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * JL Audio, Rockford Fosgate and Audison amplifiers from Car Toys, a Shopify dealer. Its newer
 * pages end in a spec table, with rows like "RMS Power" = "75 Watts x 4 @ 4-Ohm; 150 Watts x 4 @
 * 2-Ohm" or "RMS power at 2 ohms, 14.4V" = "70W x 4". Older pages only have the maker's text:
 * "@ 4 Ω: 250 W RMS x 1" or "90W x 8 @4Ohm". An amp is kept when a rating for all of its
 * channels can be read at one load or more.
 */
class DealerAmpSource : Source {
    override val name = "Car Toys amplifiers"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(SITE)) {
            val brand = BRANDS[product.vendor.lowercase()] ?: continue
            val title = product.title
            if (!AMPLIFIER.containsMatchIn(title) || NOT_LISTED.containsMatchIn(title)) continue
            val variant = product.variants.firstOrNull { it.available }
            when {
                variant == null -> result.skip(title, "out of stock")
                // Car Toys marks every product available. An item it has to order in first is
                // tagged this way and says "Get me 1 ASAP" on its page, which is still an order
                // the store takes, so it is kept. Set KEEP_SPECIAL_ORDERS to false to leave those out.
                SPECIAL_ORDER in product.tags && !KEEP_SPECIAL_ORDERS -> result.skip(title, "not on the shelf")
                else -> result.add(title) { part(product, variant, brand) }
            }
        }
        return result
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, brand: String): Product {
        val name = product.title.substring(brand.length).trim()
        // Rockford's names start with the line, "Punch P600X4", and other stores list just the code.
        val model = if (brand == "Rockford Fosgate") {
            name.split(' ').firstOrNull { word -> word.any(Char::isDigit) } ?: skip("no model code in the title")
        } else {
            name.split(MODEL_ENDS).first().trim().trimEnd(',')
        }
        return Product(
            id = productId(brand.lowercase(), model),
            brand = brand,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.variantUrl(SITE, variant),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = amplifier(product),
        )
    }

    private fun amplifier(product: ShopifyProduct): AmplifierSpecs {
        val title = product.title
        val table = SpecTable(tableRows(product.bodyHtml))
        val text = plainText(product.bodyHtml)
        val channels = table["Channels", "Amplifier channels"]?.trim()?.toIntOrNull() ?: channelCount(title) ?: skip("no channel count")
        // A 5-channel amp has four small channels and a big one, which one rating per channel can't show.
        if (channels !in setOf(1, 2, 4, 6)) skip("$channels-channel amps aren't listed")
        val ratings = tableRatings(table, channels).ifEmpty { textRatings(text, channels) }
        if (ratings.isEmpty()) skip("no RMS rating for all $channels channels at a load")
        return AmplifierSpecs(
            channels = channels,
            ampClass = classOf(table["Amplifier Class"]) ?: ampClass(title) ?: ampClass(text),
            ratings = ratings.sortedByDescending { it.ohms },
            fuseAmps = amps(table["Fuse rating", "Fuse Rating (not included)"]),
            dsp = DSP.containsMatchIn(title),
        )
    }

    /** Ratings from the spec table: one "RMS Power" row with every load, or one row per load. */
    private fun tableRatings(table: SpecTable, channels: Int): List<PowerRating> {
        val ratings = mutableListOf<PowerRating>()
        table["RMS Power"]?.let { return perChannel(it, channels) }
        for ((label, value) in table.entries) {
            // JL also rates its amps at 12.5 V; the catalog uses the 14.4 V figures like other brands.
            if (!label.startsWith("rms power") || label.contains("12.5") || label.contains("configuration")) continue
            val ohms = Regex("""(\d+(?:\.\d+)?) ohm""").find(label)?.groupValues?.get(1)?.toDouble() ?: continue
            val count = Regex("""x\s*(\d+)""", IGNORE_CASE).find(value)?.groupValues?.get(1)?.toInt()
            val watts = watts(value) ?: continue
            if ((count == null || count == channels) && ohms in AMP_LOADS && ratings.none { it.ohms == ohms }) {
                ratings.add(PowerRating(ohms, watts))
            }
        }
        return ratings
    }

    /**
     * Ratings from running text. Where a page repeats them at 12.5 V, only the 14.4 V ones before
     * that are read. JL Audio writes the load first, "@ 4 Ω: 400 W RMS x 1 @ 3 Ω: 500 W RMS x 1", and
     * read the usual way each wattage would pair with the load after it, so that form is read on its own.
     */
    private fun textRatings(text: String, channels: Int): List<PowerRating> {
        val section = text.split(LOWER_VOLTAGE).first()
        val loadFirst = LOAD_FIRST.findAll(section).toList()
        if (loadFirst.isEmpty()) return perChannel(section, channels)
        val ratings = mutableListOf<PowerRating>()
        for (match in loadFirst) {
            val (ohms, watts, count) = match.destructured
            val bridged = section.substring(maxOf(0, match.range.first - 9), match.range.first).contains("bridged", ignoreCase = true)
            if (!bridged && count.toInt() == channels && ohms.toDouble() in AMP_LOADS && ratings.none { it.ohms == ohms.toDouble() }) {
                ratings.add(PowerRating(ohms.toDouble(), watts.replace(",", "").toInt()))
            }
        }
        return ratings
    }

    /** The first rating at each load that is for all [channels] channels. Bridged ratings are left out by [ratingsInText]. */
    private fun perChannel(text: String, channels: Int): List<PowerRating> {
        val ratings = mutableListOf<PowerRating>()
        for (rating in ratingsInText(text)) {
            val forAll = rating.channels == channels || (rating.channels == null && channels == 1)
            if (forAll && rating.ohms in AMP_LOADS && ratings.none { it.ohms == rating.ohms }) {
                ratings.add(PowerRating(rating.ohms, rating.watts))
            }
        }
        return ratings
    }

    /** "Class A/B", "Class-D" and Audison's "D-Class". Rockford's "Class AD" is its own design, so it gives null. */
    private fun classOf(value: String?): AmpClass? = when {
        value == null -> null
        value.contains("D-Class", ignoreCase = true) -> AmpClass.D
        else -> ampClass(value)
    }

    private companion object {
        const val SITE = "https://www.cartoys.com"
        const val SPECIAL_ORDER = "get-me-1-asap"
        const val KEEP_SPECIAL_ORDERS = true

        /** The brands read here, by the vendor name Car Toys gives them in lowercase. */
        val BRANDS = mapOf("jl audio" to "JL Audio", "rockford fosgate" to "Rockford Fosgate", "audison" to "Audison")
        val AMPLIFIER = Regex("""\bamplifier\b""", IGNORE_CASE)

        // Marine and powersports amps, and the cables, kits, hubs and remotes sold for an amp.
        val NOT_LISTED = Regex(
            """marine|powersports|\bM[XV]\d{3,4}/|\bkit\b|cables?\b|\bhub\b|communicator|remote|module|adapt[eo]r|fuse|open box|refurbished|\bfor\b.*amplifiers""",
            IGNORE_CASE,
        )

        // The model ends where the title starts describing the amp: "HD600/4 4-Channel…", "SR 4.500.2 4-Channel…".
        val MODEL_ENDS = Regex("""\s+(?=\d+[- ]channel|\d+[- ]ch\b|five-channel|mono|subwoofer|class\b|amplifier|full-range|forza series|voce series|\d[\d,]*\s?w(?:atts?)?\b)""", IGNORE_CASE)
        val DSP = Regex("""\bdsp\b""", IGNORE_CASE)
        val LOWER_VOLTAGE = Regex("""12\.5\s?V""", IGNORE_CASE)
        val LOAD_FIRST = Regex("""(?:@|\bat)\s*(\d+(?:\.\d+)?)\s*(?:Ω|ohms?)\s*:?\s*(\d[\d,]*)\s*w(?:atts?)?\s*rms\s*x\s*(\d)""", IGNORE_CASE)
    }
}

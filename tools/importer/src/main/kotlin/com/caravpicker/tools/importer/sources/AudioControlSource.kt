package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.PowerRating
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.tools.importer.AMP_LOADS
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.ampClass
import com.caravpicker.tools.importer.amps
import com.caravpicker.tools.importer.channelCount
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.ohms
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.speakerKind
import com.caravpicker.tools.importer.speakerSize
import com.caravpicker.tools.importer.subSize
import com.caravpicker.tools.importer.tweeterKind
import com.caravpicker.tools.importer.variantUrl
import com.caravpicker.tools.importer.voiceCoils
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * AudioControl's own Shopify store: its amplifiers, speakers, tweeters and subwoofers. Its line
 * output converters are read by [SignalSource]. A speaker's title gives everything the app
 * needs ("A65 Altitude Series 6.5" Coaxial Speakers, 100W RMS, 4 Ohms (Pair)"), and an amp's
 * ratings are lines in its description, like "4 x 100 Watts @ 4 ohms".
 */
class AudioControlSource : Source {
    override val name = "AudioControl"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(STORE)) {
            val title = product.title
            if (NOT_LISTED.containsMatchIn(title)) continue
            val amp = product.productType == "Amplifier" || "Amplifier" in product.tags
            if (!amp && product.productType !in setOf("Speaker", "Subwoofer")) continue
            for (variant in product.variants) {
                val item = listOfNotNull(title.take(50), variant.label).joinToString(" ")
                if (!variant.available) {
                    result.skip(item, "out of stock")
                } else {
                    result.add(item) { part(product, variant, amp) }
                }
            }
        }
        return result
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, amp: Boolean): Product {
        val title = product.title
        var model = title.substringBefore(' ')
        val specs: PartSpecs = when {
            amp -> amplifier(product)
            product.productType == "Subwoofer" -> {
                val sub = subwoofer(title, variant)
                // Subs are named by series, like "Spike Series 12" High-Performance Subwoofer".
                model = "${title.substringBefore(" Series")} ${sub.sizeInches} ${if (sub.voiceCoils == 2) "D" else "S"}${sub.ohmsPerCoil.toInt()}"
                sub
            }
            title.contains("tweeter", ignoreCase = true) && speakerKind(title) == null -> tweeter(product)
            else -> speaker(title)
        }
        return Product(
            id = productId("audiocontrol", model),
            brand = name,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.variantUrl(STORE, variant),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = specs,
        )
    }

    private fun amplifier(product: ShopifyProduct): AmplifierSpecs {
        val text = plainText(product.bodyHtml)
        val channels = channelCount(product.title) ?: skip("no channel count")
        val ratings = mutableListOf<PowerRating>()
        for (match in RATING.findAll(text)) {
            val (countBefore, watts, countAfter, load) = match.destructured
            // "2 x 400 Watts @ 4 ohms Bridged" and "S/N Ratio: 98 dBa, Ref 100 Watts @ 4 ohms" aren't ratings.
            val around = text.substring(maxOf(0, match.range.first - 6), minOf(text.length, match.range.last + 12))
            if (Regex("""bridg|strap|ref""", IGNORE_CASE).containsMatchIn(around)) continue
            // A monoblock's lines can leave the "1 x" out.
            val count = countBefore.ifEmpty { countAfter }.toIntOrNull() ?: if (channels == 1) 1 else continue
            val ohms = load.toDouble()
            if (count == channels && ohms in AMP_LOADS && ratings.none { it.ohms == ohms }) {
                ratings.add(PowerRating(ohms, watts.replace(",", "").toInt()))
            }
        }
        if (ratings.isEmpty()) skip("no RMS ratings for all $channels channels")
        return AmplifierSpecs(
            channels = channels,
            ampClass = ampClass(text),
            ratings = ratings.sortedByDescending { it.ohms },
            fuseAmps = fuseAmps(text),
            dsp = product.title.contains("DSP"),
        )
    }

    /** "Fuse Rating: 2 x 40 A" and "Recommended Fuse Rating. . . 200 Amp x 2" are both several fuses. */
    private fun fuseAmps(text: String): Int? {
        val rating = FUSE.find(text)?.groupValues?.get(1) ?: return null
        val each = amps(rating) ?: return null
        val fuses = Regex("""amps?\s*x\s*(\d)""", IGNORE_CASE).find(rating)?.groupValues?.get(1)?.toInt() ?: 1
        return each * fuses
    }

    private fun speaker(title: String) = SpeakerSpecs(
        size = speakerSize(title) ?: skip("not a size the app lists"),
        kind = speakerKind(title) ?: skip("speaker type not stated"),
        rmsWatts = RMS.find(title)?.groupValues?.get(1)?.toInt() ?: skip("no RMS rating"),
        ohms = ohms(title) ?: skip("no impedance"),
        soldSingly = !title.contains("(Pair)"),
    )

    private fun tweeter(product: ShopifyProduct): TweeterSpecs {
        val title = product.title
        return TweeterSpecs(
            kind = tweeterKind(title) ?: tweeterKind(plainText(product.bodyHtml)) ?: skip("tweeter type not stated"),
            sizeInches = inches(title) ?: skip("size not listed"),
            rmsWatts = RMS.find(title)?.groupValues?.get(1)?.toInt() ?: skip("no RMS rating"),
            ohms = ohms(title) ?: skip("no impedance"),
            soldSingly = !title.contains("(Pair)"),
        )
    }

    /** The variant names the coils, like "Dual 2-Ohms". A variant that's only "2-Ohms" doesn't say how many coils. */
    private fun subwoofer(title: String, variant: ShopifyVariant): SubwooferSpecs {
        val coils = voiceCoils(variant.title) ?: skip("voice coils not stated")
        return SubwooferSpecs(
            sizeInches = subSize(title) ?: skip("no whole-inch size"),
            rmsWatts = RMS.find(title)?.groupValues?.get(1)?.toInt() ?: skip("no RMS rating"),
            voiceCoils = coils.count,
            ohmsPerCoil = coils.ohms,
        )
    }

    private companion object {
        const val STORE = "https://www.audiocontrol.com"

        // Loaded boxes, vehicle kits and bundles, and the marine line.
        val NOT_LISTED = Regex("""enclosure|package|\bkit\b|all-weather|crossover network""", IGNORE_CASE)
        val RMS = Regex("""(\d+)W RMS""")

        // "6 x 100 Watts @ 4 ohms", "400W x 1 @ 4Ω" and, on a monoblock, "1000 Watts @ 4 ohms".
        val RATING = Regex("""(?:\b(\d)\s*x\s*)?\b(\d[\d,]*)\s*w(?:atts?)?\s*(?:x\s*(\d)\s*)?@\s*(\d+(?:\.\d+)?)\s*(?:ohms?\b|Ω)""", IGNORE_CASE)
        val FUSE = Regex("""fuse rating[:. ]*([\dx ]+a(?:mps?)?\b(?:\s*x\s*\d)?)""", IGNORE_CASE)
    }
}

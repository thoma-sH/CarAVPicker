package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.TweeterKind
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.SpecTable
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.number
import com.caravpicker.tools.importer.ohms
import com.caravpicker.tools.importer.pageUrl
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.soldSingly
import com.caravpicker.tools.importer.speakerKind
import com.caravpicker.tools.importer.speakerSize
import com.caravpicker.tools.importer.tableRows
import com.caravpicker.tools.importer.tweeterKind
import com.caravpicker.tools.importer.watts
import kotlin.math.roundToInt

/**
 * Massive Audio tags each speaker with its size, impedance, kind and "Single" or "Pair", and its
 * description ends in a spec table. The RMS figure is written per speaker on some pages and per
 * pair on others, so it's only used when the title and the table agree, or when one is exactly
 * double the other, in which case the smaller one is per speaker.
 */
class MassiveAudioSource : Source {
    override val name = "Massive Audio"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(STORE)) {
            if (product.productType !in TYPES) continue
            val model = product.title.split(" - ", " | ").first().trim()
            val variant = product.variants.first()
            when {
                OFF_TOPIC.any { it in product.tags } -> result.skip(model, "horn, driver, crossover or marine speaker")
                !variant.available -> result.skip(model, "out of stock")
                else -> result.add(model) { part(product, variant, model) }
            }
        }
        return result
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, model: String): Product {
        val table = SpecTable(tableRows(product.bodyHtml))
        val isTweeter = product.productType == "Tweeters" || "BULLET TWEETERS" in product.tags ||
            product.title.contains("tweeter", ignoreCase = true)
        return Product(
            id = productId("massive", model),
            brand = name,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.pageUrl(STORE),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = if (isTweeter) tweeter(product, table) else speaker(product, table),
        )
    }

    private fun speaker(product: ShopifyProduct, table: SpecTable): SpeakerSpecs {
        val kind = speakerKind(product.title) ?: skip("not a coaxial, component or midrange speaker")
        val sensitivity = table["Sensitivity"]
        return SpeakerSpecs(
            size = speakerSize(table["Speaker Size", "Size"]) ?: speakerSize(product.title) ?: skip("size not listed"),
            kind = kind,
            rmsWatts = rmsPerSpeaker(product.title, table) ?: skip("title and table give different RMS ratings"),
            ohms = ohms(table["Impedance", "Nominal Impedance"]) ?: ohms(product.title) ?: skip("no impedance"),
            sensitivityDb = number(sensitivity),
            sensitivityVolts = 2.83.takeIf { sensitivity.orEmpty().contains("2.83") },
            mountingDepthInches = inches(table["Mounting Depth"]),
            soldSingly = soldSingly(product) ?: if (kind == SpeakerKind.Midrange) skip(NOT_SINGLE_OR_PAIR) else false,
        )
    }

    private fun tweeter(product: ShopifyProduct, table: SpecTable) = TweeterSpecs(
        kind = if ("BULLET TWEETERS" in product.tags) TweeterKind.Bullet else tweeterKind(product.title) ?: skip("tweeter type not stated"),
        sizeInches = inches(product.title) ?: millimetresAsInches(product.title) ?: skip("size not listed"),
        rmsWatts = rmsPerSpeaker(product.title, table) ?: skip("title and table give different RMS ratings"),
        ohms = ohms(table["Impedance", "Nominal Impedance"]) ?: ohms(product.title) ?: skip("no impedance"),
        sensitivityDb = number(table["Sensitivity"]),
        soldSingly = soldSingly(product) ?: skip(NOT_SINGLE_OR_PAIR),
    )

    /** See the class comment. A title figure counts on its own only when the title says it's RMS. */
    private fun rmsPerSpeaker(title: String, table: SpecTable): Int? {
        val fromTable = number(table["RMS Power", "RMS Watts", "RMS Power/AEC"])?.toInt()
        val fromTitle = watts(title)
        return when {
            fromTitle == null -> fromTable
            fromTable == null -> fromTitle.takeIf { title.contains("RMS", ignoreCase = true) }
            fromTable == fromTitle || fromTable == 2 * fromTitle -> fromTitle
            fromTitle == 2 * fromTable -> fromTable
            else -> null
        }
    }

    /** The title's "(Pair)" or "(Single)" first, since a few tags contradict it, then the tags. */
    private fun soldSingly(product: ShopifyProduct): Boolean? {
        soldSingly(product.title)?.let { return it }
        val single = "Single" in product.tags
        val pair = "Pair" in product.tags
        return if (single == pair) null else single
    }

    /** "25.5mm" → 1.0, rounded to the nearest quarter inch the way tweeter sizes are usually given. */
    private fun millimetresAsInches(text: String): Double? {
        val mm = Regex("""(\d+(?:\.\d+)?)\s*mm""").find(text)?.groupValues?.get(1)?.toDouble() ?: return null
        return (mm / MM_PER_INCH * 4).roundToInt() / 4.0
    }

    private companion object {
        const val STORE = "https://www.massiveaudio.com"
        const val NOT_SINGLE_OR_PAIR = "doesn't say if it's sold single or in pairs"
        const val MM_PER_INCH = 25.4
        val TYPES = setOf("Speakers", "Pro Audio", "Tweeters")
        val OFF_TOPIC = setOf("Horns", "CROSSOVERS", "Compression Drivers", "MARINE")
    }
}

package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.HeadUnitFeature
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.dinSize
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.ohms
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.preoutCount
import com.caravpicker.tools.importer.preoutVolts
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.soldSingly
import com.caravpicker.tools.importer.speakerKind
import com.caravpicker.tools.importer.speakerSize
import com.caravpicker.tools.importer.tweeterKind
import com.caravpicker.tools.importer.variantUrl
import com.caravpicker.tools.importer.watts
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * World Wide Stereo is a dealer for Kenwood, Alpine, Sony, Kicker, JBL and Infinity. It tags each
 * part with specs like "atrb_SpeakerSize:6-1/2\"". The speaker type tag is unreliable (a coaxial
 * can be tagged "Add-On Tweeters"), so the kind comes from the title, and no sensitivity is
 * listed anywhere. Head units only tag their preouts now and then, and sometimes wrongly, so the
 * count and voltage come from the description ("3 Preouts 5.0V").
 */
class WorldWideStereoSource : Source {
    override val name = "World Wide Stereo"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        read(http, result, "car-speakers", "Car Speakers")
        read(http, result, "car-stereo-receivers", "Car Stereo Receivers")
        return result
    }

    private fun read(http: Http, result: SourceResult, collection: String, productType: String) {
        for (product in http.shopifyProducts("$SITE/collections/$collection")) {
            val brand = BRANDS[product.vendor] ?: continue
            if (product.productType != productType) continue
            for (variant in product.variants) {
                val item = product.title.removePrefix(product.vendor).trim()
                if (variant.available) result.add(item) { part(product, variant, brand) } else result.skip(item, "out of stock")
            }
        }
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, brand: String): Product {
        val tags = product.tags.filter { it.startsWith("atrb_") && ':' in it }
            .groupBy({ it.removePrefix("atrb_").substringBefore(':') }, { it.substringAfter(':') })
        val model = speakerModelName(product.title.removePrefix(product.vendor)) ?: skip("no model code in the title")
        val specs: PartSpecs = when {
            product.productType == "Car Stereo Receivers" -> headUnit(product, tags)
            product.title.contains("tweeter", ignoreCase = true) -> tweeter(product, tags)
            else -> speaker(product, tags)
        }
        return Product(
            id = productId(brand.lowercase(), model),
            brand = brand,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.variantUrl(SITE, variant),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = specs,
        )
    }

    private fun headUnit(product: ShopifyProduct, tags: Map<String, List<String>>): HeadUnitSpecs {
        val text = plainText(product.bodyHtml)
        return HeadUnitSpecs(
            dinSize = dinSize(tags["StereoSize"]?.first()) ?: dinSize(product.title) ?: dinSize(text) ?: skip("chassis size not stated"),
            preoutPairs = preoutCount(text) ?: skip("preouts not listed"),
            preoutVolts = preoutVolts(text),
            rmsWattsPerChannel = tags["RmsPowerOutputPerChannel"]?.first()?.toIntOrNull(),
            features = features("${product.title} $text ${tags["Features"].orEmpty().joinToString(" ")}"),
        )
    }

    /** Wired CarPlay or Android Auto is assumed wherever it's named, since the wireless units take a cable too. */
    private fun features(text: String): Set<HeadUnitFeature> = buildSet {
        if (Regex("""carplay""", IGNORE_CASE).containsMatchIn(text)) add(HeadUnitFeature.CarPlay)
        if (Regex("""wireless\s+(?:apple\s+)?carplay""", IGNORE_CASE).containsMatchIn(text)) add(HeadUnitFeature.WirelessCarPlay)
        if (Regex("""android\s+auto""", IGNORE_CASE).containsMatchIn(text)) add(HeadUnitFeature.AndroidAuto)
        if (WIRELESS_ANDROID_AUTO.containsMatchIn(text)) add(HeadUnitFeature.WirelessAndroidAuto)
        if (Regex("""bluetooth""", IGNORE_CASE).containsMatchIn(text)) add(HeadUnitFeature.Bluetooth)
    }

    private fun speaker(product: ShopifyProduct, tags: Map<String, List<String>>): SpeakerSpecs {
        val kind = speakerKind(product.title) ?: skip("not a coaxial, component or midrange speaker")
        return SpeakerSpecs(
            size = speakerSize(tags["SpeakerSize"]?.first()) ?: speakerSize(product.title) ?: skip("size not listed"),
            kind = kind,
            rmsWatts = watts(tags["RmsPowerHandling"]?.first()) ?: skip("no RMS rating"),
            ohms = ohms(tags["Impedance"]?.first()) ?: skip("no impedance"),
            soldSingly = soldSingly(product.title) ?: if (kind == SpeakerKind.Midrange) skip(NOT_SINGLE_OR_PAIR) else false,
        )
    }

    private fun tweeter(product: ShopifyProduct, tags: Map<String, List<String>>) = TweeterSpecs(
        kind = tweeterKind(product.title) ?: skip("tweeter type not stated"),
        sizeInches = inches(product.title) ?: skip("size not listed"),
        rmsWatts = watts(tags["RmsPowerHandling"]?.first()) ?: skip("no RMS rating"),
        ohms = ohms(tags["Impedance"]?.first()) ?: skip("no impedance"),
        soldSingly = soldSingly(product.title) ?: skip(NOT_SINGLE_OR_PAIR),
    )

    private companion object {
        const val SITE = "https://www.worldwidestereo.com"
        const val NOT_SINGLE_OR_PAIR = "doesn't say if it's sold single or in pairs"

        /** The store's vendor names, mapped to the brand names the catalog uses. Focal is entered by hand. */
        val BRANDS = mapOf(
            "Infinity" to "Infinity",
            "JBL" to "JBL",
            "Kicker" to "Kicker",
            "Alpine" to "Alpine",
            "Kenwood" to "Kenwood",
            "Sony Mobile" to "Sony",
        )

        // "Wireless Android Auto", or "Wireless Apple CarPlay & Android Auto" where one "wireless" covers both.
        val WIRELESS_ANDROID_AUTO =
            Regex("""wireless\s+(?:apple\s+carplay\W{0,3}\s*(?:and|&|/)\s*)?android\s+auto""", IGNORE_CASE)
    }
}

/**
 * The words up to the model code, stopping before the size or a "2-Way":
 * "Kappa 63XF 6-1/2" (165mm) Two-way…" → "Kappa 63XF", "KFC-X175 2-Way 6.5"…" → "KFC-X175".
 */
internal fun speakerModelName(title: String): String? {
    val words = title.split(' ').filter { it.isNotBlank() }
    val sizeAt = words.indexOfFirst { isSizeWord(it) || it.matches(WAYS) }.let { if (it < 0) words.size else it }
    val beforeSize = words.take(sizeAt)
    val codeAt = beforeSize.indexOfLast { word -> word.any(Char::isDigit) }
    return if (codeAt < 0) null else beforeSize.take(codeAt + 1).joinToString(" ")
}

private val WAYS = Regex("""\d-way""", IGNORE_CASE)

private fun isSizeWord(word: String) =
    word.first().isDigit() && ('"' in word || word.matches(Regex("""\d+(?:\.\d+)?|\d+-\d/\d""")))

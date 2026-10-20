package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.HeadUnitFeature
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.SpecTable
import com.caravpicker.tools.importer.ampClass
import com.caravpicker.tools.importer.ampRatings
import com.caravpicker.tools.importer.amps
import com.caravpicker.tools.importer.channelCount
import com.caravpicker.tools.importer.classField
import com.caravpicker.tools.importer.cubicFeet
import com.caravpicker.tools.importer.dinSize
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.number
import com.caravpicker.tools.importer.ohms
import com.caravpicker.tools.importer.pageUrl
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.preoutPairs
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.ratingsInText
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.shopifyReviewsRating
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.speakerKind
import com.caravpicker.tools.importer.speakerSize
import com.caravpicker.tools.importer.subSize
import com.caravpicker.tools.importer.voiceCoils
import com.caravpicker.tools.importer.volts
import com.caravpicker.tools.importer.watts
import org.jsoup.Jsoup
import kotlin.text.RegexOption.IGNORE_CASE

/** Pioneer's feed has prices and stock; each product page lists the specs as labelled rows. */
class PioneerSource : Source {
    override val name = "Pioneer"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(STORE)) {
            val build: (SpecTable) -> PartSpecs = when (product.productType) {
                "Car Stereos" -> { table -> headUnit(product, table) }
                "Car Speakers" -> { table -> speaker(product, table) }
                "Car Subwoofers" -> { table -> subwoofer(product, table) }
                "Car Amplifiers" -> { table -> amplifier(product, table) }
                else -> continue
            }
            val variant = product.variants.first()
            val model = variant.sku?.takeIf { it.isNotBlank() } ?: product.title.substringBefore(' ')
            when {
                isOffTopic(product) -> result.skip(product.title, "reconditioned or a bundle")
                !variant.available -> result.skip(model, "out of stock")
                else -> result.add(model) {
                    val page = http.get(product.pageUrl(STORE))
                    Product(
                        id = productId("pioneer", model),
                        brand = name,
                        model = model,
                        priceCents = variant.priceCents(),
                        sourceUrl = product.pageUrl(STORE),
                        imageUrl = product.photoUrl(variant),
                        cartId = variant.id.toString(),
                        specs = build(specTable(page)),
                        rating = shopifyReviewsRating(page),
                    )
                }
            }
        }
        return result
    }

    private fun headUnit(product: ShopifyProduct, table: SpecTable): HeadUnitSpecs {
        val preouts = table["RCA Preamp Outputs"] ?: skip("preouts not listed")
        return HeadUnitSpecs(
            dinSize = dinSize(table["Head Unit Type"]) ?: dinSize(product.title) ?: dinSize(product.tags.joinToString())
                ?: skip("chassis size not stated"),
            preoutPairs = if (preouts.equals("none", ignoreCase = true)) 0 else preoutPairs(preouts) ?: skip("preouts not listed"),
            preoutVolts = volts(table["RCA Preout Voltage", "RCA Volt Output"]),
            rmsWattsPerChannel = watts(table["RMS Power Output (CTA-2006)"]),
            features = features(product, table),
        )
    }

    private fun features(product: ShopifyProduct, table: SpecTable): Set<HeadUnitFeature> {
        val carPlay = table["Apple CarPlay", "Apple® CarPlay"].orEmpty()
        val androidAuto = table["Android Auto", "Android Auto™"].orEmpty()
        val bluetooth = table["Built-in Bluetooth®", "Built-in Bluetooth"].orEmpty()
        return buildSet {
            if (WIRED.containsMatchIn(carPlay)) add(HeadUnitFeature.CarPlay)
            if (WIRELESS.containsMatchIn(carPlay)) add(HeadUnitFeature.WirelessCarPlay)
            if (WIRED.containsMatchIn(androidAuto)) add(HeadUnitFeature.AndroidAuto)
            if (WIRELESS.containsMatchIn(androidAuto)) add(HeadUnitFeature.WirelessAndroidAuto)
            if (bluetooth.startsWith("yes", ignoreCase = true) || product.title.contains("Bluetooth")) add(HeadUnitFeature.Bluetooth)
        }
    }

    private fun speaker(product: ShopifyProduct, table: SpecTable) = SpeakerSpecs(
        size = speakerSize(table["Speaker Size"]) ?: speakerSize(product.title) ?: skip("size not listed"),
        kind = speakerKind(table["System-Type"]) ?: speakerKind(product.title) ?: skip("not a coaxial, component or midrange speaker"),
        rmsWatts = watts(table["Continuous Power handling (RMS) - Watts"]) ?: skip("no RMS rating"),
        ohms = ohms(table["Speaker Ohms", "Nominal Impedance - Ohm"]) ?: skip("no impedance"),
        sensitivityDb = number(table["Sensitivity (1W/1m)"]),
        mountingDepthInches = inches(table["Speaker Depth"]),
    )

    private fun subwoofer(product: ShopifyProduct, table: SpecTable): SubwooferSpecs {
        if (Regex("""enclosure|active|powered|loaded""", IGNORE_CASE).containsMatchIn(product.title)) {
            skip("sub in a box or with a built-in amp")
        }
        val coils = voiceCoils(table["Coil Type"]) ?: voiceCoils(table["Nominal Impedance - Ohm"]) ?: voiceCoils(product.title)
            ?: skip("no voice coil spec")
        return SubwooferSpecs(
            sizeInches = subSize(table["Subwoofer Size"]) ?: subSize(product.title) ?: skip("no whole-inch size"),
            rmsWatts = watts(table["Continuous Power handling (RMS) - Watts", "Continuous Power"]) ?: skip("no RMS rating"),
            voiceCoils = coils.count,
            ohmsPerCoil = coils.ohms,
            mountingDepthInches = inches(table["Mounting Depth", "Subwoofer Depth"]),
            sealedCuFt = cubicFeet(table["Recommended Sealed Enclosure Volume"]),
            portedCuFt = cubicFeet(table["Recommended Ported Box Internal volume"]),
        )
    }

    private fun amplifier(product: ShopifyProduct, table: SpecTable): AmplifierSpecs {
        val channels = channelCount(table["Channels"]) ?: channelCount(product.title) ?: skip("no channel count")
        val found = ratingsInText(table["Continuous-Power-Output", "Continuous Power Output"].orEmpty())
        val ratings = ampRatings(found, channels) ?: skip("two different ratings for one load")
        return AmplifierSpecs(
            channels = channels,
            ampClass = classField(table["Amplifier Class"]) ?: ampClass(product.title),
            ratings = ratings.ifEmpty { skip("no RMS ratings") },
            fuseAmps = amps(table["Fuse Rating"]),
        )
    }

    /** Spec rows are a label plus a value, and one value can hold several "Key : Value" lines. */
    private fun specTable(page: String): SpecTable {
        val rows = mutableListOf<Pair<String, String>>()
        for (row in Jsoup.parse(page).select("div.tfv1-tr")) {
            val label = row.selectFirst(".tfv1-label")?.text() ?: continue
            val value = row.selectFirst(".tfv1-value") ?: continue
            val lines = value.select("span").flatMap { it.textNodes() }.map { it.text().trim() }.filter { it.isNotEmpty() }
            for (line in lines.ifEmpty { listOf(value.text()) }) {
                rows += if (" : " in line) line.substringBefore(" : ") to line.substringAfter(" : ") else label to line
            }
        }
        return SpecTable(rows)
    }

    private fun isOffTopic(product: ShopifyProduct): Boolean =
        "B-stock" in product.tags || Regex("""reconditioned|bundle|package""", IGNORE_CASE).containsMatchIn(product.title)

    private companion object {
        const val STORE = "https://usa.pioneer"
        val WIRED = Regex("""\bwired\b|usb|^yes""", IGNORE_CASE)
        val WIRELESS = Regex("""wireless""", IGNORE_CASE)
    }
}

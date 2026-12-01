package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.StoreRating
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.core.domain.WireMaterial
import com.caravpicker.core.domain.WiringKitSpecs
import com.caravpicker.tools.importer.CCA_LEFT_OUT
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.SpecTable
import com.caravpicker.tools.importer.amps
import com.caravpicker.tools.importer.boxMaterial
import com.caravpicker.tools.importer.boxShape
import com.caravpicker.tools.importer.boxType
import com.caravpicker.tools.importer.cents
import com.caravpicker.tools.importer.classField
import com.caravpicker.tools.importer.cubicFeet
import com.caravpicker.tools.importer.feet
import com.caravpicker.tools.importer.gauge
import com.caravpicker.tools.importer.hertz
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.number
import com.caravpicker.tools.importer.ohms
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.soldSingly
import com.caravpicker.tools.importer.speakerKind
import com.caravpicker.tools.importer.speakerSize
import com.caravpicker.tools.importer.storeJson
import com.caravpicker.tools.importer.storeRating
import com.caravpicker.tools.importer.subSize
import com.caravpicker.tools.importer.tweeterKind
import com.caravpicker.tools.importer.voiceCoils
import com.caravpicker.tools.importer.watts
import com.caravpicker.tools.importer.wattsPerSpeaker
import com.caravpicker.tools.importer.wireMaterial
import kotlin.text.RegexOption.IGNORE_CASE
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.jsoup.Jsoup

/**
 * Skar's product pages embed their data as JSON, and every page carries all the sizes and
 * impedances of its series with full spec tables, so one page covers a whole family.
 */
class SkarSource : Source {
    override val name = "Skar Audio"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        val covered = mutableSetOf<String>()
        for (handle in productHandles(http)) {
            if (handle in covered) continue
            val page = pagePropsOn(http.get("$SITE/products/$handle"))
            val variants = page?.product?.variants.orEmpty()
            if (variants.isEmpty()) result.skip(handle, "no product data on the page")
            // The reviews are for the page's own product, not the rest of the series it lists.
            val rating = page?.reviewsFromDb?.let { storeRating(it.avgRating, it.count) }
            for (variant in variants) {
                variant.siteHandle?.let { covered += it }
                if (!variant.currentlyInStock || variant.isDiscontinued) {
                    result.skip(variant.sku, "out of stock or discontinued")
                } else {
                    result.add(variant.sku) { product(variant, rating.takeIf { variant.siteHandle == handle }) }
                }
            }
        }
        return result
    }

    private fun productHandles(http: Http): List<String> =
        Regex("""<loc>$SITE/products/([^<]+)</loc>""").findAll(http.get("$SITE/sitemap.xml"))
            .map { it.groupValues[1] }
            .filter { handle -> WANTED.any { it in handle.lowercase() } && UNWANTED.none { it in handle.lowercase() } }
            .toList()

    private fun pagePropsOn(page: String): NextPageProps? {
        val data = Jsoup.parse(page).getElementById("__NEXT_DATA__")?.data() ?: return null
        return storeJson.decodeFromString<NextData>(data).props.pageProps
    }

    private fun product(variant: SkarVariant, rating: StoreRating?): Product {
        val table = variant.specTable()
        val specs = when (variant.category) {
            "subwoofers" -> subwoofer(table)
            "amplifiers" -> amplifier(table)
            "speakers" -> if (table["Type"].orEmpty().contains("tweeter", ignoreCase = true)) tweeter(variant, table) else speaker(table)
            "empty-subwoofer-enclosures" -> enclosure(variant, table)
            "amplifier-wiring-kits" -> wiringKit(table)
            else -> skip("${variant.category} aren't listed")
        }
        val path = variant.productPath ?: variant.path ?: skip("no page link")
        return Product(
            id = productId("skar", variant.sku),
            brand = name,
            model = variant.sku,
            priceCents = cents(variant.price ?: skip("no price")),
            sourceUrl = SITE + path.replace(" ", "%20"),
            imageUrl = variant.image?.url,
            specs = specs,
            rating = rating,
        )
    }

    private fun subwoofer(table: SpecTable): SubwooferSpecs {
        val coils = voiceCoils(table["Voice Coil Impedance"]) ?: skip("no voice coil spec")
        return SubwooferSpecs(
            sizeInches = subSize(table["Size"]) ?: skip("no whole-inch size"),
            rmsWatts = watts(table["RMS Power"]) ?: skip("no RMS rating"),
            voiceCoils = coils.count,
            ohmsPerCoil = coils.ohms,
            mountingDepthInches = inches(table["Mounting Depth"]),
            sealedCuFt = cubicFeet(table["Recommended Sealed Volume"]),
            portedCuFt = cubicFeet(table["Recommended Ported Volume"]),
        )
    }

    private fun amplifier(table: SpecTable) = AmplifierSpecs(
        channels = table["Output Channels"]?.toIntOrNull() ?: skip("no channel count"),
        ampClass = classField(table["Class"]),
        ratings = table.ratings().ifEmpty { skip("no RMS ratings") },
        fuseAmps = amps(table["Fuse Rating"]),
    )

    private fun speaker(table: SpecTable): SpeakerSpecs {
        val kind = speakerKind(table["Type"]) ?: skip("not a coaxial, component or midrange speaker")
        return SpeakerSpecs(
            size = speakerSize(table["Speaker Size", "Size"]) ?: skip("size not listed"),
            kind = kind,
            rmsWatts = wattsPerSpeaker(table["RMS Power"]) ?: skip("no RMS rating"),
            ohms = ohms(table["Voice Coil Impedance"]) ?: skip("no impedance"),
            sensitivityDb = number(table["Sensitivity"]),
            mountingDepthInches = inches(table["Mounting Depth"]),
            soldSingly = soldSingly(table) ?: if (kind == SpeakerKind.Midrange) skip(NOT_SINGLE_OR_PAIR) else false,
        )
    }

    private fun tweeter(variant: SkarVariant, table: SpecTable) = TweeterSpecs(
        kind = tweeterKind(table["Type"]) ?: tweeterKind(variant.displayTitle) ?: skip("tweeter type not stated"),
        sizeInches = inches(table["Speaker Size", "Size"]) ?: inches(variant.displayTitle) ?: skip("size not listed"),
        rmsWatts = watts(table["RMS Power"]) ?: skip("no RMS rating"),
        ohms = ohms(table["Voice Coil Impedance"]) ?: skip("no impedance"),
        sensitivityDb = number(table["Sensitivity"]),
        soldSingly = soldSingly(table) ?: soldSingly(variant.displayTitle) ?: skip(NOT_SINGLE_OR_PAIR),
    )

    /** "Sold As: Single Unit", or "Sold As Pair: No". */
    private fun soldSingly(table: SpecTable): Boolean? =
        soldSingly(table["Sold As"]) ?: when (table["Sold As Pair"]?.trim()?.lowercase()) {
            "no" -> true
            "yes" -> false
            else -> null
        }

    /** Skar's "Length" is the side to side size; a wedge also lists its top depth, so the deeper of the two counts. */
    private fun enclosure(variant: SkarVariant, table: SpecTable) = EnclosureSpecs(
        subSizeInches = subSize(table["Subwoofer Size"]) ?: skip("no sub size"),
        subCount = table["Fits How Many Subs", "Qty of Subwoofers"]?.toIntOrNull() ?: skip("no sub count"),
        boxType = boxType(table["Enclosure Type"]) ?: skip("box type not stated"),
        netCuFt = cubicFeet(table["Total Box Volume", "Internal Air Space of Enclosure"]) ?: skip("no box volume"),
        tuningHz = hertz(table["Tuning Frequency of Enclosure"]),
        mountingDepthInches = inches(table["Subwoofer Maximum Mounting Depth"]),
        widthInches = inches(table["Length"]),
        heightInches = inches(table["Height"]),
        depthInches = listOfNotNull(inches(table["Depth"]), inches(table["Depth 2 (Top) - Front to Back"])).maxOrNull(),
        material = boxMaterial(table["Material Type"]),
        shape = boxShape("${table["Subwoofer Direction"].orEmpty()} ${variant.displayTitle.orEmpty()}"),
        vehicle = if (table["Fitment Type"].orEmpty().contains("vehicle", ignoreCase = true)) vehicleIn(variant.displayTitle) else null,
    )

    /** "VS-2X12GM-2019-UP | 2019-Up Chevy Silverado Crew Cab Dual 12\" …" → the words before the sub count. */
    private fun vehicleIn(title: String?): String? =
        title?.substringAfter('|')?.split(Regex("""\b(?:single|dual|triple|quad)\b|\d\s*x\s*\d""", IGNORE_CASE))?.first()
            ?.trim()?.trim('-', '|')?.removeSuffix("Compatible")?.trim()?.takeIf { it.length >= 4 }

    private fun wiringKit(table: SpecTable): PartSpecs {
        val gauge = gauge(table["Wiring Size"]) ?: skip("no wire gauge")
        val material = wireMaterial(table["Wiring Type"]) ?: skip("wire material not stated")
        if (material == WireMaterial.Cca) skip(CCA_LEFT_OUT)
        if (table["Type"].orEmpty().contains("big 3", ignoreCase = true)) {
            return Big3KitSpecs(
                gauge = gauge,
                material = material,
                powerCableFeet = feet(table["Power Wire Length"]) ?: skip("no power cable length"),
                groundCableFeet = feet(table["Ground Wire Length"]) ?: skip("no ground cable length"),
            )
        }
        return WiringKitSpecs(
            powerGauge = gauge,
            material = material,
            fuseAmps = amps(table["Fuse Rating"]) ?: skip("no fuse rating"),
            powerLengthFeet = feet(table["Power Wire Length"]),
        )
    }

    /** All the rows of the spec tab and the box-info tab in one table. */
    private fun SkarVariant.specTable(): SpecTable {
        val rows = mutableListOf<Pair<String, String>>()
        for (field in metafields) {
            val groups = (field.value as? JsonObject)?.values?.filterIsInstance<JsonArray>()?.flatten().orEmpty()
            for (group in groups) {
                val table = (group as? JsonObject)?.get("table") as? JsonObject ?: continue
                table.forEach { (label, value) -> (value as? JsonPrimitive)?.contentOrNull?.let { rows += label to it } }
            }
        }
        return SpecTable(rows)
    }

    private companion object {
        const val NOT_SINGLE_OR_PAIR = "doesn't say if it's sold single or in pairs"
        const val SITE = "https://www.skaraudio.com"

        // Sitemap handles worth opening. Each page also lists the rest of its series.
        val WANTED = listOf(
            "car-subwoofer", "car-amplifier", "coaxial", "component-speaker", "mid-range",
            "oem-replacement", "subwoofer-enclosure", "sub-enclosure", "subwoofer-box", "wiring-kit",
        )
        val UNWANTED = listOf("loaded", "bndle", "package", "marine")
    }
}

@Serializable
private class NextData(val props: NextProps)

@Serializable
private class NextProps(val pageProps: NextPageProps)

@Serializable
private class NextPageProps(val product: SkarProduct? = null, val reviewsFromDb: SkarReviews? = null)

@Serializable
private class SkarReviews(val count: Int? = null, val avgRating: Double? = null)

@Serializable
private class SkarProduct(val variants: List<SkarVariant> = emptyList())

@Serializable
private class SkarVariant(
    val sku: String,
    /** The listing's name, like "TX-T | 1-Inch 120 Watt Elite Series Silk Dome Tweeters (Pair)". */
    val displayTitle: String? = null,
    val category: String? = null,
    val productPath: String? = null,
    val path: String? = null,
    @SerialName("site_handle") val siteHandle: String? = null,
    val price: Double? = null,
    val currentlyInStock: Boolean = false,
    val isDiscontinued: Boolean = false,
    val image: SkarImage? = null,
    val metafields: List<SkarMetafield> = emptyList(),
)

@Serializable
private class SkarImage(val url: String)

@Serializable
private class SkarMetafield(val key: String, val value: JsonElement? = null)

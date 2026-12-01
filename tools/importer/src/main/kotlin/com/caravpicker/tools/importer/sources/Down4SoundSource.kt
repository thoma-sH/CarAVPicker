package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.BatterySpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.BoxType
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.StoreRating
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.core.domain.WireMaterial
import com.caravpicker.core.domain.WireSpecs
import com.caravpicker.core.domain.WireUse
import com.caravpicker.core.domain.WiringKitSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.SpecTable
import com.caravpicker.tools.importer.ampClass
import com.caravpicker.tools.importer.ampClassInModel
import com.caravpicker.tools.importer.ampRatings
import com.caravpicker.tools.importer.amps
import com.caravpicker.tools.importer.boxMaterial
import com.caravpicker.tools.importer.boxSizeInRow
import com.caravpicker.tools.importer.boxType
import com.caravpicker.tools.importer.cableFeet
import com.caravpicker.tools.importer.cents
import com.caravpicker.tools.importer.channelCount
import com.caravpicker.tools.importer.cubicFeet
import com.caravpicker.tools.importer.fuseRatings
import com.caravpicker.tools.importer.gauge
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.labeledBoxSize
import com.caravpicker.tools.importer.ldRating
import com.caravpicker.tools.importer.number
import com.caravpicker.tools.importer.ohms
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.portArea
import com.caravpicker.tools.importer.powerSpecs
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.ratingsInText
import com.caravpicker.tools.importer.requireOfc
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.soldSingly
import com.caravpicker.tools.importer.soldSinglyInText
import com.caravpicker.tools.importer.speakerKind
import com.caravpicker.tools.importer.speakerSize
import com.caravpicker.tools.importer.subCount
import com.caravpicker.tools.importer.subSize
import com.caravpicker.tools.importer.storeJson
import com.caravpicker.tools.importer.trimmed
import com.caravpicker.tools.importer.tweeterKind
import com.caravpicker.tools.importer.voiceCoils
import com.caravpicker.tools.importer.watts
import com.caravpicker.tools.importer.wattsPerSpeaker
import com.caravpicker.tools.importer.wireUse
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * Down4Sound's shop lists its own amps, subwoofers, Pro-Fab boxes, Big 3 kits, wiring kits, wire
 * by the foot, pro audio mids and tweeters, plus its batteries, fuses, fuse holders, distribution
 * blocks and terminals.
 * Each color is its own page, so the importer opens one page per model, trying the next color
 * when one is sold out. Speaker specs sit in the page's "Additional Information" rows.
 */
class Down4SoundSource : Source {
    override val name = "Down4Sound"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (colors in productUrls(http).groupBy(::modelKey).values) {
            // A speaker sold both ways is listed twice; the pair comes first.
            val tried = colors.sortedByDescending { "-pair" in it }
            result.add(tried.first().removePrefix("$SITE/").trim('/')) {
                val listing = tried.asSequence().take(COLORS_TRIED).map { listingAt(http, it) }.firstOrNull { it.inStock }
                    ?: skip("out of stock")
                product(listing)
            }
        }
        return result
    }

    private fun productUrls(http: Http): List<String> {
        val sitemaps = Regex("""<loc>([^<]*type=products[^<]*)</loc>""").findAll(http.get("$SITE/xmlsitemap.php"))
            .map { it.groupValues[1].replace("&amp;", "&") }
        return sitemaps.flatMap { Regex("""<loc>([^<]+)</loc>""").findAll(http.get(it)).map { match -> match.groupValues[1] } }
            .filter { url ->
                val slug = url.removePrefix("$SITE/").lowercase()
                val ownBrand = slug.startsWith("down4sound-") || slug.startsWith("d4s-")
                val wanted = WANTED.any { it in slug } || SPEAKER_CODE.containsMatchIn(slug) ||
                    ("subwoofer" in slug && !isBox(slug) && NOT_SUBS.none { it in slug }) ||
                    (SPEAKERS.any { it in slug } && NOT_SPEAKERS.none { it in slug })
                // Some prefab box pages don't start with the brand ("2-15-inch-diy-subwoofer-box-flatpack-kit").
                (ownBrand && wanted || isBox(slug) || isPowerPart(slug)) && UNWANTED.none { it in slug }
            }
            .distinct()
            .toList()
    }

    private fun listingAt(http: Http, url: String): Listing {
        val page = Jsoup.parse(http.get(url))
        val ld = page.select("script[type=application/ld+json]").asSequence()
            .mapNotNull { runCatching { storeJson.parseToJsonElement(it.data()) }.getOrNull() as? JsonObject }
            .firstOrNull { (it["@type"] as? JsonPrimitive)?.content == "Product" && "offers" in it }
            ?: skip("no product data on the page")
        val product = runCatching { storeJson.decodeFromJsonElement(LdProduct.serializer(), ld) }
            .getOrElse { skip("unreadable product data") }
        val offer = product.offers ?: skip("no price")
        val image = when (val image = product.image) {
            is JsonArray -> (image.firstOrNull() as? JsonPrimitive)?.content
            is JsonPrimitive -> image.content
            else -> null
        }
        return Listing(
            url = url,
            name = product.name,
            code = modelCode(product.mpn ?: product.sku ?: skip("no part number")),
            text = plainText(product.description),
            priceCents = cents(offer.price?.content?.toDoubleOrNull() ?: skip("no price")),
            inStock = offer.availability.orEmpty().endsWith("InStock"),
            imageUrl = image?.replace(Regex("/stencil/[^/]+/"), "/stencil/600x600/"),
            rating = ldRating(product.aggregateRating as? JsonObject),
            cartId = page.selectFirst("input[name=product_id]")?.attr("value")?.takeIf { it.isNotBlank() },
            cartOptions = requiredChoices(page),
            // The page's description tab has the whole text; the product data stops at 4,000 characters.
            description = page.selectFirst("#tab-description")?.text().orEmpty(),
            fields = SpecTable(
                page.select("tr").mapNotNull { row ->
                    val label = row.selectFirst(".productView-info-name")?.text() ?: return@mapNotNull null
                    label to (row.selectFirst(".productView-info-value")?.text() ?: return@mapNotNull null)
                },
            ),
        )
    }

    private fun product(listing: Listing): Product {
        val speakerType = listing.fields["Speaker Type"].orEmpty()
        val category = listing.fields["Category Type"].orEmpty().lowercase()
        val slug = listing.url.lowercase()
        val isWire = "BY THE FOOT" in listing.name.uppercase()
        val isSpeaker = !isWire && speakerType.isNotEmpty() || "speaker" in category || "tweeter" in category || SPEAKER_CODE.containsMatchIn(slug) ||
            "super-horn" in slug
        val power = isPowerPart(slug)
        val specs: PartSpecs = when {
            power -> powerSpecs(listing.name, listing.text)
            isWire -> wire(listing)
            isBox(slug) -> enclosure(listing)
            "subwoofer" in slug && !isSpeaker -> subwoofer(listing)
            isSpeaker && Regex("""tweeter|horn""", IGNORE_CASE).containsMatchIn("$speakerType ${listing.name}") -> tweeter(listing)
            isSpeaker -> speaker(listing)
            "BIG 3" in listing.name.uppercase() -> big3Kit(listing)
            "KIT" in listing.name.uppercase() -> wiringKit(listing)
            else -> amplifier(listing)
        }
        val model = when {
            power -> powerModel(listing, specs)
            isSpeaker -> speakerModel(listing, specs)
            isWire -> wireModel(listing)
            else -> listing.code
        }
        return Product(
            id = productId("down4sound", model),
            brand = name,
            model = model,
            priceCents = listing.priceCents,
            sourceUrl = listing.url,
            imageUrl = listing.imageUrl,
            specs = specs,
            rating = listing.rating,
            // A part with a choice the shopper has to make, like an LED color, links to its page instead.
            cartId = listing.cartId.takeIf { listing.cartOptions != null },
            cartOptions = listing.cartOptions.orEmpty(),
        )
    }

    /**
     * The cart only takes a part once every required option is chosen. Most of them have a plain
     * answer, like "NO SIGNATURE" or an option that's already selected; null when one is a real
     * choice, like a color or a shirt size.
     */
    private fun requiredChoices(page: Document): Map<String, String>? {
        val choices = mutableMapOf<String, String>()
        for (select in page.select("select[name^=attribute][required]")) {
            val options = select.select("option").filter { it.attr("value").isNotBlank() }
            val pick = options.firstOrNull { it.hasAttr("selected") }
                ?: options.firstOrNull { NO_CHOICE.containsMatchIn(it.text()) }
                ?: options.singleOrNull()
                ?: return null
            choices[select.attr("name")] = pick.attr("value")
        }
        for ((field, radios) in page.select("input[type=radio][name^=attribute][required]").groupBy { it.attr("name") }) {
            val pick = radios.firstOrNull { it.hasAttr("checked") }
                ?: radios.firstOrNull { NO_CHOICE.containsMatchIn(page.selectFirst("label[for=${it.id()}]")?.text().orEmpty()) }
                ?: radios.singleOrNull()
                ?: return null
            choices[field] = pick.attr("value")
        }
        return choices
    }

    private fun amplifier(listing: Listing): AmplifierSpecs {
        val found = ratingsInText(listing.text)
        val channels = channelCount(listing.name) ?: found.mapNotNull { it.channels }.distinct().singleOrNull()
            ?: 1.takeIf { Regex("""\bmonoblock\b""", IGNORE_CASE).containsMatchIn(listing.text) }
            ?: skip("no channel count")
        val ratings = ampRatings(found, channels) ?: skip("two different ratings for one load")
        return AmplifierSpecs(
            channels = channels,
            ampClass = ampClass("${listing.name} ${listing.text}") ?: ampClassInModel(listing.code),
            ratings = ratings.ifEmpty { skip("no RMS ratings") },
            fuseAmps = Regex("""fuse rating:?\s*([^.]{0,40})""", IGNORE_CASE).find(listing.text)?.let { amps(it.groupValues[1]) },
        )
    }

    /**
     * Speaker pages name the model in their own row, without the "SINGLE" or "PAIR" of the part
     * number. Some rows hold a stock code like "PRO80NEO0008"; then the title's name is used,
     * "Hexicone NEO Hexipro 80 CS8", with the impedance so the 4 and 8 ohm versions stay apart.
     */
    private fun speakerModel(listing: Listing, specs: PartSpecs): String {
        val model = listing.fields["Model"] ?: listing.code
        val ohms = (specs as? SpeakerSpecs)?.ohms ?: (specs as? TweeterSpecs)?.ohms ?: return model
        if (model.any(Char::isDigit) && !model.matches(Regex("""[A-Z]+\d+[A-Z]+\d{4}"""))) return model
        val name = listing.name.split('|').getOrNull(1)?.substringBefore(" - ")?.replace("ALL SZN", "")?.trim()
            ?.takeIf { model.any(Char::isDigit) } ?: model
        val words = name.split(' ').filter { it.isNotBlank() }.joinToString(" ") { word ->
            if (word.length > 3 && word.all(Char::isLetter)) word.lowercase().replaceFirstChar(Char::uppercase) else word
        }
        return "$words ${trimmed(ohms)} Ohm"
    }

    private fun speaker(listing: Listing): SpeakerSpecs {
        val fields = listing.fields
        val kind = speakerKind(fields["Speaker Type"]) ?: speakerKind(listing.name) ?: speakerKind(listing.description.take(400))
            ?: skip("not a coaxial, component or midrange speaker")
        return SpeakerSpecs(
            size = speakerSize(fields["Speaker Size"]) ?: speakerSize(listing.name) ?: skip("size not listed"),
            kind = kind,
            rmsWatts = wattsPerSpeaker(fields["RMS Power"]) ?: wattsPerSpeaker(listing.name) ?: skip("no RMS rating"),
            ohms = ohms(fields["Speaker Ohm"]) ?: ohms(listing.name) ?: impedanceIn(listing.description) ?: skip("no impedance"),
            soldSingly = soldSingly(fields["Quantity"]) ?: soldSingly(listing.name) ?: soldSinglyInText(listing.description)
                ?: if (kind == SpeakerKind.Midrange) skip(NOT_SINGLE_OR_PAIR) else false,
        )
    }

    private fun tweeter(listing: Listing): TweeterSpecs {
        val fields = listing.fields
        return TweeterSpecs(
            kind = tweeterKind(fields["Speaker Type"]) ?: tweeterKind(listing.name) ?: skip("tweeter type not stated"),
            sizeInches = inches(fields["Speaker Size"]) ?: inches(listing.name) ?: skip("size not listed"),
            rmsWatts = watts(fields["RMS Power"]) ?: watts(listing.name) ?: skip("no RMS rating"),
            ohms = ohms(fields["Speaker Ohm"]) ?: ohms(listing.name) ?: impedanceIn(listing.description) ?: skip("no impedance"),
            soldSingly = soldSingly(fields["Quantity"]) ?: soldSingly(listing.name) ?: soldSinglyInText(listing.description)
                ?: skip(NOT_SINGLE_OR_PAIR),
        )
    }

    /** "Impedance: 4", which some speaker pages write without the word ohm. */
    private fun impedanceIn(text: String): Double? =
        Regex("""impedance\s*:?\s*(\d+(?:\.\d+)?)""", IGNORE_CASE).find(text)?.groupValues?.get(1)?.toDouble()

    /** "DVX 12\" SUBWOOFER | D4 | 1700W RMS", with the recommended boxes in the description. */
    private fun subwoofer(listing: Listing): SubwooferSpecs {
        val text = listing.description
        val coils = voiceCoils(listing.name) ?: voiceCoils(Regex("""(?:dual|single)\s+\d+-?\s*ohm""", IGNORE_CASE).find(text)?.value)
            ?: skip("no voice coil spec")
        return SubwooferSpecs(
            sizeInches = subSize(listing.name) ?: skip("no whole-inch size"),
            rmsWatts = watts(Regex("""\d[\d,]*\s*w\s*rms""", IGNORE_CASE).find(listing.name)?.value) ?: skip("no RMS rating"),
            voiceCoils = coils.count,
            ohmsPerCoil = coils.ohms,
            mountingDepthInches = inches(Regex("""mounting depth\s*:?\s*[\d.]+\s*(?:"|”|in)""", IGNORE_CASE).find(text)?.value),
            sealedCuFt = cubicFeet(Regex("""sealed enclosure\s*:?\s*volume\s*:?\s*[\d.]+\s*cubic\s*feet""", IGNORE_CASE).find(text)?.value),
            portedCuFt = cubicFeet(Regex("""ported enclosure\s*:?\s*volume\s*:?\s*[\d.]+\s*cubic\s*feet""", IGNORE_CASE).find(text)?.value),
        )
    }

    /**
     * Pro-Fab boxes write their specs many ways: "4.0 Cube Dual 12\" Enclosure", "3.71 cubes after
     * displacement", "Net Airspace (After Displacements): 0.98 cubic feet". Gross volumes are
     * left out. The page address has the layout ("2-12-sub-box", "4x-8-inch", "dual-12-inch").
     */
    private fun enclosure(listing: Listing): EnclosureSpecs {
        val slug = listing.url.lowercase()
        val text = listing.description
        val layout = BOX_LAYOUTS.firstNotNullOfOrNull { it.find(slug) } ?: skip("no sub count and size")
        val beforePort = text.split(Regex("""port size""", IGNORE_CASE)).first()
        val listed = Regex("""l\s*x\s*w\s*x\s*h""", IGNORE_CASE).find(beforePort)
        val size = if (listed != null) boxSizeInRow(beforePort.substring(listed.range.last + 1), lengthWidthHeight = true)
        else labeledBoxSize(beforePort) ?: boxSizeInRow(beforePort)
        return EnclosureSpecs(
            subSizeInches = subSize(layout.groupValues[2] + "\"") ?: skip("no whole-inch sub size"),
            subCount = layout.groupValues[1].toIntOrNull() ?: subCount(layout.groupValues[1]) ?: skip("no sub count"),
            boxType = boxType("$slug ${listing.name}") ?: if ("port" in slug) BoxType.Ported else skip("box type not stated"),
            netCuFt = BOX_VOLUME.find(text)?.groupValues?.get(1)?.toDouble() ?: skip("no net volume"),
            tuningHz = BOX_TUNING.find(text)?.let { (it.groupValues[1].ifEmpty { it.groupValues[2] }).toDouble() },
            portAreaSqIn = portArea(text),
            mountingDepthInches = number(Regex("""mounting depth\s*[-:]?\s*\d+(?:\.\d+)?""", IGNORE_CASE).find(text)?.value),
            widthInches = size?.width,
            heightInches = size?.height,
            depthInches = size?.depth,
            material = boxMaterial(text),
            vehicle = Regex("""compatibility\s*:\s*(\d{4}\s*-\s*\d{4}[^.:]{3,40}?cab)""", IGNORE_CASE).find(text)?.groupValues?.get(1)
                ?: if (Regex("""gm|chevy""").containsMatchIn(slug) && "cab" in slug) "GM/Chevy ${if ("crew" in slug) "crew" else "extended"} cab" else null,
        )
    }

    private fun big3Kit(listing: Listing): Big3KitSpecs {
        requireOfc(listing.name)
        return Big3KitSpecs(
            gauge = gauge(listing.name) ?: gauge(listing.text) ?: skip("no wire gauge"),
            material = WireMaterial.Ofc,
            powerCableFeet = cableFeet(listing.text, "power") ?: skip("no power cable length"),
            groundCableFeet = cableFeet(listing.text, "ground") ?: skip("no ground cable length"),
        )
    }

    private fun wiringKit(listing: Listing): WiringKitSpecs {
        requireOfc(listing.name)
        val fuses = fuseRatings(listing.text)
        return WiringKitSpecs(
            powerGauge = gauge(listing.name) ?: gauge(listing.text) ?: skip("no wire gauge"),
            material = WireMaterial.Ofc,
            fuseAmps = fuses.singleOrNull() ?: skip(if (fuses.isEmpty()) "no fuse rating" else "names two different fuses"),
            powerLengthFeet = cableFeet(listing.text, "power"),
        )
    }

    /** "DOWN4SOUND | 1/0 TINNED OFC WIRE (BLUE) | BY THE FOOT", "14G OFC SPEAKER WIRE", "16 GAUGE TINNED OFC PRIMARY WIRE". */
    private fun wire(listing: Listing): WireSpecs {
        requireOfc(listing.name)
        val gauge = gauge(listing.name) ?: skip("no wire gauge")
        return WireSpecs(
            gauge = gauge,
            // Plain "OFC wire" 8 gauge or thicker is power and ground wire.
            use = wireUse(listing.name) ?: if (gauge <= 8) WireUse.PowerGround else skip("wire use not stated"),
            tinned = "TINNED" in listing.name.uppercase(),
        )
    }

    /** "DOWN4SOUND | 1/0 TINNED OFC WIRE (BLUE) | BY THE FOOT" → "1/0 Tinned OFC Wire", without the color. */
    private fun wireModel(listing: Listing): String {
        val middle = listing.name.split('|').getOrNull(1) ?: return listing.code
        return middle.replace(Regex("""\(.*?\)"""), "").split(' ')
            .filter { it.isNotBlank() && it.lowercase() !in COLOR_WORDS }
            .joinToString(" ") { word -> if (word.length > 3 && word.all(Char::isLetter)) word.lowercase().replaceFirstChar(Char::uppercase) else word }
    }

    /**
     * "DOWN4SOUND | ANL 2 WAY FUSE HOLDER" → "ANL 2 Way Fuse Holder". A fuse page's range of ratings,
     * like "( 150A - 500A )", and the "- EACH" of single terminals come off. A battery keeps only
     * its name: "D4S LTO 6.0 - 12V LITHIUM BATTERY" → "D4S LTO 6.0".
     */
    private fun powerModel(listing: Listing, specs: PartSpecs): String {
        var name = listing.name.split('|').drop(1).joinToString(" ")
            .replace(Regex("""\(\s*\d+\s*[aw]?\s*-\s*\d+\s*[aw]\s*\)""", IGNORE_CASE), "")
            .replace(Regex("""-\s*each\b""", IGNORE_CASE), "")
            .replace("(", "").replace(")", "")
        if (specs is BatterySpecs) name = name.trim().substringBefore(" - ")
        return name.split(' ').filter { it.isNotBlank() && it != "-" }.joinToString(" ") { word ->
            val plainWord = word.length > 2 && word.all { it.isLetter() || it == '-' }
            if (plainWord && word !in ACRONYMS) word.lowercase().replaceFirstChar(Char::uppercase) else word
        }
    }

    private class Listing(
        val url: String,
        val name: String,
        val code: String,
        val text: String,
        val priceCents: Int,
        val inStock: Boolean,
        val imageUrl: String?,
        val rating: StoreRating?,
        val cartId: String?,
        val cartOptions: Map<String, String>?,
        val description: String,
        val fields: SpecTable,
    )

    private companion object {
        const val SITE = "https://www.down4soundshop.com"
        const val COLORS_TRIED = 3
        const val NOT_SINGLE_OR_PAIR = "doesn't say if it's sold single or in pairs"
        val NO_CHOICE = Regex("""^\s*(?:no|none)\b""", IGNORE_CASE)
        val WANTED = listOf("amplifier", "big-3", "install-kit", "by-the-foot")
        val UNWANTED = listOf("pigtail", "fan", "tuning", "used", "bass-max", "diaphragm")

        // D4S's own power and install parts. Some pages put the brand mid-slug, like
        // "4-spot-d4s-battery-distro-block". Chargers, power supplies and battery buss bars are left out.
        val POWER_PARTS = listOf("battery", "fuse", "distribution-block", "distro-block", "ring-terminal", "ferrules", "heat-shrink")
        val NOT_POWER_PARTS = listOf("charger", "power-supply", "isolator", "buss-bar", "monitoring")
        val ACRONYMS = setOf("ANL", "AWG", "SAE", "LTO", "LED")

        fun isPowerPart(slug: String): Boolean {
            val ownBrand = "down4sound-" in slug || "d4s-" in slug || "down-4-sound" in slug
            return ownBrand && POWER_PARTS.any { it in slug } && NOT_POWER_PARTS.none { it in slug }
        }

        // Pro audio mids whose pages are named by part number, like "D4S-MND654".
        val SPEAKER_CODE = Regex("""^d4s-(?:mnd|mrn|pro|sf)\d""")
        val NOT_SUBS = listOf("recone", "gasket", "terminal", "knob", "grill", "ring", "cover", "dust-cap", "spacer")

        // Prefab boxes. The made-to-order kerf boxes have the volume and tuning as options, so they're left out.
        val BOXES = listOf("sub-box", "subwoofer-box", "subwoofer-enclosure", "pro-fab")
        val NOT_BOXES = listOf("custom-kerf", "please-read", "design", "loaded")

        fun isBox(slug: String) = BOXES.any { it in slug } && NOT_BOXES.none { it in slug }

        val BOX_LAYOUTS = listOf(
            Regex("""\b(\d)x-(\d+)-inch"""),
            Regex("""\b(single|dual|triple|quad)-(\d+)\b"""),
            Regex("""\b(\d)-(\d+)-(?:sub-box|inch|team)"""),
        )

        // A volume that isn't followed by "gross" within a few words.
        val BOX_VOLUME = Regex("""(\d*\.?\d+)\s*(?:cubes?|cubic\s*f(?:ee|oo)t|cu\.?\s*ft|ft3)\b(?![^.]{0,12}gross)""", IGNORE_CASE)
        val BOX_TUNING = Regex("""tun\w*[^.\d]{0,40}?(\d+(?:\.\d+)?)\s*hz|(\d+(?:\.\d+)?)\s*hz\s*tuning""", IGNORE_CASE)

        // Speaker pages, minus the pods, wire, recone kits and other accessories that share the words.
        val SPEAKERS = listOf("speaker", "tweeter", "midrange", "mid-range", "pro-audio")
        val NOT_SPEAKERS = listOf(
            "pod", "speaker-wire", "speaker-box", "recone", "crossover", "bass-blocker", "portable", "bt-speaker", "marine",
            "grill", "adapter", "baffle", "spacer", "terminal",
        )
        val COLOR_WORDS = setOf(
            "black", "white", "silver", "gloss", "blue", "green", "red", "orange", "purple", "teal", "gray", "grey", "yellow",
            "camo", "pink", "titanium", "mexican", "lime", "clear", "elite", "dip", "power", "ground",
            "pair", "single",
        )

        /** The page address without its color words, so all colors of one model group together. */
        fun modelKey(url: String): String = url.lowercase().split('-', '/').filterNot { it in COLOR_WORDS }.joinToString("-")

        /** "JP23V2-BKG" → "JP23V2", "D4S-BIG3OFC-RDBK" → "BIG3OFC": the color code comes off. */
        fun modelCode(partNumber: String): String =
            partNumber.trim('-', ' ').removePrefix("D4S-").replace(Regex("-[A-Z]{1,5}$"), "")
    }
}

@Serializable
private class LdProduct(
    val name: String = "",
    val sku: String? = null,
    val mpn: String? = null,
    val description: String = "",
    val image: JsonElement? = null,
    val offers: LdOffer? = null,
    val aggregateRating: JsonElement? = null,
)

@Serializable
private class LdOffer(val price: JsonPrimitive? = null, val availability: String? = null)

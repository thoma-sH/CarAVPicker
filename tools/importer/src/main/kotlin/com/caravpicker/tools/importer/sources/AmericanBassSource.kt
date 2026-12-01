package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AmpClass
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.BatterySpecs
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.PowerRating
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.tools.importer.AMP_LOADS
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.SpecTable
import com.caravpicker.tools.importer.VoiceCoils
import com.caravpicker.tools.importer.ampClass
import com.caravpicker.tools.importer.ampHours
import com.caravpicker.tools.importer.amps
import com.caravpicker.tools.importer.batteryChemistry
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.number
import com.caravpicker.tools.importer.ohms
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.soldSingly
import com.caravpicker.tools.importer.speakerSize
import com.caravpicker.tools.importer.tableRows
import com.caravpicker.tools.importer.tweeterKind
import com.caravpicker.tools.importer.variantUrl
import com.caravpicker.tools.importer.watts
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * American Bass makes subwoofers, speakers, tweeters, batteries and amps, including its VFL amp line. Each product
 * description ends in a spec table. A sub's title says the coils ("Dual Voice Coil 1 Ohm or 2 Ohm")
 * and each variant is one impedance. The store also resells Basshead Supply boxes, which come
 * from Basshead itself, so only American Bass and VFL products are read.
 */
class AmericanBassSource : Source {
    override val name = "American Bass"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(STORE)) {
            if (product.vendor !in VENDORS) continue
            val category = when (product.productType) {
                "Subwoofer" -> PartCategory.Subwoofer
                "Amplifiers" -> PartCategory.Amplifier
                "Tweeters" -> PartCategory.Tweeter
                "Full Range Speakers", "Midrange Speakers" -> PartCategory.Speaker
                "Batteries" -> PartCategory.Battery
                else -> continue
            }
            for (variant in product.variants) {
                val item = "${product.title.take(40)} (${variant.title})"
                if (!variant.available) {
                    result.skip(item, "out of stock")
                    continue
                }
                result.add(item) { part(product, variant, category) }
            }
        }
        return result
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, category: PartCategory): Product {
        val table = SpecTable(tableRows(product.bodyHtml))
        if (table.isEmpty) skip("no spec table")
        val model: String
        val specs: PartSpecs
        when (category) {
            PartCategory.Subwoofer -> {
                val sub = subwoofer(product, variant, table)
                model = subModel(product.title, sub)
                specs = sub
            }
            PartCategory.Amplifier -> {
                model = ampModel(product.title)
                specs = amplifier(product, model, table)
            }
            PartCategory.Speaker -> {
                // "Falcon Series 8" Midrange Speaker | 300 Watts" → "Falcon Series 8 Midrange".
                model = product.title.substringBefore("|").replace(Regex("""["″”]|\s*(?:Car )?Speakers?\s*$"""), "").trim()
                specs = speaker(product, table)
            }
            PartCategory.Battery -> {
                // "ST-750 American Bass Audio Stealth 750 | 75Ah AGM Battery | ..." → "ST-750".
                model = product.title.substringBefore(' ')
                specs = BatterySpecs(
                    chemistry = batteryChemistry(product.title) ?: skip("battery chemistry not stated"),
                    ampHours = ampHours(product.title) ?: skip("amp hours not stated"),
                )
            }
            else -> {
                model = speakerModelName(product.title) ?: skip("no model code in the title")
                specs = tweeter(product, table)
            }
        }
        return Product(
            id = productId("american-bass", model),
            brand = name,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.variantUrl(STORE, variant),
            imageUrl = product.photoUrl(variant),
            specs = specs,
            cartId = variant.id.toString(),
        )
    }

    private fun subwoofer(product: ShopifyProduct, variant: ShopifyVariant, table: SpecTable): SubwooferSpecs {
        if (product.title.contains("enclosure", ignoreCase = true)) skip("loaded enclosure")
        val coils = when {
            product.title.contains("dual voice coil", ignoreCase = true) -> 2
            product.title.contains("single voice coil", ignoreCase = true) -> 1
            else -> skip("no voice coil spec")
        }
        // A variant is either one impedance ("2 Ohm") or a production run ("Version 2") that keeps the title's.
        val ohmsPerCoil = ohms(variant.title) ?: ohms(product.title) ?: skip("no impedance")
        return SubwooferSpecs(
            sizeInches = SUB_TITLE.find(product.title)?.groupValues?.get(2)?.toInt() ?: skip("no whole-inch size"),
            rmsWatts = watts(table["RMS POWER"]) ?: skip("no RMS rating"),
            voiceCoils = coils,
            ohmsPerCoil = ohmsPerCoil,
            mountingDepthInches = number(table["MOUNTING DEPTH (IN)"]),
            portedCuFt = number(table["PORTED BOX (FT 3 )", "PORTED BOX (FT3)", "PORTED BOX (FT³)"]),
        )
    }

    /** "HD Velocity 12\" Car Subwoofer | ..." with dual 1 ohm coils → "HD Velocity 12 D1". */
    private fun subModel(title: String, sub: SubwooferSpecs): String {
        val series = SUB_TITLE.find(title)?.groupValues?.get(1)?.trim() ?: skip("no series name")
        return "$series ${sub.sizeInches} ${VoiceCoils(sub.voiceCoils, sub.ohmsPerCoil).code}"
    }

    /** "American Bass Godfather 3000.1 Class AB ..." → "Godfather 3000.1", "VFL REBEL-900.4 Class D ..." → "VFL REBEL-900.4". */
    private fun ampModel(title: String): String {
        val match = Regex("""^(?:American Bass\s+)?(.+?)\s+(?:Class|Amplifier|Multichannel|Digital|Car Amplifier|Amp)\b""", IGNORE_CASE)
            .find(title) ?: skip("no model in the title")
        return match.groupValues[1].replace(Regex("""\s+"""), " ")
    }

    /**
     * Ratings are rows like "RMS POWER @ 2 OHM" = "3400W x 1" or "4OHM RMS POWER" = "220W x 4".
     * Rows for bridged or linked use, and rows for another channel count, are left out.
     */
    private fun amplifier(product: ShopifyProduct, model: String, table: SpecTable): AmplifierSpecs {
        val channels = Regex("""\.(\d)""").find(model)?.groupValues?.get(1)?.toInt()
            ?: product.tags.firstNotNullOfOrNull { Regex("""^Channel_(\d) Channel""").find(it)?.groupValues?.get(1)?.toInt() }
            ?: 1.takeIf { product.title.contains("monoblock", ignoreCase = true) }
            ?: skip("no channel count")
        val ratings = mutableListOf<PowerRating>()
        for ((label, value) in table.entries) {
            if (!label.contains("rms") || label.contains("bridg") || label.contains("link")) continue
            val ohms = Regex("""(\d+(?:\.\d+)?)\s*ohm""").find(label)?.groupValues?.get(1)?.toDouble() ?: continue
            val watts = watts(value) ?: continue
            val perChannels = Regex("""x\s*(\d)""", IGNORE_CASE).find(value)?.groupValues?.get(1)?.toInt()
            if (perChannels != null && perChannels != channels) continue
            if (ohms in AMP_LOADS && ratings.none { it.ohms == ohms }) ratings.add(PowerRating(ohms, watts))
        }
        if (ratings.isEmpty()) skip("no RMS ratings")
        return AmplifierSpecs(
            channels = channels,
            ampClass = ampClass(product.title) ?: AmpClass.D.takeIf { product.title.contains("digital", ignoreCase = true) },
            ratings = ratings.sortedByDescending { it.ohms },
            fuseAmps = amps(table["FUSE RATING"]),
        )
    }

    /**
     * Midrange and full range speakers. A full range speaker has its tweeter built in, which the
     * app calls coaxial. A title that ends in "(Pair)" is priced for two.
     */
    private fun speaker(product: ShopifyProduct, table: SpecTable) = SpeakerSpecs(
        size = speakerSize(product.title.substringBefore("|")) ?: skip("not a size the app lists"),
        kind = if (product.productType == "Midrange Speakers") SpeakerKind.Midrange else SpeakerKind.Coaxial,
        rmsWatts = watts(table["RMS POWER", "RMS Power Handling"]) ?: skip("no RMS rating"),
        ohms = number(table["IMPEDANCE (OHMS)", "IMPEDANCE", "Nominal Impedance"]) ?: skip("no impedance"),
        sensitivityDb = number(table["SENSITIVITY DB", "Sensitivity"]),
        // A few rows give the depth in millimeters, which would read as several feet.
        mountingDepthInches = number(table["MOUNTING DEPTH (IN)"])?.takeIf { it < 12 },
        soldSingly = !product.title.contains("(Pair)", ignoreCase = true),
    )

    /** Many tweeter pages only give a max power, which isn't enough to match an amp, so those are skipped. */
    private fun tweeter(product: ShopifyProduct, table: SpecTable) = TweeterSpecs(
        kind = tweeterKind(product.title) ?: skip("tweeter type not stated"),
        sizeInches = inches(product.title) ?: inches(table["COMPRESSION TWEETER", "SIZE"]) ?: skip("size not listed"),
        rmsWatts = watts(table["RMS POWER"]) ?: skip("no RMS rating"),
        ohms = number(table["IMPEDANCE (OHMS)", "IMPEDANCE"]) ?: skip("no impedance"),
        sensitivityDb = number(table["SENSITIVITY DB", "SENSITIVITY(DB/M/W", "SENSITIVITY"]),
        // American Bass puts "(Pair)" in the title of everything sold in pairs.
        soldSingly = soldSingly(product.title) ?: true,
    )

    private companion object {
        const val STORE = "https://americanbassusa.com"
        // Stealth Energy is the name on American Bass's batteries.
        val VENDORS = setOf("American Bass", "VFL", "Stealth Energy")

        // The series, then the size with an inch mark: "Godzilla 12″ Car Subwoofer".
        val SUB_TITLE = Regex("""^(.*?)\s*(\d+)\s*["″”]""")
    }
}

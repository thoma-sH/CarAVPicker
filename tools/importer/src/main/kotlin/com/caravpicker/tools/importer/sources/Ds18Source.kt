package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.WiringKitSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.SpecTable
import com.caravpicker.tools.importer.ampClass
import com.caravpicker.tools.importer.amps
import com.caravpicker.tools.importer.cableFeet
import com.caravpicker.tools.importer.channelCount
import com.caravpicker.tools.importer.classField
import com.caravpicker.tools.importer.fuseRatings
import com.caravpicker.tools.importer.gauge
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.number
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
import com.caravpicker.tools.importer.tableRows
import com.caravpicker.tools.importer.variantUrl
import com.caravpicker.tools.importer.voiceCoils
import com.caravpicker.tools.importer.voiceCoilsInCode
import com.caravpicker.tools.importer.watts
import com.caravpicker.tools.importer.wattsPerSpeaker
import com.caravpicker.tools.importer.wireMaterial
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * DS18's feed has everything: spec tables inside the descriptions, and tags like
 * "wire type_OFC" for wiring kits. No product pages are needed.
 */
class Ds18Source : Source {
    override val name = "DS18"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(STORE)) {
            val table by lazy { SpecTable(tableRows(product.bodyHtml)) }
            val build: (ShopifyVariant) -> PartSpecs = when {
                product.productType in SUB_TYPES -> { variant -> subwoofer(variant, table) }
                product.productType in SPEAKER_TYPES -> { variant -> speaker(product, variant, table) }
                product.productType == AMP_TYPE -> { _ -> amplifier(product, table) }
                "Types_Amplifier Kits" in product.tags -> { _ -> wiringKit(product) }
                else -> continue
            }
            if (isOffTopic(product)) {
                result.skip(product.title, "test listing or discontinued")
                continue
            }
            for (variant in product.variants) {
                val model = modelCode(variant.sku)
                when {
                    model == null -> result.skip(product.title, "no model code")
                    !variant.available -> result.skip(model, "out of stock")
                    else -> result.add(model) {
                        Product(
                            id = productId("ds18", model),
                            brand = name,
                            model = model,
                            priceCents = variant.priceCents(),
                            sourceUrl = product.variantUrl(STORE, variant),
                            imageUrl = product.photoUrl(variant),
                            specs = build(variant),
                        )
                    }
                }
            }
        }
        return result
    }

    private fun subwoofer(variant: ShopifyVariant, table: SpecTable): SubwooferSpecs {
        if (table.isEmpty) skip(NO_TABLE)
        val coils = voiceCoils(variant.label) ?: voiceCoils(table["Nominal Impedance", "Impedance"])
            ?: voiceCoilsInCode(variant.sku) ?: skip("no voice coil spec")
        return SubwooferSpecs(
            sizeInches = subSize(variant.label) ?: subSize(table["Nominal Diameter", "Size"]) ?: skip("no whole-inch size"),
            rmsWatts = watts(table["RMS Power Handling", "RMS Power"]) ?: skip("no RMS rating"),
            voiceCoils = coils.count,
            ohmsPerCoil = coils.ohms,
            mountingDepthInches = inches(table["Mounting Depth"]),
        )
    }

    private fun speaker(product: ShopifyProduct, variant: ShopifyVariant, table: SpecTable): SpeakerSpecs {
        if (table.isEmpty) skip(NO_TABLE)
        return SpeakerSpecs(
            size = speakerSize(variant.label) ?: speakerSize(table["Size", "Nominal Diameter"]) ?: skip("size not listed"),
            kind = speakerKind(product.title) ?: skip("not a coaxial, component or midrange speaker"),
            rmsWatts = wattsPerSpeaker(table["RMS Power Handling", "RMS Power"]) ?: skip("no RMS rating"),
            ohms = ohms(variant.label) ?: ohms(table["Nominal Impedance", "Impedance"]) ?: skip("no impedance"),
            sensitivityDb = number(table["Sensitivity (1w/1m)", "Sensitivity"]),
            mountingDepthInches = inches(table["Mounting Depth"]),
        )
    }

    private fun amplifier(product: ShopifyProduct, table: SpecTable): AmplifierSpecs {
        if (table.isEmpty) skip(NO_TABLE)
        return AmplifierSpecs(
            channels = channelCount(table["Number of Channels"]) ?: channelCount(product.title) ?: skip("no channel count"),
            ampClass = classField(table["Amplifier Class", "Class"]) ?: ampClass(product.title) ?: skip("class not stated"),
            ratings = table.ratings().ifEmpty { skip("no RMS ratings") },
            fuseAmps = amps(table["Fuse Size", "Fuse Size (Recommended)"]),
        )
    }

    private fun wiringKit(product: ShopifyProduct): WiringKitSpecs {
        val text = plainText(product.bodyHtml)
        val fuses = fuseRatings(text)
        return WiringKitSpecs(
            powerGauge = gauge(tag(product, "application and design_")) ?: gauge(product.title) ?: skip("no wire gauge"),
            material = wireMaterial(tag(product, "wire type_")) ?: wireMaterial(product.title) ?: skip("wire material not stated"),
            fuseAmps = fuses.singleOrNull() ?: skip(if (fuses.isEmpty()) "no fuse rating" else "names two different fuses"),
            powerLengthFeet = cableFeet(text, "power"),
        )
    }

    private fun tag(product: ShopifyProduct, prefix: String): String? =
        product.tags.firstOrNull { it.startsWith(prefix, ignoreCase = true) }?.substring(prefix.length)

    private fun isOffTopic(product: ShopifyProduct): Boolean =
        product.title.startsWith("[TEST") || "Discontinued" in product.tags

    private companion object {
        const val STORE = "https://ds18.com"
        const val AMP_TYPE = "Car Audio : Amplifier"
        const val NO_TABLE = "no spec table in the description"
        val SUB_TYPES = setOf("Car Audio : Subwoofer", "Car Audio : Subwoofers")
        val SPEAKER_TYPES = setOf(
            "Car Audio : Loudspeakers", "Car Audio : Speaker", "Car Audio : Components",
            "Car Audio : Loudspeakers, Motorcycle : Loudspeakers",
        )

        /** "SXE-1200.4/RD" → "SXE-1200.4" and "AKIT0.GR" → "AKIT0", so colors of one model share an id. */
        fun modelCode(sku: String?): String? =
            sku?.trim('_', '@', ' ')
                ?.replace(Regex("""/[A-Z]{2,3}$|\.(?:RD|BL|BK|GR|PU|YL|WH|OR|PK)$""", IGNORE_CASE), "")
                ?.takeUnless { it.isBlank() || it.startsWith("TEST", ignoreCase = true) }
    }
}

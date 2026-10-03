package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.SpecTable
import com.caravpicker.tools.importer.amps
import com.caravpicker.tools.importer.channelCount
import com.caravpicker.tools.importer.classField
import com.caravpicker.tools.importer.inches
import com.caravpicker.tools.importer.number
import com.caravpicker.tools.importer.ohms
import com.caravpicker.tools.importer.photoUrl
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
import com.caravpicker.tools.importer.watts
import com.caravpicker.tools.importer.wattsPerSpeaker

/**
 * CT Sounds puts a full spec table in each feed description. A sub's table describes one coil
 * option, so the variant name ("DUAL 4 OHM") decides the coils.
 */
class CtSoundsSource : Source {
    override val name = "CT Sounds"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(STORE)) {
            val table by lazy { SpecTable(tableRows(product.bodyHtml)) }
            val model = product.title.substringBefore("//").trim()
            val build: (ShopifyVariant) -> Product = when (product.productType) {
                "Motor Vehicle Subwoofers" -> { variant -> subwoofer(product, variant, model, table) }
                "Motor Vehicle Speakers" -> { variant -> part(product, variant, model, speaker(product, table)) }
                "Motor Vehicle Amplifiers", "Amplifiers" -> { variant -> part(product, variant, model, amplifier(table)) }
                else -> continue
            }
            for (variant in product.variants) {
                val item = "$model ${variant.label.orEmpty()}".trim()
                if (variant.available) result.add(item) { build(variant) } else result.skip(item, "out of stock")
            }
        }
        return result
    }

    private fun subwoofer(product: ShopifyProduct, variant: ShopifyVariant, model: String, table: SpecTable): Product {
        val coils = voiceCoils(variant.label) ?: voiceCoils(table["Voice Coil Configuration"]) ?: skip("no voice coil spec")
        return part(
            product, variant, "$model ${coils.code}",
            SubwooferSpecs(
                sizeInches = subSize(table["Subwoofer Size"]) ?: skip("no whole-inch size"),
                rmsWatts = watts(table["RMS Power"]) ?: skip("no RMS rating"),
                voiceCoils = coils.count,
                ohmsPerCoil = coils.ohms,
                mountingDepthInches = inches(table["Mounting Depth"]),
            ),
        )
    }

    private fun speaker(product: ShopifyProduct, table: SpecTable) = SpeakerSpecs(
        size = speakerSize(table["Speaker Size", "Speaker Type"]) ?: skip("size not listed"),
        kind = speakerKind(table["Speaker Type", "Product Type"] ?: product.title)
            ?: skip("not a coaxial, component or midrange speaker"),
        rmsWatts = wattsPerSpeaker(table["Power Per Speaker", "RMS Power (per speaker)", "RMS Power"]) ?: skip("no RMS rating"),
        ohms = ohms(table["Impedance Per Speaker", "Impedance", "Voice Coil Configuration"]) ?: skip("no impedance"),
        sensitivityDb = number(table["Sensitivity", "Output SPL (@1w/1m)"]),
        mountingDepthInches = inches(table["Mounting Depth"]),
    )

    private fun amplifier(table: SpecTable) = AmplifierSpecs(
        channels = channelCount(table["Amplifier Type"]) ?: skip("no channel count"),
        ampClass = classField(table["Amplifier Circuitry"]) ?: skip("class not stated"),
        ratings = table.ratings().ifEmpty { skip("no RMS ratings") },
        fuseAmps = amps(table["Recommended Fuse"]),
    )

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, model: String, specs: PartSpecs) = Product(
        id = productId("ctsounds", model),
        brand = name,
        model = model,
        priceCents = variant.priceCents(),
        sourceUrl = product.variantUrl(STORE, variant),
        imageUrl = product.photoUrl(variant),
        specs = specs,
    )

    private companion object {
        // The bare domain also lists a dead address that Java's HTTP client won't fall back from.
        const val STORE = "https://www.ctsounds.com"
    }
}

package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.ampClass
import com.caravpicker.tools.importer.ampRatings
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.ratingsInText
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.subSize
import com.caravpicker.tools.importer.variantUrl
import com.caravpicker.tools.importer.voiceCoils

/**
 * NVX's own Shopify store: its subwoofers and amplifiers. Its converters and DSPs are read by
 * [SignalSource]. A sub's title has everything, like "VCW154 Version 3 (VCW154v3) 3000W Peak
 * (1500W RMS) 15" VC-Series v3 Dual 4-Ohm Subwoofer". An amp's channel count is a tag
 * ("Number of Channels_4-Channel") and its ratings are in the description: "350W x 4 at 2 ohms".
 * Its speakers are left out, since a title's "180W RMS" doesn't say if that's one speaker or the pair.
 */
class NvxSource : Source {
    override val name = "NVX"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(STORE)) {
            if (product.productType !in setOf(SUBWOOFERS, AMPLIFIERS) || "Product Type_Recone Kit" in product.tags) continue
            val variant = product.variants.firstOrNull { it.available }
            if (variant == null) result.skip(product.title, "out of stock") else result.add(product.title) { part(product, variant) }
        }
        return result
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant): Product {
        val title = product.title
        // A new version keeps the old name with its own code in brackets: "VCW154 Version 3 (VCW154v3)".
        val model = VERSION_CODE.find(title)?.groupValues?.get(1) ?: title.substringBefore(' ')
        val specs: PartSpecs = if (product.productType == SUBWOOFERS) subwoofer(title) else amplifier(product)
        return Product(
            id = productId("nvx", model),
            brand = name,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.variantUrl(STORE, variant),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = specs,
        )
    }

    private fun subwoofer(title: String): SubwooferSpecs {
        val coils = voiceCoils(title) ?: skip("voice coils not stated")
        return SubwooferSpecs(
            sizeInches = subSize(title) ?: skip("no whole-inch size"),
            rmsWatts = RMS.find(title)?.groupValues?.get(1)?.toInt() ?: skip("no RMS rating"),
            voiceCoils = coils.count,
            ohmsPerCoil = coils.ohms,
        )
    }

    private fun amplifier(product: ShopifyProduct): AmplifierSpecs {
        val channels = product.tags.firstNotNullOfOrNull { CHANNELS_TAG.find(it)?.groupValues?.get(1)?.toInt() } ?: skip("no channel count")
        val text = plainText(product.bodyHtml)
        val ratings = ampRatings(ratingsInText(text), channels) ?: skip("two ratings for one load")
        if (ratings.isEmpty()) skip("no RMS ratings for all $channels channels")
        return AmplifierSpecs(channels = channels, ampClass = ampClass(product.title), ratings = ratings)
    }

    private companion object {
        const val STORE = "https://nvx.com"
        const val SUBWOOFERS = "Vehicle Subwoofers"
        const val AMPLIFIERS = "Vehicle Amplifiers"
        val VERSION_CODE = Regex("""\(([A-Z0-9]+v\d)\)""")
        val RMS = Regex("""\((\d+)W RMS\)""")

        // "Number of Channels_4-Channel" and "Number of Channels_1-Mono".
        val CHANNELS_TAG = Regex("""^Number of Channels_(\d)-""")
    }
}

package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.ohms
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.speakerSize
import com.caravpicker.tools.importer.subSize
import com.caravpicker.tools.importer.variantUrl
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * Kicker and Alpine subwoofers and speakers from Pro Audio Center, a Shopify dealer. It writes
 * every title the same way, model first and the specs after the name:
 * "46L7T124 KICKER 12" L7T Thin Solo-Baric Square Subwoofer 600W RMS 4 Ohm DVC" and
 * "46CSS684 KICKER CS Series 6x8" Component Speakers 3/4" Inch Tweeters 75W RMS Car Audio 4 Ohm (Pair)".
 * So the title is all this source reads. Marine, powersports and loaded boxes have their own
 * product types and are left out.
 */
class TitleDealerSource : Source {
    override val name = "Pro Audio Center subs and speakers"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(SITE)) {
            val brand = BRANDS[product.vendor] ?: continue
            if (product.productType !in PRODUCT_TYPES) continue
            val variant = product.variants.firstOrNull { it.available }
            if (variant == null) result.skip(product.title, "out of stock") else result.add(product.title) { part(product, variant, brand) }
        }
        return result
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, brand: String): Product {
        val title = product.title
        val model = title.substringBefore(' ')
        val rms = RMS.find(title)?.groupValues?.get(1)?.replace(",", "")?.toInt() ?: skip("no RMS rating")
        val specs: PartSpecs = if (product.productType == "Subwoofer") {
            val coils = COILS.find(title) ?: skip("voice coils not stated")
            SubwooferSpecs(
                sizeInches = subSize(title) ?: skip("no whole-inch size"),
                rmsWatts = rms,
                voiceCoils = if (coils.groupValues[2].uppercase() == "DVC") 2 else 1,
                ohmsPerCoil = coils.groupValues[1].toDouble(),
            )
        } else {
            SpeakerSpecs(
                size = speakerSize(title) ?: skip("not a size the app lists"),
                kind = if (product.productType == "Component Speakers") SpeakerKind.Component else SpeakerKind.Coaxial,
                rmsWatts = rms,
                ohms = ohms(title) ?: skip("no impedance"),
                // Car speakers come in pairs, but only a title that says so counts.
                soldSingly = if (PAIR.containsMatchIn(title)) false else skip("pair or single not stated"),
            )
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

    private companion object {
        const val SITE = "https://proaudiocenter.com"
        val BRANDS = mapOf("Kicker" to "Kicker", "Alpine" to "Alpine")
        val PRODUCT_TYPES = setOf("Subwoofer", "Coaxial Speakers", "Component Speakers")
        val RMS = Regex("""(\d[\d,]*)\s*W RMS""", IGNORE_CASE)
        val COILS = Regex("""(\d+(?:\.\d+)?)[- ]Ohm (SVC|DVC)""", IGNORE_CASE)
        val PAIR = Regex("""\bpairs?\b|\bset\b""", IGNORE_CASE)
    }
}

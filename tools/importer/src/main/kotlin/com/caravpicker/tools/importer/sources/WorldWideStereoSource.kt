package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerSpecs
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
import com.caravpicker.tools.importer.speakerKind
import com.caravpicker.tools.importer.speakerSize
import com.caravpicker.tools.importer.variantUrl
import com.caravpicker.tools.importer.watts

/**
 * World Wide Stereo tags each car speaker with its size, RMS rating and impedance, like
 * "atrb_SpeakerSize:6-1/2\"". Only Infinity and JBL are read here. The speaker type tag is
 * unreliable (a coaxial can be tagged "Add-On Tweeters"), so the kind comes from the title, and
 * no sensitivity is listed anywhere, so that stays empty.
 */
class WorldWideStereoSource : Source {
    override val name = "World Wide Stereo"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts("$SITE/collections/car-speakers")) {
            val brand = product.vendor.takeIf { it in BRANDS } ?: continue
            if (product.productType != "Car Speakers") continue
            for (variant in product.variants) {
                val item = product.title.removePrefix(brand).trim()
                if (variant.available) result.add(item) { speaker(product, variant, brand) } else result.skip(item, "out of stock")
            }
        }
        return result
    }

    private fun speaker(product: ShopifyProduct, variant: ShopifyVariant, brand: String): Product {
        val tags = product.tags.filter { it.startsWith("atrb_") && ':' in it }
            .associate { it.removePrefix("atrb_").substringBefore(':') to it.substringAfter(':') }
        val model = speakerModelName(product.title.removePrefix(brand)) ?: skip("no model code in the title")
        return Product(
            id = productId(brand.lowercase(), model),
            brand = brand,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.variantUrl(SITE, variant),
            imageUrl = product.photoUrl(variant),
            specs = SpeakerSpecs(
                size = speakerSize(tags["SpeakerSize"]) ?: speakerSize(product.title) ?: skip("size not listed"),
                kind = speakerKind(product.title) ?: skip("not a coaxial, component or midrange speaker"),
                rmsWatts = watts(tags["RmsPowerHandling"]) ?: skip("no RMS rating"),
                ohms = ohms(tags["Impedance"]) ?: skip("no impedance"),
            ),
        )
    }

    private companion object {
        const val SITE = "https://worldwidestereo.com"
        val BRANDS = setOf("Infinity", "JBL")
    }
}

/**
 * The words up to the model code, stopping before the size:
 * "Kappa 63XF 6-1/2" (165mm) Two-way…" → "Kappa 63XF", "Stage3 968M 6" x 9"…" → "Stage3 968M".
 */
internal fun speakerModelName(title: String): String? {
    val words = title.split(' ').filter { it.isNotBlank() }
    val sizeAt = words.indexOfFirst(::isSizeWord).let { if (it < 0) words.size else it }
    val beforeSize = words.take(sizeAt)
    val codeAt = beforeSize.indexOfLast { word -> word.any(Char::isDigit) }
    return if (codeAt < 0) null else beforeSize.take(codeAt + 1).joinToString(" ")
}

private fun isSizeWord(word: String) =
    word.first().isDigit() && ('"' in word || word.matches(Regex("""\d+(?:\.\d+)?|\d+-\d/\d""")))

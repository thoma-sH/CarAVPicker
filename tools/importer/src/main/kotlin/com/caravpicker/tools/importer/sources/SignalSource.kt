package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.Product
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.SignalKind
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.converterSpecs
import com.caravpicker.tools.importer.dspSpecs
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.signalKind
import com.caravpicker.tools.importer.signalModel
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.variantUrl

/** Where a store keeps a part's model name. */
enum class ModelIn { Title, Vendor, Sku }

/**
 * Line output converters and standalone DSPs from a Shopify store. A store that sells one brand
 * gives it as [brand]. A dealer leaves it null, and the brand comes from each listing's vendor.
 * Stores mix these parts in with everything else, so a part counts by its title, and the specs
 * come from the title, the tags and the description.
 */
class SignalSource(
    private val store: String,
    private val site: String,
    private val brand: String? = null,
    private val modelIn: ModelIn = ModelIn.Title,
) : Source {
    override val name = "$store converters and DSPs"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (product in http.shopifyProducts(site)) {
            val kind = signalKind(product.title) ?: continue
            val maker = brand ?: DEALER_BRANDS[product.vendor.lowercase()] ?: continue
            val variant = product.variants.firstOrNull { it.available }
            if (variant == null) result.skip(product.title, "out of stock") else result.add(product.title) { part(product, variant, maker, kind) }
        }
        return result
    }

    private fun part(product: ShopifyProduct, variant: ShopifyVariant, maker: String, kind: SignalKind): Product {
        val text = plainText(product.bodyHtml) + " " + product.tags.joinToString(" ")
        val model = when (modelIn) {
            ModelIn.Title -> signalModel(product.title, maker)
            ModelIn.Vendor -> product.vendor.trim()
            ModelIn.Sku -> variant.sku.orEmpty().trim()
        }
        if (model.isEmpty()) skip("no model name")
        return Product(
            id = productId(maker.lowercase(), model),
            brand = maker,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.variantUrl(site, variant),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = when (kind) {
                SignalKind.Converter -> converterSpecs(product.title, text)
                SignalKind.Dsp -> dspSpecs(product.title, text)
            },
        )
    }

    private companion object {
        /** The brands a dealer's converters and DSPs come from, by the vendor name the dealer gives them. */
        val DEALER_BRANDS = mapOf(
            "audiocontrol" to "AudioControl",
            "kicker" to "Kicker",
            "jl audio" to "JL Audio",
            "pac" to "PAC",
            "metra" to "Metra",
            "audison" to "Audison",
            "mosconi" to "Mosconi",
            "goldhorn" to "Goldhorn",
            "hertz" to "Hertz",
            "rockford fosgate" to "Rockford Fosgate",
            "alpine" to "Alpine",
            "wavtech" to "Wavtech",
        )
    }
}

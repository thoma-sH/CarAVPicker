package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.BatterySpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.ShopifyProduct
import com.caravpicker.tools.importer.ShopifyVariant
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.ampHours
import com.caravpicker.tools.importer.batteryChemistry
import com.caravpicker.tools.importer.groupSize
import com.caravpicker.tools.importer.labelledAmpHours
import com.caravpicker.tools.importer.photoUrl
import com.caravpicker.tools.importer.plainText
import com.caravpicker.tools.importer.priceCents
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.shopifyProducts
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.variantUrl
import kotlin.text.RegexOption.IGNORE_CASE

/**
 * XS Power batteries, from XS Power's own Shopify store and from Pro Audio Center, a dealer.
 * XS Power's pages give amp hours for its lithium batteries but not for most AGM ones, and the
 * dealer's pages give it for both ("Ah – 80"), so each battery comes from whichever store states
 * it. A battery both stores list gets one id, and Main keeps the cheaper listing.
 */
class XsPowerSource : Source {
    override val name = "XS Power"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        for (site in listOf(OWN_STORE, DEALER)) {
            for (product in http.shopifyProducts(site)) {
                if (site == DEALER && !product.vendor.equals(name, ignoreCase = true)) continue
                if (!BATTERY.containsMatchIn("${product.title} ${product.productType} ${product.tags.joinToString(" ")}")) continue
                val item = "${product.title.take(60)} at ${site.removePrefix("https://")}"
                val variant = product.variants.firstOrNull { it.available }
                when {
                    NOT_LISTED.containsMatchIn("${product.title} ${product.productType}") -> result.skip(item, "not a 12 V car battery")
                    variant == null -> result.skip(item, "out of stock")
                    else -> result.add(item) { part(site, product, variant) }
                }
            }
        }
        return result
    }

    private fun part(site: String, product: ShopifyProduct, variant: ShopifyVariant): Product {
        val title = product.title
        val text = plainText(product.bodyHtml)
        if (OTHER_VOLTAGE.containsMatchIn("$title ${product.tags.joinToString(" ")}")) skip("not a 12 V car battery")
        // "D3400 XS Power Battery 12V AGM…" at the dealer, "XS Power D3400 Group 34…" or just "RSV-S6-30Q" at XS Power.
        val model = title.replace(Regex("""^XS Power\s+""", IGNORE_CASE), "").split(MODEL_ENDS).first().trim()
        // A title's "69Ah Equivalent" compares a lithium battery with an AGM one, so it isn't the capacity.
        val titleAmpHours = if (title.contains("equiv", ignoreCase = true)) null else ampHours(title)
        return Product(
            id = productId("xs-power", model),
            brand = name,
            model = model,
            priceCents = variant.priceCents(),
            sourceUrl = product.variantUrl(site, variant),
            imageUrl = product.photoUrl(variant),
            cartId = variant.id.toString(),
            specs = BatterySpecs(
                chemistry = batteryChemistry(title) ?: batteryChemistry(text) ?: skip("battery chemistry not stated"),
                ampHours = labelledAmpHours(text) ?: titleAmpHours ?: skip("amp hours not stated"),
                groupSize = groupSize(title) ?: groupSize(text),
            ),
        )
    }

    private companion object {
        const val OWN_STORE = "https://4xspower.com"
        const val DEALER = "https://proaudiocenter.com"

        val MODEL_ENDS = Regex("""\s+(?:XS Power|Group|BCI|12V|12-Volt|AGM|Lithium|LTO|Battery|\d+ Amp)\b""", IGNORE_CASE)
        val BATTERY = Regex("""\bbatter(?:y|ies)\b""", IGNORE_CASE)

        // Powersports and racing batteries, bare cells, capacitor banks, chargers and battery hardware.
        val NOT_LISTED = Regex(
            """powersports|racing|\bcell\b|capacitor|super ?bank|charger|terminal|hold down|package|\bkit\b|cover|adaptor|adapter|module|shirt|banner""",
            IGNORE_CASE,
        )
        val OTHER_VOLTAGE = Regex("""\b(?:14|16|24|48)\s?-?v(?:olts?)?\b""", IGNORE_CASE)
    }
}

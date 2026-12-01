package com.caravpicker.tools.importer.sources

import com.caravpicker.core.domain.Product
import com.caravpicker.tools.importer.Http
import com.caravpicker.tools.importer.Source
import com.caravpicker.tools.importer.SourceResult
import com.caravpicker.tools.importer.cents
import com.caravpicker.tools.importer.converterSpecs
import com.caravpicker.tools.importer.dspSpecs
import com.caravpicker.tools.importer.imageOf
import com.caravpicker.tools.importer.ldRating
import com.caravpicker.tools.importer.productData
import com.caravpicker.tools.importer.productId
import com.caravpicker.tools.importer.skip
import com.caravpicker.tools.importer.text
import kotlinx.serialization.json.JsonObject
import org.jsoup.Jsoup

/**
 * Down4Sound's DSPs and line output converters, plus the SMD converter it sells. Their page
 * addresses spell out the channels ("down4sound-d4s-xp28-dsp-2-in-8-out",
 * "down4sound-hi-low-2i-…-2ch-line-out"), so the address is read along with the name and the
 * description. It uses the same sitemap as [Down4SoundSource].
 */
class Down4SoundSignalSource : Source {
    override val name = "Down4Sound converters and DSPs"

    override fun load(http: Http): SourceResult {
        val result = SourceResult(name)
        val sitemap = http.get("$SITE/xmlsitemap.php?type=products&page=1")
        val urls = Regex("""<loc>([^<]+)</loc>""").findAll(sitemap).map { it.groupValues[1] }
            .filter { WANTED.containsMatchIn(it.removePrefix("$SITE/")) }
            .distinct()
        for (url in urls) {
            result.add(url.removePrefix("$SITE/").trim('/')) { part(http, url) }
        }
        return result
    }

    private fun part(http: Http, url: String): Product {
        val slug = url.removePrefix("$SITE/").trim('/')
        val page = Jsoup.parse(http.get(url))
        val data = productData(page) ?: skip("no product data on the page")
        val offer = data["offers"] as? JsonObject ?: skip("no price")
        if (offer.text("availability")?.endsWith("InStock") != true) skip("out of stock")
        val brand = if (slug.startsWith("smd-")) "SMD" else "Down4Sound"
        val title = "${data.text("name").orEmpty()} ${slug.replace('-', ' ')}"
        // The description tab has the whole text; the product data stops at 4,000 characters.
        val text = page.selectFirst("#tab-description")?.text().orEmpty()
        val model = (data.text("mpn") ?: data.text("sku") ?: skip("no part number")).removePrefix("D4S-")
        // A page with a choice to make, like a color, links to itself instead of the cart.
        val hasChoices = page.select("[name^=attribute]").isNotEmpty()
        return Product(
            id = productId(brand.lowercase(), model),
            brand = brand,
            model = model,
            priceCents = cents((offer.text("price") ?: offer.text("minPrice"))?.toDoubleOrNull() ?: skip("no price")),
            sourceUrl = url,
            imageUrl = imageOf(data)?.replace(Regex("/stencil/[^/]+/"), "/stencil/600x600/"),
            specs = if (Regex("""\bdsp""").containsMatchIn(slug)) dspSpecs(title, text) else converterSpecs(title, text),
            rating = ldRating(data["aggregateRating"] as? JsonObject),
            cartId = page.selectFirst("input[name=product_id]")?.attr("value")?.takeIf { it.isNotBlank() && !hasChoices },
        )
    }

    private companion object {
        const val SITE = "https://www.down4soundshop.com"
        val WANTED = Regex("""^(?:down4sound|smd)-.*(?:\bdsp|hi-low|hiloc|line-out|high-level-converter)""")
    }
}

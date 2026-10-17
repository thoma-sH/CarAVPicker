package com.caravpicker.tools.importer

import com.caravpicker.core.domain.StoreRating
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jsoup.Jsoup

// Each store shows its shoppers' reviews its own way. A part nobody has reviewed shows 0 stars,
// which counts as no rating.

/** A rating worth showing: 1 to 5 stars from at least one review. */
fun storeRating(stars: Double?, count: Int?): StoreRating? =
    if (stars != null && count != null && stars in 1.0..5.0 && count >= 1) StoreRating(stars, count) else null

/**
 * Judge.me's review widget on a Shopify product page, like
 * `<div class='jdgm-rev-widg' data-average-rating='4.94' data-number-of-reviews='53'>`.
 */
fun judgeMeRating(page: String): StoreRating? {
    val widget = Jsoup.parse(page).selectFirst("div.jdgm-rev-widg") ?: return null
    return storeRating(
        widget.attr("data-average-rating").toDoubleOrNull(),
        widget.attr("data-number-of-reviews").toIntOrNull(),
    )
}

/**
 * Shopify's own review fields, which Pioneer's theme writes into a script:
 * `MetafieldReviews = {"rating":{"value":"4.5",...},"rating_count":27};`. Pages also carry empty copies.
 */
fun shopifyReviewsRating(page: String): StoreRating? =
    Regex("""MetafieldReviews\s*=\s*(\{.*?\});""").findAll(page)
        .mapNotNull { runCatching { storeJson.parseToJsonElement(it.groupValues[1]) as? JsonObject }.getOrNull() }
        .firstNotNullOfOrNull { reviews ->
            storeRating(
                (reviews["rating"] as? JsonObject)?.number("value"),
                reviews.number("rating_count")?.toInt(),
            )
        }

/** schema.org's aggregateRating from a page's product data. Some themes write the numbers as text. */
fun ldRating(aggregate: JsonObject?): StoreRating? {
    aggregate ?: return null
    val count = aggregate.number("reviewCount") ?: aggregate.number("ratingCount")
    return storeRating(aggregate.number("ratingValue"), count?.toInt())
}

private fun JsonObject.number(key: String): Double? = (this[key] as? JsonPrimitive)?.content?.toDoubleOrNull()

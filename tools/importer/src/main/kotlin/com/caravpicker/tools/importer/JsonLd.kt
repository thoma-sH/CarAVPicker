package com.caravpicker.tools.importer

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jsoup.nodes.Document

// Store pages built for search engines describe the product in a JSON-LD script [schema.org/Product]:
// name, brand, price, stock and rating.

/**
 * The page's Product data, or null when it has none. Some stores leave raw line breaks inside
 * the text, which isn't valid JSON, so those become spaces first.
 */
fun productData(page: Document): JsonObject? {
    for (script in page.select("script[type=application/ld+json]")) {
        val json = script.data().replace(Regex("[\r\n\t]"), " ")
        val data = runCatching { storeJson.parseToJsonElement(json) }.getOrNull() as? JsonObject ?: continue
        if (data.text("@type") == "Product") return data
    }
    return null
}

/** The first photo, whether the page lists one or several. */
fun imageOf(data: JsonObject): String? = when (val image = data["image"]) {
    is JsonArray -> (image.firstOrNull() as? JsonPrimitive)?.content
    is JsonPrimitive -> image.content
    else -> null
}

fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.content

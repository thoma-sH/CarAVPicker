package com.caravpicker.tools.importer

import com.caravpicker.core.domain.BoxMaterial
import com.caravpicker.core.domain.BoxShape
import com.caravpicker.core.domain.BuiltFor
import kotlin.text.RegexOption.IGNORE_CASE

// Parsers for the extra box details the enclosure filters use: outside size, port area,
// material, shape and the sub a box is built for. Like SpecText, each one gives null unless the
// text clearly says it.

/** Outside size of a box, in inches. */
data class BoxSize(val width: Double, val height: Double, val depth: Double)

private const val NUMBER = """\d+(?:\.\d+)?(?:\s+\d/\d+|\s*[½¼¾])?"""
private const val INCH = """\s*(?:["”″]|''|in(?:ches)?\b|inch\b)?"""

/** "9 1/2", "5 ½", "13.625" → inches. */
fun looseInches(text: String?): Double? {
    val match = text?.let { Regex("""(\d+(?:\.\d+)?)(?:\s+(\d)/(\d+)|\s*([½¼¾]))?""").find(it) } ?: return null
    val (whole, numerator, denominator, glyph) = match.destructured
    val fraction = when {
        numerator.isNotEmpty() -> numerator.toDouble() / denominator.toDouble()
        glyph == "½" -> 0.5
        glyph == "¼" -> 0.25
        glyph == "¾" -> 0.75
        else -> 0.0
    }
    return whole.toDouble() + fraction
}

/**
 * Width, height and depth written with their names: "Width: 37\" Height: 17\" Depth: 29\"",
 * "11.5\" tall | 23.25\" wide | 13.25\" deep", "22\"W X 13\"H X 12.5\"D". A box with a front and a
 * rear height gives the taller one. Mounting, port and cutout depths don't count.
 */
fun labeledBoxSize(text: String?): BoxSize? {
    if (text == null) return null
    val width = dimension(text, word = "width", after = "wide|w") ?: return null
    val height = dimension(text, word = "(?:front |rear )?height", after = "tall|h") ?: return null
    val depth = dimension(text, word = "depth", after = "deep|d") ?: return null
    return BoxSize(width, height, depth)
}

/** A size named before its number ("Depth: 29\"") or, for short names like "W", only right after it ("22\"W"). */
private fun dimension(text: String, word: String, after: String): Double? {
    val named = Regex("""(?<!mounting |port |bottom |cutout |cut out )\b$word\b\s*[:-]?\s*($NUMBER)$INCH""", IGNORE_CASE)
    // A name followed by its own value ("Height: 9") belongs to that value, not the number before it.
    val trailing = Regex("""($NUMBER)$INCH\s*(?:$word|$after)\b(?!\s*[:-]\s*\d)""", IGNORE_CASE)
    return (named.findAll(text) + trailing.findAll(text))
        .mapNotNull { looseInches(it.groupValues[1]) }
        .filter { it in 3.0..80.0 }
        .maxOrNull()
}

/**
 * Three sizes in a row, "32.00\" x 16\" x 8.38/14.20\"", read as width, height and depth. A
 * wedge's two depths give the deeper one. [lengthWidthHeight] reads "L x W x H" listings, where
 * the long side comes first and W is front to back.
 */
fun boxSizeInRow(text: String?, lengthWidthHeight: Boolean = false): BoxSize? {
    // Tru Spec's feed has its "×" garbled into replacement characters, so those count as a separator too.
    val sep = """\s*$INCH\s*(?:[x×X]|�+)\s*"""
    val match = text?.let { Regex("""($NUMBER)$sep($NUMBER)$sep($NUMBER)(?:\s*/\s*($NUMBER))?""", IGNORE_CASE).find(it) } ?: return null
    val values = match.groupValues.drop(1).take(3).map { looseInches(it) ?: return null }
    val lastDepth = looseInches(match.groupValues[4])?.let { maxOf(it, values[2]) } ?: values[2]
    if (values.any { it !in 3.0..80.0 }) return null
    return if (lengthWidthHeight) BoxSize(values[0], lastDepth, values[1]) else BoxSize(values[0], values[1], lastDepth)
}

/** "MDF", "Baltic birch", "plywood". Null when the text names both or neither. */
fun boxMaterial(text: String?): BoxMaterial? {
    if (text == null) return null
    val mdf = Regex("""\bmdf\b""", IGNORE_CASE).containsMatchIn(text)
    val birch = Regex("""birch|plywood""", IGNORE_CASE).containsMatchIn(text)
    return when {
        mdf && !birch -> BoxMaterial.Mdf
        birch && !mdf -> BoxMaterial.Birch
        else -> null
    }
}

/** "Wedge" or "Down Fire" in a box's name; anything else is a standard box. */
fun boxShape(text: String?): BoxShape = when {
    text == null -> BoxShape.Standard
    Regex("""wedge""", IGNORE_CASE).containsMatchIn(text) -> BoxShape.Wedge
    Regex("""down[- ]?fir""", IGNORE_CASE).containsMatchIn(text) -> BoxShape.DownFire
    else -> BoxShape.Standard
}

/** Brands whose names run past one word, so "Sundown Audio NSV6" splits after "Audio". */
private val LONG_BRANDS = listOf(
    "Sundown Audio", "JL Audio", "American Bass", "Dayton Audio", "Rockford Fosgate", "Arc Audio", "Deaf Bonce",
    "DD Audio", "Image Dynamics", "Skar Audio", "Ampere Audio", "DC Audio", "Ground Zero", "Resilient Sounds",
    "Stereo Integrity", "Trinity Audio", "Fi Car Audio", "Diamond Audio", "Memphis Audio", "Basshead Supply",
    "B2 Audio", "CT Sounds", "Sky High Car Audio", "Massive Audio", "Digital Designs", "One Audio",
)

/** Short names stores use for a brand. */
private val BRAND_NAMES = mapOf("Sundown" to "Sundown Audio", "JL" to "JL Audio", "Skar" to "Skar Audio", "Rockford" to "Rockford Fosgate")

/** "Sundown Audio NSV6" → Sundown Audio / NSV6, "JL 12\" W7" → JL Audio / 12" W7. A count word like "Dual" at the end comes off. */
fun builtFor(name: String?): BuiltFor? {
    val clean = name?.replace(Regex("""\s+(?:single|dual|triple|quad)\s*$""", IGNORE_CASE), "")?.trim() ?: return null
    LONG_BRANDS.firstOrNull { clean.startsWith("$it ", ignoreCase = true) }?.let { brand ->
        return BuiltFor(brand, clean.drop(brand.length).trim())
    }
    val first = clean.substringBefore(' ')
    val model = clean.substringAfter(' ', "").trim().ifEmpty { return null }
    return BuiltFor(BRAND_NAMES[first] ?: first, model)
}

/** Port area: "14.3 sq inches of port", "21.9 sq in port area", "Port Area: 11.22 square inches", Gately's "14\" of port area". */
fun portArea(text: String?): Double? {
    if (text == null) return null
    val after = Regex(
        """(\d+(?:\.\d+)?)\s*(?:sq\.?\s*(?:in(?:ches)?)?|square\s*inch(?:es)?|in2|inch\s*2|in²|["”″])\s*(?:of\s*port|port\s*area)""",
        IGNORE_CASE,
    )
    val before = Regex("""port\s*area[^\d]{0,12}(\d+(?:\.\d+)?)""", IGNORE_CASE)
    val value = (after.find(text) ?: before.find(text))?.groupValues?.get(1)?.toDouble() ?: return null
    return value.takeIf { it in 5.0..400.0 }
}

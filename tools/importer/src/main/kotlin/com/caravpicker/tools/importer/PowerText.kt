package com.caravpicker.tools.importer

import com.caravpicker.core.domain.BatteryChemistry
import com.caravpicker.core.domain.FuseStyle
import com.caravpicker.core.domain.VehicleFit
import kotlin.text.RegexOption.IGNORE_CASE

// Parsers for the power and install parts: batteries, alternators, fuses, distribution blocks
// and terminals. Like SpecText, each one gives null unless the text clearly says the thing.

/** "13AH", "50Ah", "6 Ah", "8 Amp Hours" → amp hours, rounded down. */
fun ampHours(text: String?): Int? {
    // "6 Ah70 Wh" runs the next number right into the unit, so a letter is all that can't follow it.
    val match = text?.let { Regex("""(\d+(?:\.\d+)?)\s*-?\s*(?:ah|amp[- ]?hours?)(?![a-z])""", IGNORE_CASE).find(it) } ?: return null
    return match.groupValues[1].toDouble().toInt()
}

/**
 * Amp hours written label first: "Amp Hours: 20" or "Ah – 80". "Equivalent AGM Amp Hours: 60" and
 * "Ah Pb Eq – 69" compare a lithium battery with a lead one, so they don't count.
 */
fun labelledAmpHours(text: String?): Int? {
    val match = text?.let { Regex("""(?<!equivalent agm )(?:\bamp hours|\bah)\s*[:–-]\s*(\d+(?:\.\d+)?)""", IGNORE_CASE).find(it) } ?: return null
    return match.groupValues[1].toDouble().toInt()
}

/** "(Group 34)", "Group Size 6T", "Group Size U1" → the BCI group size. */
fun groupSize(text: String?): String? =
    text?.let { Regex("""\bgroup\s*(?:size)?\s*:?\s*([a-z]?\d{1,3}[a-z]{0,2})\b""", IGNORE_CASE).find(it) }?.groupValues?.get(1)?.uppercase()

/**
 * "Sodium-ion", "LTO" or "LiFePO4" lithium, "AGM". Sodium comes first because Limitless Lithium
 * names its sodium batteries "Limitless Lithium NoLi Sodium". Full Throttle only makes AGM
 * batteries, and many of its pages don't say so.
 */
fun batteryChemistry(text: String?): BatteryChemistry? = when {
    text == null -> null
    Regex("""sodium""", IGNORE_CASE).containsMatchIn(text) -> BatteryChemistry.SodiumIon
    Regex("""lithium|\blto\b|lifepo4""", IGNORE_CASE).containsMatchIn(text) -> BatteryChemistry.Lithium
    Regex("""\bagm\b|full throttle""", IGNORE_CASE).containsMatchIn(text) -> BatteryChemistry.Agm
    else -> null
}

/** "Mini ANL", "MANL", "AGU", "ANL" → the fuse style. Mini ANL comes first, since it contains "ANL". */
fun fuseStyle(text: String?): FuseStyle? = when {
    text == null -> null
    Regex("""mini[- ]?anl""", IGNORE_CASE).containsMatchIn(text) -> FuseStyle.MiniAnl
    Regex("""\bmanl\b""", IGNORE_CASE).containsMatchIn(text) -> FuseStyle.Manl
    Regex("""\bagu\b""", IGNORE_CASE).containsMatchIn(text) -> FuseStyle.Agu
    Regex("""\banl\b""", IGNORE_CASE).containsMatchIn(text) -> FuseStyle.Anl
    else -> null
}

/**
 * Every wire gauge the text names, with 1/0 as 0 like [gauge]: "1/0 Gauge" → {0},
 * "4/0 XL or 2/0 XL" → {-3, -1}, "4/8 Gauge" → {4, 8}, "8G - 4G" → {8, 4}.
 */
fun gauges(text: String): Set<Int> {
    val found = mutableSetOf<Int>()
    for (match in Regex("""\b([1-4])/0\b""").findAll(text)) {
        found.add(1 - match.groupValues[1].toInt())
    }
    // A number needs a unit after it. The [1-9] keeps the "1" of "1/0 Gauge" from counting as 1 gauge.
    for (match in Regex("""\b(\d{1,2})(?:\s*/\s*([1-9]\d?))?\s*-?\s*(?:ga|gauge|awg|g)\b""", IGNORE_CASE).findAll(text)) {
        found.add(match.groupValues[1].toInt())
        match.groupValues[2].toIntOrNull()?.let { found.add(it) }
    }
    return found
}

/** The one gauge a terminal is made for, or null when the text names none or several. */
fun singleGauge(text: String): Int? = gauges(text).singleOrNull()

/** How a distribution block is wired: how many inputs and outputs, and the gauge of each. */
data class BlockWiring(val inputs: Int, val inputGauge: Int, val outputs: Int, val outputGauge: Int)

/**
 * Reads "(1) 1/0 to (2) 4ga", "1x0GA IN 3x4GA OUT", "1/0 or 4GA Input to 2x 4GA Output" and
 * "(2) 1/0 or 4ga to (8) 8ga out". The first gauge named is the input. The outputs are the first
 * gauge after it that has a count, like "(2)" or "2x". A gauge written "4/8 ga" takes the thicker one.
 */
fun blockWiring(text: String?): BlockWiring? {
    if (text == null) return null
    val gauge = """(?:([1-4])/0|(\d{1,2})(?:\s*/\s*[1-9]\d?)?\s*-?\s*(?:ga|gauge|awg)\b)"""
    // A count can sit right before the gauge, as in "(3) Separate 8ga".
    val mentions = Regex("""(?:\((\d+)\)\s*(?:separate\s+)?|\b(\d+)\s*x\s*)?$gauge""", IGNORE_CASE).findAll(text).toList()
    val input = mentions.firstOrNull() ?: return null
    val output = mentions.drop(1).firstOrNull { countOf(it) != null } ?: return null
    return BlockWiring(countOf(input) ?: 1, gaugeOf(input), countOf(output)!!, gaugeOf(output))
}

private fun countOf(match: MatchResult): Int? = (match.groupValues[1].ifEmpty { match.groupValues[2] }).toIntOrNull()

// "1/0" fills the first gauge group and is stored as 0; a plain "4ga" fills the second.
private fun gaugeOf(match: MatchResult): Int =
    match.groupValues[3].toIntOrNull()?.let { 1 - it } ?: match.groupValues[4].toInt()

private val HOLDER_WORDS = mapOf("single" to 1, "dual" to 2, "double" to 2, "triple" to 3, "quad" to 4, "octo" to 8, "deca" to 10)

/**
 * How many fuses a holder takes, from its title ("Quad", "6-Spot", "16 Slot", "2 WAY") or a
 * description that says "Holds 2 fuses". Descriptions often reuse a sister product's words, like
 * "Single" on a quad block's page, so the size words only count in the title.
 */
fun holderSize(title: String, text: String): Int? {
    Regex("""\b(single|dual|double|triple|quad|octo|deca)\b""", IGNORE_CASE).find(title)?.let {
        return HOLDER_WORDS.getValue(it.groupValues[1].lowercase())
    }
    Regex("""(\d+)\s*-?\s*(?:spot|slot|way)\b""", IGNORE_CASE).find(title)?.let { return it.groupValues[1].toInt() }
    return Regex("""holds\s+(\d+)\s+fuses""", IGNORE_CASE).find(text)?.groupValues?.get(1)?.toInt()
}

/** Pieces in a pack: "10 Pack", "25 PK", "Pack of 10", "2 Pair" (4), "Pair" (2), "Each" (1). */
fun packCount(text: String?): Int? {
    if (text == null) return null
    Regex("""(\d+)\s*-?\s*(?:pack|pk|pcs?)\b""", IGNORE_CASE).find(text)?.let { return it.groupValues[1].toInt() }
    Regex("""\bpack\s+of\s+(\d+)""", IGNORE_CASE).find(text)?.let { return it.groupValues[1].toInt() }
    Regex("""\b(\d+)\s+pairs?\b""", IGNORE_CASE).find(text)?.let { return it.groupValues[1].toInt() * 2 }
    if (Regex("""\bpair\b""", IGNORE_CASE).containsMatchIn(text)) return 2
    if (Regex("""\beach\b|\bsingle\b""", IGNORE_CASE).containsMatchIn(text)) return 1
    return null
}

/**
 * Reads one alternator listing's vehicle, like "Chevrolet Blazer 1998-2005 4.3L V6", into its
 * make ("Chevrolet"), model ("Blazer") and the rest ("1998-2005 4.3L V6"). The model is every word
 * up to the first year, engine size, engine layout or engine name. Null when the text doesn't
 * start with a make and a model, like "1978 Datsun 280Z", "Ram V8 Gas" or "Chevrolet/GMC Vans".
 */
fun vehicleFit(text: String): VehicleFit? {
    val words = text.trim().split(Regex("""\s+"""))
    val make = SPELLINGS[words[0]] ?: words[0]
    if (!make.all { it.isLetter() }) return null
    val modelWords = mutableListOf<String>()
    var index = 1
    while (index < words.size && !startsDetail(words[index])) {
        modelWords.add(SPELLINGS[words[index]] ?: words[index])
        index++
    }
    val model = modelWords.joinToString(" ")
    // "Frontier/Xterra" names two models at once, and "Barra Engines" is an engine, not a car.
    if (model.isEmpty() || "/" in model || "engines" in model.lowercase()) return null
    return VehicleFit(make, model, words.drop(index).joinToString(" "))
}

/** True for the word where a vehicle's model name ends and the years or engine begin. */
private fun startsDetail(word: String): Boolean =
    word.lowercase() in ENGINE_WORDS || DETAIL_WORDS.any { it.matches(word) }

private val DETAIL_WORDS = listOf(
    // A year or a range of them: "2012", "1998-2005", "2015+".
    Regex("""(?:19|20)\d{2}(?:-(?:19|20)?\d{2})?\+?"""),
    // An engine size: "4.3L", "6.2", "3.5L/3.7L".
    Regex("""\d+\.\d.*"""),
    // An engine layout: "V8", "I4", "V6/V8", or Subaru's flat "H4" and "H6". Hummer's H2 is a model.
    Regex("""[VIL](?:4|5|6|8|10|12)(?:/V\d+)?|H[46](?:/H[46])?"""),
    // An engine code like Honda's "F23A" or Toyota's "2UZ-FE", "7M" and "1ZZ/2ZZ", a plug like "2PIN", or "4WD".
    Regex("""[A-Z]\d{2}[A-Z]|\d[A-Z]{1,2}(?:-[A-Z]{2})?(?:/\d[A-Z]{2})?|\d+PIN"""),
)

// Engine and fuel words. EJ and RB are Subaru's and Nissan's engine families.
private val ENGINE_WORDS = setOf(
    "diesel", "gas", "turbo", "twin", "non-turbo", "turbodiesel", "ecoboost", "ecotec", "powerstroke", "duramax",
    "cummins", "hemi", "triton", "duratec", "inline", "ej", "rb",
)

// Spellings that would otherwise list one make or model twice in the vehicle picker.
private val SPELLINGS = mapOf(
    "Chevy" to "Chevrolet",
    "Landcruiser" to "Land Cruiser",
    "Equninox" to "Equinox",
    "SuperDuty" to "Super Duty",
)

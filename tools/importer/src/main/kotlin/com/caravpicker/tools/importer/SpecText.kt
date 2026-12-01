package com.caravpicker.tools.importer

import com.caravpicker.core.domain.AmpClass
import com.caravpicker.core.domain.BoxType
import com.caravpicker.core.domain.DinSize
import com.caravpicker.core.domain.HeadUnitFeature
import com.caravpicker.core.domain.PowerRating
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSize
import com.caravpicker.core.domain.TweeterKind
import com.caravpicker.core.domain.WireMaterial
import com.caravpicker.core.domain.WireUse
import kotlin.text.RegexOption.IGNORE_CASE

// Small parsers for the spec strings stores print, like "1,200 Watts x 1 Channel" or "Dual 2 Ω".
// Each one returns null unless the text clearly says the thing, so a part with an unclear spec
// gets skipped instead of guessed.

/** The amplifier loads the fit rules work with. */
val AMP_LOADS = setOf(0.5, 1.0, 2.0, 4.0)

private const val OHM = """\s*-?\s*(?:ohms?\b|[ΩΩ])"""

/** The first number in the text: "95dB" → 95.0, "1,200" → 1200.0. */
fun number(text: String?): Double? =
    text?.let { Regex("""\d[\d,]*(?:\.\d+)?|\.\d+""").find(it) }?.value?.replace(",", "")?.toDouble()

/** "1,200 Watts x 1 Channel" → 1200. A bare number counts too, for rows already labelled in watts. */
fun watts(text: String?): Int? {
    if (text == null) return null
    val digits = Regex("""(\d[\d,]*)\s*(?:w|watts?)\b""", IGNORE_CASE).find(text)?.groupValues?.get(1)
        ?: text.trim().takeIf { it.matches(Regex("""\d[\d,]*(?:\.\d+)?""")) }
        ?: return null
    return digits.replace(",", "").toDouble().toInt()
}

/** A speaker's RMS rating for one speaker. A rating written for the pair, like "60 Watts (Pair)", is halved. */
fun wattsPerSpeaker(text: String?): Int? {
    val watts = watts(text) ?: return null
    return if (text.orEmpty().contains("pair", ignoreCase = true)) watts / 2 else watts
}

/** "Single 4 Ω", "4-Ohm", "2 ohms" → the first impedance in the text. */
fun ohms(text: String?): Double? =
    text?.let { Regex("""(\d+(?:\.\d+)?)$OHM""", IGNORE_CASE).find(it) }?.groupValues?.get(1)?.toDouble()

data class VoiceCoils(val count: Int, val ohms: Double) {
    /** "D2" for dual 2 Ω coils, "S4" for a single 4 Ω coil. */
    val code: String get() = (if (count == 2) "D" else "S") + trimmed(ohms)
}

/** "Dual 2 Ω", "DVC 4-ohm", "2 + 2 Ohms", "Single 4-Ohm", "D4" → coil count and ohms per coil. */
fun voiceCoils(text: String?): VoiceCoils? {
    if (text == null) return null
    val code = Regex("""\b([DS])(\d)\b""").find(text)
    val count = when {
        Regex("""dual|\bdvc\b|\d\s*\+\s*\d""", IGNORE_CASE).containsMatchIn(text) -> 2
        Regex("""single|\bsvc\b""", IGNORE_CASE).containsMatchIn(text) -> 1
        code != null -> if (code.groupValues[1] == "D") 2 else 1
        else -> return null
    }
    val ohms = ohms(text) ?: code?.groupValues?.get(2)?.toDouble() ?: return null
    return VoiceCoils(count, ohms)
}

/** Model codes that spell out the coils: Sundown's "SW-HZS12D4" or DS18's "PSW12.4S" and "IXS10.2D". */
fun voiceCoilsInCode(code: String?): VoiceCoils? {
    if (code == null) return null
    Regex("""([DS])(\d)$""").find(code)?.let { return VoiceCoils(if (it.groupValues[1] == "D") 2 else 1, it.groupValues[2].toDouble()) }
    Regex("""\.(\d)([DS])""").find(code)?.let { return VoiceCoils(if (it.groupValues[2] == "D") 2 else 1, it.groupValues[1].toDouble()) }
    return null
}

/** "1.25 Cubic Ft", "1.0cu ft", "0.66 ft3", "28.3 Liters, 0.82 Cu. Ft." → cubic feet. */
fun cubicFeet(text: String?): Double? =
    text?.let { Regex("""(\d*\.?\d+)\s*(?:cu\.?\s*f(?:ee)?t|cubic\s*f(?:ee)?t|ft3|ft³)""", IGNORE_CASE).find(it) }
        ?.groupValues?.get(1)?.toDouble()

/** "7.61\"", "6-1/8\"", "15-Inch", "12″" → inches. */
fun inches(text: String?): Double? {
    val match = text?.let { Regex("""(\d+(?:\.\d+)?)(?:[- ](\d+)/(\d+))?\s*(?:["”″]|''|-?inch(?:es)?\b|in\b)""", IGNORE_CASE).find(it) }
        ?: return null
    val (whole, numerator, denominator) = match.destructured
    return whole.toDouble() + if (numerator.isEmpty()) 0.0 else numerator.toDouble() / denominator.toDouble()
}

/** A subwoofer size in whole inches. 6.5" subs give null because the catalog only lists whole sizes. */
fun subSize(text: String?): Int? = inches(text)?.takeIf { it % 1.0 == 0.0 }?.toInt()

private val SUB_COUNTS = mapOf("single" to 1, "dual" to 2, "two" to 2, "triple" to 3, "three" to 3, "quad" to 4, "four" to 4)

/** "Single 12\"", "Dual 10\"", "Three 10\"", "Quad" → how many subs a box holds. */
fun subCount(text: String?): Int? {
    val word = text?.let { Regex("""\b(single|dual|two|triple|three|quad|four)""", IGNORE_CASE).find(it) }?.groupValues?.get(1) ?: return null
    return SUB_COUNTS.getValue(word.lowercase())
}

/** "6.5\"", "6-1/2\"", "6\" x 9\"", "6x9" → a size the catalog lists, or null. */
fun speakerSize(text: String?): SpeakerSize? {
    if (text == null) return null
    val oval = Regex("""(\d+)\s*(?:["”]|in)?\s*x\s*(\d+)""", IGNORE_CASE).find(text)
    val key = oval?.let { "${it.groupValues[1]}x${it.groupValues[2]}" } ?: inches(text)?.let(::trimmed) ?: return null
    return SpeakerSize.entries.firstOrNull { it.label.removeSuffix("\"") == key }
}

/** "1/0 GA", "0-GA", "4 Gauge", "8AWG", "14G", or a bare "2/0" → wire gauge, with 1/0 as 0. */
fun gauge(text: String?): Int? {
    if (text == null) return null
    val match = Regex("""([1-4]/0|\d+)\s*(?:xl\s*)?-?\s*(?:ga|gauge|awg|g)\b""", IGNORE_CASE).find(text)
        ?: Regex("""\b([1-4]/0)\b""").find(text)
        ?: return null
    val number = match.groupValues[1]
    // 1/0 is stored as 0 and 2/0 as -1, so a smaller number is always a thicker wire.
    return if (number.endsWith("/0")) 1 - number.first().digitToInt() else number.toInt()
}

/** "100 Amp", "150A", "2 x 25A (50A)", "40A x 3" → total fuse rating in amps. */
fun amps(text: String?): Int? {
    if (text == null) return null
    Regex("""(\d+)\s*x\s*(\d+)\s*a\b""", IGNORE_CASE).find(text)?.let { return it.product() }
    Regex("""(\d+)\s*a\s*x\s*(\d+)""", IGNORE_CASE).find(text)?.let { return it.product() }
    return Regex("""(\d+)\s*(?:a|amps?)\b""", IGNORE_CASE).find(text)?.groupValues?.get(1)?.toInt()
}

private fun MatchResult.product() = groupValues[1].toInt() * groupValues[2].toInt()

/** Every fuse rating a kit description mentions, so a kit that names two different fuses can be skipped. */
fun fuseRatings(text: String): Set<Int> =
    Regex("""(\d{2,3})\s*-?\s*(?:a|amps?)\b""", IGNORE_CASE).findAll(text).map { it.groupValues[1].toInt() }.toSet()

/** "17 Feet", "6ft" → feet. */
fun feet(text: String?): Int? =
    text?.let { Regex("""(\d+)\s*(?:feet|foot|ft)\b""", IGNORE_CASE).find(it) }?.groupValues?.get(1)?.toInt()

/**
 * Feet of [cable] ("power" or "ground") in a kit's contents list: "17 ft. Red Power Cable",
 * "17 feet of 0-gauge red power cable", "2x 4 ft ground" (two 4 ft runs, so 8).
 */
fun cableFeet(text: String, cable: String): Int? {
    val match = Regex("""(?:(\d+)\s*x\s*)?(\d+)\s*(?:ft|feet)\.?\s+(?:of\s+)?(?:[\w/-]+\s+){0,4}?$cable\b""", IGNORE_CASE)
        .find(text) ?: return null
    val runs = match.groupValues[1].toIntOrNull() ?: 1
    return runs * match.groupValues[2].toInt()
}

/** "2V", "4 Volts" → volts. */
fun volts(text: String?): Double? =
    text?.let { Regex("""(\d+(?:\.\d+)?)\s*v(?:olts?)?\b""", IGNORE_CASE).find(it) }?.groupValues?.get(1)?.toDouble()

/** "39 Hz" → 39.0. */
fun hertz(text: String?): Double? =
    text?.let { Regex("""(\d+(?:\.\d+)?)\s*hz""", IGNORE_CASE).find(it) }?.groupValues?.get(1)?.toDouble()

/** RCA outputs "6-ch" → 3 pairs. */
fun preoutPairs(text: String?): Int? =
    text?.let { Regex("""(\d+)\s*-?\s*ch""", IGNORE_CASE).find(it) }?.let { (it.groupValues[1].toInt() + 1) / 2 }

private const val PREOUTS = """pre[- ]?(?:amp\s*)?out(?:put)?s?\b"""
private val COUNT_WORDS = mapOf("one" to 1, "two" to 2, "three" to 3, "four" to 4)

/**
 * Pairs of RCA preouts named in a head unit's description: "3 Preouts 5.0V", "three sets of
 * true 4V preamp outputs", "4V/6CH Preamp Outputs", "Front, Rear, Sub Preouts". In "2 Preouts
 * 2.5V & Subwoofer Out" or "2Preouts + Sub WF" the sub output counts as a third pair. A spec
 * line like "Pre-Outs: 3" or "Preamp Outputs: 6-ch" is read first, since it's the surest.
 */
fun preoutCount(text: String?): Int? {
    if (text == null) return null
    Regex("""$PREOUTS\s*:\s*(\d)\s*-?\s*ch""", IGNORE_CASE).find(text)?.let { return (it.groupValues[1].toInt() + 1) / 2 }
    // The (?!\.\d) keeps "Preout: 2.5V" from reading as 2.
    Regex("""$PREOUTS\s*:\s*(\d)\b(?!\.\d)""", IGNORE_CASE).find(text)?.let { return it.groupValues[1].toInt() }
    Regex("""(\d)\s*-?\s*channel\s+$PREOUTS""", IGNORE_CASE).find(text)?.let { return (it.groupValues[1].toInt() + 1) / 2 }
    val counted = Regex(
        """\b(\d|one|two|three|four)\s*(?:sets?\s+of\s+)?(?:true\s+)?(?:\d(?:\.\d+)?\s*-?\s*v(?:olts?)?\s+)?(?:rca\s+)?$PREOUTS""" +
            """((?:\s*-?\s*\d(?:\.\d+)?\s*v)?\s*(?:\([^)]*\))?\s*[&+]\s*sub(?:woofer)?\s*(?:out|wf))?""",
        IGNORE_CASE,
    ).find(text)
    if (counted != null) {
        val count = counted.groupValues[1].lowercase().let { COUNT_WORDS[it] ?: it.toInt() }
        return count + if (counted.groupValues[2].isEmpty()) 0 else 1
    }
    Regex("""(\d)\s*-?\s*ch\b[^.]{0,15}?$PREOUTS""", IGNORE_CASE).find(text)?.let { return (it.groupValues[1].toInt() + 1) / 2 }
    val listed = Regex("""((?:front|rear|sub(?:woofer)?)(?:\s*(?:,?\s*and|,|&)\s*(?:front|rear|sub(?:woofer)?))+)\s+$PREOUTS""", IGNORE_CASE)
        .find(text) ?: return null
    return Regex("""front|rear|sub""", IGNORE_CASE).findAll(listed.groupValues[1]).count()
}

/**
 * "Preouts 5.0V", "Preouts - 2.5V", "true 4V preamp outputs", "5 Volt RCA Pre-outs", "4V/6CH Preamp
 * Outputs", "Preout level (V): 5V", or JVC's "4.0V High-Voltage 3 Pre-Outs" → volts.
 */
fun preoutVolts(text: String?): Double? {
    if (text == null) return null
    val after = Regex("""$PREOUTS\s*-?\s*(\d(?:\.\d+)?)\s*v(?:olts?)?\b""", IGNORE_CASE).find(text)
    val before = Regex("""(\d(?:\.\d+)?)\s*-?\s*v(?:olts?)?\b(?:\s*/\s*\d\s*ch)?\s+(?:rca\s+)?$PREOUTS""", IGNORE_CASE).find(text)
    val level = Regex("""$PREOUTS\s*(?:level|voltage)\D{0,25}?(\d(?:\.\d+)?)\s*v\b""", IGNORE_CASE).find(text)
    val highVoltage = Regex("""(\d(?:\.\d+)?)\s*v\s+high[- ]voltage\s+\d\s+$PREOUTS""", IGNORE_CASE).find(text)
    return (after ?: before ?: level ?: highVoltage)?.groupValues?.get(1)?.toDouble()
}

/** "4-Channel", "2CH", "Monoblock", "1" → channel count. */
fun channelCount(text: String?): Int? {
    if (text == null) return null
    if (Regex("""\bmono""", IGNORE_CASE).containsMatchIn(text)) return 1
    Regex("""(\d+)\s*-?\s*ch(?:annels?)?\b""", IGNORE_CASE).find(text)?.let { return it.groupValues[1].toInt() }
    return text.trim().toIntOrNull()
}

/** "2-DIN", "Double DIN", "Single-DIN" → chassis size. */
fun dinSize(text: String?): DinSize? = when {
    text == null -> null
    Regex("""(?:2|double)[- ]?din""", IGNORE_CASE).containsMatchIn(text) -> DinSize.DoubleDin
    Regex("""(?:1|single)[- ]?din""", IGNORE_CASE).containsMatchIn(text) -> DinSize.SingleDin
    else -> null
}

/**
 * A class stated in text: "Class D", "Class-D", "Class A/B". Null when the text names no class,
 * or names both, which 5-channel amps often do.
 */
fun ampClass(text: String?): AmpClass? {
    if (text == null) return null
    val d = Regex("""\bclass[- ]?d\b|\(d\)""", IGNORE_CASE).containsMatchIn(text)
    val ab = Regex("""\bclass[- ]?a/?b\b|\(a/?b\)""", IGNORE_CASE).containsMatchIn(text)
    return when {
        d && !ab -> AmpClass.D
        ab && !d -> AmpClass.AB
        else -> null
    }
}

/** A spec row that holds only the class: "D", "A/B", "Digital (D)", "Analog (AB)", or just "Digital". */
fun classField(value: String?): AmpClass? = when {
    value == null -> null
    value.trim().equals("digital", ignoreCase = true) -> AmpClass.D
    else -> ampClass("Class $value")
}

/** Model codes that end their power figure with the class: "RP-1200.1D", "SFB-1000D", "RP-150.4AB". */
fun ampClassInModel(model: String): AmpClass? =
    Regex("""\d(D|AB)\b""").find(model)?.let { if (it.groupValues[1] == "D") AmpClass.D else AmpClass.AB }

/**
 * "2-Way Coaxial Speakers" → Coaxial. A "two-way car speaker" that doesn't say component is one
 * speaker with its tweeter built in, so it counts as coaxial too. Tweeters, horns and drivers
 * aren't listed, so they give null.
 */
fun speakerKind(text: String?): SpeakerKind? {
    if (text == null) return null
    val speakerWords = Regex("""coax|speaker system|component (?:speaker|set)|mid[- ]?(?:range|bass)|loudspeaker|pro audio""", IGNORE_CASE)
    if (Regex("""tweeter|horn|driver""", IGNORE_CASE).containsMatchIn(text) && !speakerWords.containsMatchIn(text)) return null
    return when {
        Regex("""coax""", IGNORE_CASE).containsMatchIn(text) -> SpeakerKind.Coaxial
        Regex("""component""", IGNORE_CASE).containsMatchIn(text) -> SpeakerKind.Component
        Regex("""mid[- ]?(?:range|bass)""", IGNORE_CASE).containsMatchIn(text) -> SpeakerKind.Midrange
        // A "pro audio speaker" or "pro audio driver" is a midrange, as long as it isn't a horn.
        Regex("""pro audio""", IGNORE_CASE).containsMatchIn(text) &&
            !Regex("""tweeter|horn|compression""", IGNORE_CASE).containsMatchIn(text) -> SpeakerKind.Midrange
        Regex("""\b(?:2|two|3|three)[- ]way\b""", IGNORE_CASE).containsMatchIn(text) -> SpeakerKind.Coaxial
        else -> null
    }
}

/**
 * "Super Bullet Tweeter" → Bullet, "Super Tweeter" or a horn → Horn, "Silk Dome" → Dome. Null when
 * the text doesn't say, or for a bare compression driver that still needs a horn.
 */
fun tweeterKind(text: String?): TweeterKind? = when {
    text == null -> null
    Regex("""\bdriver\b""", IGNORE_CASE).containsMatchIn(text) && !Regex("""tweeter""", IGNORE_CASE).containsMatchIn(text) -> null
    Regex("""bullet""", IGNORE_CASE).containsMatchIn(text) -> TweeterKind.Bullet
    Regex("""super\s*tweeter|horn|compression""", IGNORE_CASE).containsMatchIn(text) -> TweeterKind.Horn
    Regex("""dome""", IGNORE_CASE).containsMatchIn(text) -> TweeterKind.Dome
    else -> null
}

/**
 * Whether a price is for one driver, from a short value or title: "Single", "Single Unit" and
 * "each" say yes, "Pair" says no. Null when it says neither, or both.
 */
fun soldSingly(text: String?): Boolean? {
    if (text == null) return null
    soldSinglyInText(text)?.let { return it }
    val single = Regex("""\bsingle\b|\beach\b""", IGNORE_CASE).containsMatchIn(text)
    val pair = Regex("""\bpairs?\b""", IGNORE_CASE).containsMatchIn(text)
    return if (single == pair) null else single
}

/**
 * The same, from a long description, where only a plain statement counts: "sold individually"
 * or "sold in pairs". Words like "each" turn up in marketing copy too often to trust there.
 */
fun soldSinglyInText(text: String?): Boolean? {
    val match = text?.let { Regex("""sold\s+(individually|singly|as\s+a\s+single|as\s+a\s+pair|in\s+pairs?)""", IGNORE_CASE).find(it) }
        ?: return null
    return !match.groupValues[1].contains("pair", ignoreCase = true)
}

fun boxType(text: String?): BoxType? = when {
    text == null -> null
    Regex("""band ?pass""", IGNORE_CASE).containsMatchIn(text) -> BoxType.Bandpass
    Regex("""ported|vented""", IGNORE_CASE).containsMatchIn(text) -> BoxType.Ported
    Regex("""sealed""", IGNORE_CASE).containsMatchIn(text) -> BoxType.Sealed
    else -> null
}

/** Stops reading a wire unless it's OFC. CCA is left out on purpose, so it gets its own reason. */
fun requireOfc(text: String?) {
    when (wireMaterial(text)) {
        WireMaterial.Ofc -> Unit
        WireMaterial.Cca -> skip(CCA_LEFT_OUT)
        null -> skip("wire material not stated")
    }
}

const val CCA_LEFT_OUT = "CCA wire isn't listed"

/** "Speaker Wire", "Primary / Remote Wire", "Power/Ground Wire". Null when the name doesn't say. */
fun wireUse(text: String?): WireUse? = when {
    text == null -> null
    Regex("""speaker""", IGNORE_CASE).containsMatchIn(text) -> WireUse.Speaker
    Regex("""remote|primary|turn-on""", IGNORE_CASE).containsMatchIn(text) -> WireUse.Remote
    Regex("""power|ground|battery""", IGNORE_CASE).containsMatchIn(text) -> WireUse.PowerGround
    else -> null
}

/** Wired CarPlay or Android Auto is assumed wherever it's named, since the wireless units take a cable too. */
fun headUnitFeatures(text: String): Set<HeadUnitFeature> = buildSet {
    if (Regex("""carplay""", IGNORE_CASE).containsMatchIn(text)) add(HeadUnitFeature.CarPlay)
    if (Regex("""wireless\s+(?:apple\s+)?carplay""", IGNORE_CASE).containsMatchIn(text)) add(HeadUnitFeature.WirelessCarPlay)
    if (Regex("""android\s+auto""", IGNORE_CASE).containsMatchIn(text)) add(HeadUnitFeature.AndroidAuto)
    if (WIRELESS_ANDROID_AUTO.containsMatchIn(text)) add(HeadUnitFeature.WirelessAndroidAuto)
    if (Regex("""bluetooth""", IGNORE_CASE).containsMatchIn(text)) add(HeadUnitFeature.Bluetooth)
}

// "Wireless Android Auto", or "Wireless Apple CarPlay & Android Auto" where one "wireless" covers both.
private val WIRELESS_ANDROID_AUTO =
    Regex("""wireless\s+(?:apple\s+carplay\W{0,3}\s*(?:and|&|/)\s*)?android\s+auto""", IGNORE_CASE)

/** "OFC", "oxygen free copper", "CCA", "copper clad aluminum". Null when the text names both or neither. */
fun wireMaterial(text: String?): WireMaterial? {
    if (text == null) return null
    val ofc = Regex("""\bofc\b|oxygen[- ]free|100% copper""", IGNORE_CASE).containsMatchIn(text)
    val cca = Regex("""\bcca\b|copper[- ]clad""", IGNORE_CASE).containsMatchIn(text)
    return when {
        ofc && !cca -> WireMaterial.Ofc
        cca && !ofc -> WireMaterial.Cca
        else -> null
    }
}

/** A table row like "RMS Power at 2 Ohms" = "800 Watts x 1 Channel" → 800 W into 2 Ω. Bridged rows don't match. */
fun ratingFromRow(label: String, value: String): PowerRating? {
    val ohms = Regex("""rms power (?:at|@) ?(\d+(?:\.\d+)?) ?-?ohms?""").matchEntire(normalizeLabel(label))
        ?.groupValues?.get(1)?.toDouble() ?: return null
    return watts(value)?.let { PowerRating(ohms, it) }
}

/** A rating found in running text. [channels] is null when the text didn't say ("1 Ohm: 1500W"). */
data class TextRating(val ohms: Double, val watts: Int, val channels: Int?)

/**
 * Ratings written in running text: "1,000 x 1 @ 2 ohms RMS", "120W x 4 @ 14.4V - 2 ohms" and
 * "4 ohms: 800W x 1". Only when none of those appear does a looser form count, "600 @ 1 ohms RMS"
 * or "10,000 watts RMS at 1 ohm", since without the "x 1" a stray number could pair with an
 * impedance. Bridged, linked and strapped ratings are left out.
 */
fun ratingsInText(text: String): List<TextRating> {
    val wattsFirst = Regex(
        """(\d[\d,]*)\s*(?:w(?:atts?)?)?\s*(?:rms\s*)?x\s*(\d+)\s*(?:-?\s*ch(?:annels?)?\b)?[^;\n]{0,16}?(?:@|\bat\b|-)\s*(\d+(?:\.\d+)?)$OHM""",
        IGNORE_CASE,
    )
    val ohmsFirst = Regex("""(\d+(?:\.\d+)?)$OHM\s*:\s*(\d[\d,]*)\s*w(?:atts?)?\b(?:\s*(?:rms\s*)?x\s*(\d+))?""", IGNORE_CASE)
    val strict = wattsFirst.findAll(text).filterNot { it.isCombined(text) }.map {
        TextRating(it.groupValues[3].toDouble(), it.groupValues[1].replace(",", "").toInt(), it.groupValues[2].toInt())
    } + ohmsFirst.findAll(text).filterNot { it.isCombined(text) }.map {
        TextRating(it.groupValues[1].toDouble(), it.groupValues[2].replace(",", "").toInt(), it.groupValues[3].toIntOrNull())
    }
    if (strict.any()) return strict.distinct().toList()

    val loose = Regex(
        """(\d[\d,]*)\s*(?:w|watts?)?\s*(?:rms\s*(?:@|\bat\b)\s*(\d+(?:\.\d+)?)$OHM|(?:@|\bat\b)\s*(\d+(?:\.\d+)?)$OHM\s*rms)""",
        IGNORE_CASE,
    )
    return loose.findAll(text).filterNot { it.isCombined(text) }.map {
        val ohms = it.groupValues[2].ifEmpty { it.groupValues[3] }
        TextRating(ohms.toDouble(), it.groupValues[1].replace(",", "").toInt(), channels = null)
    }.distinct().toList()
}

/**
 * True when the words right after a rating, up to the next number or the end of the sentence,
 * say it's bridged, linked or strapped: "450 x 2 @ 4 ohms RMS (Bridged)".
 */
private fun MatchResult.isCombined(text: String): Boolean {
    val after = text.substring(range.last + 1).takeWhile { !it.isDigit() && it != '.' && it != ';' }.take(25)
    return Regex("""bridg|link|strap""", IGNORE_CASE).containsMatchIn(after)
}

/**
 * Per-channel ratings for an amp with [channels] channels, 4 Ω first. Null when two different
 * figures claim the same load, since then there's no telling which one is right.
 */
fun ampRatings(found: List<TextRating>, channels: Int): List<PowerRating>? {
    val byLoad = found.filter { (it.channels == null || it.channels == channels) && it.ohms in AMP_LOADS }
        .groupBy { it.ohms }
    if (byLoad.values.any { ratings -> ratings.map { it.watts }.distinct().size > 1 }) return null
    return byLoad.map { (ohms, ratings) -> PowerRating(ohms, ratings.first().watts) }.sortedByDescending { it.ohms }
}

/** 2.0 → "2", 6.5 → "6.5". */
fun trimmed(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

package com.caravpicker.tools.importer

import com.caravpicker.core.domain.DspSpecs
import com.caravpicker.core.domain.LineOutputConverterSpecs
import kotlin.text.RegexOption.IGNORE_CASE

// Parsers for line output converters and DSPs. Stores describe both in running text, so each
// parser gives null unless the text clearly says the thing, like the ones in SpecText.

/** How many channels a DSP takes in and sends out. */
data class DspChannels(val inputs: Int, val outputs: Int)

private const val CHANNELS = """\s*-?\s*(?:ch(?:annels?)?\.?\s*)?"""

// Both counts side by side: "8 Input 10 Output", "4-In/5-Out", "2-Channel In and 6-Channel Out".
private val IN_THEN_OUT = Regex(
    """\b(\d{1,2})${CHANNELS}in(?:puts?)?\b[\s,/&]*(?:and\s+)?(\d{1,2})${CHANNELS}out(?:puts?)?\b""",
    IGNORE_CASE,
)

// "8 by 10 Ch.", "8TO12" and "6x8 DSP". A bare "30 x 2 channels" is an equalizer's bands, so "x" needs "DSP" after it.
private val IN_BY_OUT = Regex(
    """\b(\d{1,2})\s*(?:by|to)\s*(\d{1,2})\b\s*(?:ch\b|channel|dsp|matrix|aerospace)|\b(\d{1,2})\s*x\s*(\d{1,2})\s*(?:dsp|matrix)""",
    IGNORE_CASE,
)

// Model codes that spell it out: PRV's "DSP 2.8X", DS18's "DSP4.8BTM", Taramps' "PRO 2.4S", Mosconi's "4|6 DSP".
private val IN_OUT_CODE = Regex("""\b(?:DSP|PRO)\s?(\d)\.(\d{1,2})|\b(\d)\|(\d{1,2})\s+DSP\b""", IGNORE_CASE)

// Each count in its own sentence: "Accepts four high-level inputs" and, later, "Eight analog
// preamp outputs". Only words that describe a signal can sit between the count and the noun,
// so "30 seconds with no input" doesn't count as 30 inputs.
private const val COUNT = """(\d{1,2}|two|four|five|six|eight|nine|ten|twelve)"""
private const val SIGNAL_WORDS =
    """(?:(?:(?:high|low|speaker|line)[- ]level|speaker-|\(speaker\)|rca|analog|audio|independent|independently|assignable|""" +
        """balanced|main|processed|adjustable|configurable|fully|preamp|channels?|of|or)\s+){0,4}"""
private val INPUTS = Regex("""\b$COUNT\s+${SIGNAL_WORDS}inputs?\b""", IGNORE_CASE)
private val OUTPUTS = Regex("""\b$COUNT\s+${SIGNAL_WORDS}outputs?\b""", IGNORE_CASE)
private val COUNT_WORDS = mapOf("two" to 2, "four" to 4, "five" to 5, "six" to 6, "eight" to 8, "nine" to 9, "ten" to 10, "twelve" to 12)

private fun count(text: String): Int = text.toIntOrNull() ?: COUNT_WORDS.getValue(text.lowercase())

/**
 * "8 Input 10 Output", "4-In/5-Out", "6 CHANNELS IN, 8 CHANNELS OUT", "8 by 10 Ch.", a model like
 * "DSP 2.8X", or "8 high-level inputs" with "10 RCA outputs" further on → the channels in and out.
 * Null when the text only gives one of them.
 */
fun dspChannels(text: String?): DspChannels? {
    if (text == null) return null
    val together = IN_THEN_OUT.find(text) ?: IN_BY_OUT.find(text) ?: IN_OUT_CODE.find(text)
    if (together != null) {
        val numbers = together.groupValues.drop(1).filter { it.isNotEmpty() }
        return DspChannels(numbers[0].toInt(), numbers[1].toInt())
    }
    // "1 optical input" names one jack, not the channel count, so a count has to be at least 2.
    val inputs = INPUTS.findAll(text).map { count(it.groupValues[1]) }.firstOrNull { it >= 2 } ?: return null
    val outputs = OUTPUTS.findAll(text).map { count(it.groupValues[1]) }.firstOrNull { it >= 2 } ?: return null
    return DspChannels(inputs, outputs)
}

private val SPEAKER_LEVEL = Regex("""\b(?:high|hi|speaker)[- ]?level|\bhi(?:gh)?[- ]to[- ]low|speaker wire""", IGNORE_CASE)

/** True when the text says the part takes a radio's speaker wires: "high-level inputs", "speaker level". */
fun takesSpeakerLevel(text: String): Boolean = SPEAKER_LEVEL.containsMatchIn(text)

private val ADD_ON = Regex("""optional|sold separately|not included|requires|adapter|dongle""", IGNORE_CASE)

/**
 * True when a sentence names Bluetooth as built in. "Optional AC-BT24 Bluetooth Streamer" and
 * "Bluetooth adapter sold separately" are add-ons, so sentences like those don't count.
 */
fun hasBluetooth(text: String): Boolean =
    text.split(Regex("""[.!?|]\s+""")).any { sentence ->
        sentence.contains("bluetooth", ignoreCase = true) && !ADD_ON.containsMatchIn(sentence)
    }

fun dspSpecs(title: String, text: String): DspSpecs {
    val channels = dspChannels(title) ?: dspChannels(text) ?: skip("channels in and out not stated")
    return DspSpecs(
        inputs = channels.inputs,
        outputs = channels.outputs,
        speakerLevelInputs = takesSpeakerLevel("$title $text"),
        bluetooth = hasBluetooth("$title. $text"),
    )
}

private val NUMBER_WORDS = mapOf("two" to 2, "four" to 4, "five" to 5, "six" to 6, "eight" to 8)

/** "2-Channel", "4CH", "Eight Channel" → how many channels a converter has. */
fun converterChannels(text: String?): Int? {
    if (text == null) return null
    Regex("""\b(two|four|five|six|eight)[- ]channel""", IGNORE_CASE).find(text)?.let {
        return NUMBER_WORDS.getValue(it.groupValues[1].lowercase())
    }
    return Regex("""\b(\d)\s*-?\s*ch(?:annels?)?\b""", IGNORE_CASE).find(text)?.groupValues?.get(1)?.toInt()
}

// A converter that needs 12 V power says so one of these ways. "Active" has to describe the
// converter or its inputs, since "when DC offset is active" turns up on passive ones too.
private val NEEDS_POWER = Regex(
    """\bactive\s+(?:\d\s*-?\s*ch(?:annels?)?\s+)?(?:[a-z-]+\s+)?(?:line|loc\b|converter|speaker|input)|""" +
        """(?:standby )?current(?: draw| consumption)?:|fuse rating|bass (?:restoration|enhancer|boost)|bass ?lift|accubass|""" +
        """line driver|\bdsp\b|power/ground|power connectors?|\+?12\s?v(?:dc)? (?:power|input|constant)|power (?:and|&) ground""",
    IGNORE_CASE,
)

// A converter built on transformers passes the signal through without a power wire.
private val NO_POWER = Regex(
    """\bpassive\b|\btransformers?\b|no (?:12 ?v |separate )?power(?: source| supply| connection)?(?: is)? (?:needed|required)|""" +
        """requires? no (?:separate )?power(?: source| supply| connection)?|(?:doesn't|does not) (?:need|require) power""",
    IGNORE_CASE,
)

/**
 * True for an active converter and false for a passive one. Null when the text says neither, or
 * says both, which pages do when they compare the two kinds.
 */
fun converterIsActive(text: String): Boolean? {
    val passive = NO_POWER.containsMatchIn(text)
    // "No 12V power source needed" names power only to rule it out, so those words come out first.
    val active = NEEDS_POWER.containsMatchIn(text.replace(NO_POWER, " "))
    return if (active == passive) null else active
}

/** "Up to 55 watts RMS per channel", "40 Vrms / 400 W", "60 Watt" → the most speaker power it takes. */
fun converterMaxWatts(text: String?): Int? =
    text?.let { Regex("""(\d{2,4})\s*-?\s*(?:w|watts?)\b""", IGNORE_CASE).find(it) }?.groupValues?.get(1)?.toInt()

private val REMOTE_TURN_ON = Regex(
    """remote (?:turn[- ]?on|out(?:put)?\b|trigger)|turn[- ]?on (?:lead|output|trigger|circuit|signal|wire)|auto(?:matic)? turn[- ]?on|""" +
        """signal[- ]sens|\bgto\b|12[- ]?v(?:olt|dc)? (?:remote|trigger|turn[- ]?on)""",
    IGNORE_CASE,
)

fun converterSpecs(title: String, text: String): LineOutputConverterSpecs {
    val all = "$title $text"
    return LineOutputConverterSpecs(
        // "4 Input / 4 Output Line Output Converter" counts its outputs as the channels.
        channels = converterChannels(title) ?: dspChannels(title)?.outputs ?: converterChannels(text) ?: skip("channel count not stated"),
        active = converterIsActive(title) ?: converterIsActive(all),
        maxInputWatts = converterMaxWatts(title) ?: converterMaxWatts(text),
        remoteTurnOn = REMOTE_TURN_ON.containsMatchIn(all),
    )
}

/** The kinds of signal part a store title can name. */
enum class SignalKind { Converter, Dsp }

private val CONVERTER_TITLE = Regex("""line[- ]?out(?:put)?[- ]converter|\bloc\b|hi(?:gh)?[- ]to[- ]low""", IGNORE_CASE)
private val DSP_TITLE = Regex("""digital (?:signal|sound|audio) processor|\bdsp\b|\baudio processor\b""", IGNORE_CASE)

// Add-ons for a converter or DSP, parts cut for one vehicle, bundles and used stock.
private val NOT_LISTED = Regex(
    """remote control|controller|\bknob\b|cable|adapt[eo]r|connector|expansion|switch|harness|interface|bypass|load generating|""" +
        """\bno loc\b|plug[- ](?:and|&|n)[- ]play|harley|\bkit for\b|marine|powersports|open box|refurbished|b-?stock|combo|package|bundle""",
    IGNORE_CASE,
)

// An amp or a radio with a DSP built in is listed as an amp or a radio.
private val DSP_BUILT_INTO = Regex("""amplifier|\bamp\b|receiver|head unit|subwoofer|speaker""", IGNORE_CASE)

/** Whether a store title names a line output converter or a standalone DSP. Null for anything else. */
fun signalKind(title: String): SignalKind? = when {
    // What comes after "with" is in the box, like "with Remote Level Controller", so it isn't the part itself.
    NOT_LISTED.containsMatchIn(title.substringBefore(" with ").substringBefore(" w/")) -> null
    CONVERTER_TITLE.containsMatchIn(title) -> SignalKind.Converter
    DSP_TITLE.containsMatchIn(title) && !DSP_BUILT_INTO.containsMatchIn(title) -> SignalKind.Dsp
    else -> null
}

// The words where a title stops naming the model and starts describing it.
private val DESCRIBES = setOf(
    "line", "line-out", "lineout", "digital", "active", "passive", "high", "high-power", "high-to-low", "hi-res", "speaker", "smart",
    "oem", "bass", "audio", "processor", "signal", "full", "premium", "x-series", "series", "crossover", "bluetooth", "black",
    "with", "w/", "-", "//", "&", "+",
)
private val COUNT_WORD = Regex("""\d{1,2}|two|four|five|six|eight""", IGNORE_CASE)
private val COUNT_OF = Regex("""ch(?:annels?)?\.?|by|in(?:puts?)?|out(?:puts?)?|/""", IGNORE_CASE)
private val COUNTED = Regex("""\d{1,2}-?(?:ch(?:annel)?|in(?:put)?|input)\b.*|\d{2,4}w""", IGNORE_CASE)

/**
 * The model name inside a store title. Dealers write the brand first or the model first:
 * "AudioControl LC2i PRO 2-Channel Line Output Converter" and "46KISLOC2 KICKER Speaker
 * Wire-to-RCA Line-Out Converter" → "LC2i PRO" and "46KISLOC2". The name ends at the first word
 * that describes the part, or a count like "2-Channel", "4-In/5-Out" or "8 by 10".
 */
fun signalModel(title: String, brand: String): String {
    val at = title.indexOf(brand, ignoreCase = true)
    if (at > 0) return title.substring(0, at).trim()
    // "PAC Audio LP7-2" and "The EPICENTER Micro" lose the word that isn't part of the name.
    val rest = (if (at == 0) title.substring(brand.length) else title).trim().removePrefix("Audio ").removePrefix("The ")
    val words = rest.split(Regex("""\s+"""))
    val model = mutableListOf<String>()
    for ((index, word) in words.withIndex()) {
        val next = words.getOrNull(index + 1).orEmpty()
        val startsDescription = word.trim(',').lowercase() in DESCRIBES || COUNTED.matches(word) ||
            (COUNT_WORD.matches(word) && COUNT_OF.matches(next))
        if (startsDescription) break
        model.add(word.trim(','))
    }
    return model.joinToString(" ")
}

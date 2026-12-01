package com.caravpicker.tools.importer

import com.caravpicker.core.domain.BatterySpecs
import com.caravpicker.core.domain.DistributionBlockSpecs
import com.caravpicker.core.domain.FuseKind
import com.caravpicker.core.domain.FuseSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.TerminalKind
import com.caravpicker.core.domain.TerminalSpecs
import kotlin.text.RegexOption.IGNORE_CASE

// Sky High and Down4Sound both name their batteries, fuses, blocks and terminals plainly in the
// title ("SHCA (1) 1/0 to (2) 4ga Distribution Block", "DOWN4SOUND | ANL 2 WAY FUSE HOLDER"), so
// one set of rules reads both stores.

/**
 * Specs for a battery, fuse, fuse holder, distribution block or terminal, from the part's [title]
 * and its description [text]. [options] is the text of the page's choices, like "10 PK | 25 PK",
 * which is the only place some packs give their size.
 */
fun powerSpecs(title: String, text: String, options: String = ""): PartSpecs {
    val name = title.lowercase()
    return when {
        // Fuse first: "ANL Fuse Holder (Ring Terminals)" is a holder, not a terminal.
        "fuse" in name -> fuseOrBlock(title, text)
        Regex("""terminal|ferrule|heat ?shrink|clamp|side post|battery distro""").containsMatchIn(name) -> terminal(title, options)
        // Most Full Throttle titles are just the model, like "Full Throttle FT100".
        "battery" in name || name.startsWith("full throttle") -> battery(title, text)
        Regex("""distribution|distro|ground(?:ing)? (?:block|bar)|positive block""").containsMatchIn(name) -> distributionBlock(title, text)
        else -> skip("not a battery, fuse, block or terminal")
    }
}

private fun battery(title: String, text: String) = BatterySpecs(
    chemistry = batteryChemistry(title) ?: batteryChemistry(text) ?: skip("battery chemistry not stated"),
    ampHours = ampHours(title) ?: ampHours(text) ?: skip("amp hours not stated"),
    groupSize = groupSize(title) ?: groupSize(text),
)

/**
 * A fuse, a fuse holder, or a fused block. A block counts as a distribution block only when it
 * splits fewer inputs into more outputs; one with a fuse per wire, in and out, is a holder.
 */
private fun fuseOrBlock(title: String, text: String): PartSpecs {
    val style = fuseStyle(title) ?: fuseStyle(text) ?: skip("fuse style not stated")
    val holder = Regex("""holder|block|\bbar\b""", IGNORE_CASE).containsMatchIn(title)
    if (!holder) {
        // A fuse whose rating is picked on the page has none here; only a title that names one rating counts.
        val ratings = fuseRatings(title)
        return FuseSpecs(FuseKind.Fuse, style, amps = ratings.singleOrNull(), count = packCount(title) ?: 1)
    }
    val wiring = blockWiring(title) ?: blockWiring(text)
    if (wiring != null && wiring.inputs < wiring.outputs) {
        return DistributionBlockSpecs(wiring.inputGauge, wiring.outputs, wiring.outputGauge, fused = true)
    }
    return FuseSpecs(FuseKind.Holder, style, count = holderSize(title, text) ?: wiring?.outputs ?: 1)
}

private fun distributionBlock(title: String, text: String): DistributionBlockSpecs {
    // Bus bars that take any ring terminal don't name a gauge, so they end up here too.
    val wiring = blockWiring(title) ?: blockWiring(text) ?: skip("input and output gauges not stated")
    if (wiring.outputs <= wiring.inputs) skip("no more outputs than inputs")
    return DistributionBlockSpecs(wiring.inputGauge, wiring.outputs, wiring.outputGauge, fused = false)
}

/** "Battery Terminal Ring Terminal" is a battery terminal, and "Ferrules With Heat Shrink" are ferrules. */
private fun terminal(title: String, options: String): TerminalSpecs {
    val name = title.lowercase()
    val kind = when {
        Regex("""battery (?:terminal|clamp|distro)|side post""").containsMatchIn(name) -> TerminalKind.BatteryTerminal
        "ferrule" in name -> TerminalKind.Ferrule
        "ring terminal" in name -> TerminalKind.RingTerminal
        Regex("""heat ?shrink""").containsMatchIn(name) -> TerminalKind.HeatShrink
        else -> skip("not a terminal")
    }
    return TerminalSpecs(kind, gauge = singleGauge(title), count = packCount(title) ?: packCount(options) ?: 1)
}

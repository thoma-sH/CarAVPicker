package com.caravpicker.core.ui

import androidx.annotation.StringRes
import com.caravpicker.core.domain.AlternatorSpecs
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.BatterySpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.BoxMaterial
import com.caravpicker.core.domain.BoxShape
import com.caravpicker.core.domain.DistributionBlockSpecs
import com.caravpicker.core.domain.DspSpecs
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.FuseSpecs
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.LineOutputConverterSpecs
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TerminalSpecs
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.core.domain.WireSpecs
import com.caravpicker.core.domain.WiringKitSpecs

/** One thing a parts list can be narrowed by, like brand, box type or RMS power. */
sealed interface Facet {
    val key: String

    @get:StringRes
    val label: Int
}

/**
 * Pick any of a part's values. A part with several values, like a head unit's features, has to
 * have every picked one when [matchAll] is set. Options list in number order ("8\"" before
 * "10\""), then alphabetically. [order] sets the order instead, for sizes like "Mono" and "4 ch".
 */
class ChoiceFacet(
    override val key: String,
    @StringRes override val label: Int,
    val matchAll: Boolean = false,
    val order: ((Product) -> Int)? = null,
    val values: (Product) -> List<String>,
) : Facet

/** Keep parts whose number falls in a range. Once the range is narrowed, parts without the number drop out. */
class RangeFacet(
    override val key: String,
    @StringRes override val label: Int,
    val unit: String,
    /** How finely the slider moves, which also sets how many decimals it shows. */
    val step: Double,
    val value: (Product) -> Double?,
) : Facet

/** Price, brand, tier and size, then the specs that matter for each kind of part, then the store and its rating. */
fun PartCategory.facets(): List<Facet> {
    val price = RangeFacet("price", R.string.facet_price, "$", step = 1.0) { it.pairPriceCents / 100.0 }
    val brand = ChoiceFacet("brand", R.string.facet_brand) { listOf(it.brand) }
    val tier = ChoiceFacet("tier", R.string.facet_tier, order = { it.tier?.ordinal ?: 0 }) { listOfNotNull(it.tier?.label()) }
    // Battery sizes are better as a range of amp hours, which the battery facets have.
    val size = if (this == PartCategory.Battery) {
        null
    } else {
        ChoiceFacet("size", sizeLabel(), order = { it.specs.sizeOrder() }) { listOf(it.specs.sizeLabel()) }
    }
    val rating = RangeFacet("rating", R.string.facet_rating, "★", step = 0.1) { it.rating?.stars }
    val store = ChoiceFacet("store", R.string.facet_store) { part -> part.atEveryStore().mapNotNull { it.store?.displayName } }
    val specs = when (this) {
        PartCategory.HeadUnit -> headUnitFacets
        PartCategory.Speaker -> speakerFacets
        PartCategory.Tweeter -> tweeterFacets
        PartCategory.Subwoofer -> subwooferFacets
        PartCategory.Amplifier -> amplifierFacets
        PartCategory.Dsp -> dspFacets
        PartCategory.LineOutputConverter -> converterFacets
        PartCategory.Enclosure -> enclosureFacets
        PartCategory.WiringKit -> wiringKitFacets
        PartCategory.Wire -> wireFacets
        PartCategory.Electrical -> big3Facets
        PartCategory.Battery -> batteryFacets
        PartCategory.Alternator -> alternatorFacets
        PartCategory.Fuse -> fuseFacets
        PartCategory.DistributionBlock -> blockFacets
        PartCategory.Terminal -> terminalFacets
    }
    return listOfNotNull(price, brand, tier, size) + specs + listOf(rating, store)
}

@StringRes
private fun PartCategory.sizeLabel(): Int = when (this) {
    PartCategory.HeadUnit -> R.string.facet_chassis
    PartCategory.Amplifier, PartCategory.LineOutputConverter -> R.string.facet_channels
    PartCategory.Dsp -> R.string.facet_outputs
    PartCategory.Enclosure -> R.string.facet_sub_size
    PartCategory.WiringKit, PartCategory.Wire, PartCategory.Electrical, PartCategory.Terminal -> R.string.facet_gauge
    PartCategory.Alternator -> R.string.facet_output
    PartCategory.Fuse -> R.string.facet_fuse_style
    PartCategory.DistributionBlock -> R.string.facet_input_gauge
    else -> R.string.facet_size
}

// Each facet reads one spec. These return a part's specs when it's that kind of part, or null.
private fun headUnit(part: Product) = part.specs as? HeadUnitSpecs
private fun speaker(part: Product) = part.specs as? SpeakerSpecs
private fun tweeter(part: Product) = part.specs as? TweeterSpecs
private fun sub(part: Product) = part.specs as? SubwooferSpecs
private fun amp(part: Product) = part.specs as? AmplifierSpecs
private fun dsp(part: Product) = part.specs as? DspSpecs
private fun converter(part: Product) = part.specs as? LineOutputConverterSpecs
private fun box(part: Product) = part.specs as? EnclosureSpecs
private fun kit(part: Product) = part.specs as? WiringKitSpecs
private fun big3(part: Product) = part.specs as? Big3KitSpecs
private fun wire(part: Product) = part.specs as? WireSpecs
private fun battery(part: Product) = part.specs as? BatterySpecs
private fun alternator(part: Product) = part.specs as? AlternatorSpecs
private fun fuse(part: Product) = part.specs as? FuseSpecs
private fun block(part: Product) = part.specs as? DistributionBlockSpecs
private fun terminal(part: Product) = part.specs as? TerminalSpecs

private val headUnitFacets = listOf(
    ChoiceFacet("features", R.string.facet_features, matchAll = true) { part ->
        headUnit(part)?.features?.sorted()?.map { it.label() }.orEmpty()
    },
    ChoiceFacet("preouts", R.string.facet_preouts) { part -> listOfNotNull(headUnit(part)?.let { pairsLabel(it.preoutPairs) }) },
    RangeFacet("preoutVolts", R.string.facet_preout_volts, "V", 0.1) { part -> headUnit(part)?.preoutVolts },
    RangeFacet("builtInPower", R.string.facet_built_in_power, "W", 1.0) { part -> headUnit(part)?.rmsWattsPerChannel?.toDouble() },
)

private val speakerFacets = listOf(
    ChoiceFacet("kind", R.string.facet_type) { part -> listOfNotNull(speaker(part)?.kind?.label()) },
    RangeFacet("rms", R.string.facet_rms, "W", 5.0) { part -> speaker(part)?.rmsWatts?.toDouble() },
    ChoiceFacet("impedance", R.string.facet_impedance) { part -> listOfNotNull(speaker(part)?.ohms?.ohmsLabel()) },
    RangeFacet("sensitivity", R.string.facet_sensitivity, "dB", 0.5) { part -> speaker(part)?.sensitivityDb },
    RangeFacet("mountingDepth", R.string.facet_mounting_depth, "\"", 0.1) { part -> speaker(part)?.mountingDepthInches },
    ChoiceFacet("soldAs", R.string.facet_sold_as) { part -> listOfNotNull(speaker(part)?.let { soldAsLabel(it.soldSingly) }) },
)

private val tweeterFacets = listOf(
    ChoiceFacet("kind", R.string.facet_type) { part -> listOfNotNull(tweeter(part)?.kind?.name) },
    RangeFacet("rms", R.string.facet_rms, "W", 5.0) { part -> tweeter(part)?.rmsWatts?.toDouble() },
    ChoiceFacet("impedance", R.string.facet_impedance) { part -> listOfNotNull(tweeter(part)?.ohms?.ohmsLabel()) },
    RangeFacet("sensitivity", R.string.facet_sensitivity, "dB", 0.5) { part -> tweeter(part)?.sensitivityDb },
    ChoiceFacet("soldAs", R.string.facet_sold_as) { part -> listOfNotNull(tweeter(part)?.let { soldAsLabel(it.soldSingly) }) },
)

private val subwooferFacets = listOf(
    ChoiceFacet("coil", R.string.facet_voice_coil) { part -> listOfNotNull(sub(part)?.coilLabel()) },
    RangeFacet("rms", R.string.facet_rms, "W", 25.0) { part -> sub(part)?.rmsWatts?.toDouble() },
    RangeFacet("mountingDepth", R.string.facet_mounting_depth, "\"", 0.1) { part -> sub(part)?.mountingDepthInches },
    RangeFacet("sealedBox", R.string.facet_sealed_box, "ft³", 0.05) { part -> sub(part)?.sealedCuFt },
    RangeFacet("portedBox", R.string.facet_ported_box, "ft³", 0.05) { part -> sub(part)?.portedCuFt },
)

private val amplifierFacets = listOf(
    ChoiceFacet("class", R.string.facet_class) { part -> listOfNotNull(amp(part)?.let { classLabel(it) }) },
    RangeFacet("rms4", R.string.facet_rms_4, "W", 25.0) { part -> amp(part)?.rmsAt(4.0)?.toDouble() },
    RangeFacet("rms2", R.string.facet_rms_2, "W", 25.0) { part -> amp(part)?.rmsAt(2.0)?.toDouble() },
    RangeFacet("rms1", R.string.facet_rms_1, "W", 25.0) { part -> amp(part)?.rmsAt(1.0)?.toDouble() },
    ChoiceFacet("minimumLoad", R.string.facet_minimum_load) { part -> listOfNotNull(amp(part)?.minimumOhms?.ohmsLabel()) },
    RangeFacet("fuse", R.string.facet_fuse, "A", 5.0) { part -> amp(part)?.fuseAmps?.toDouble() },
    RangeFacet("subChannel", R.string.facet_sub_channel, "W", 25.0) { part ->
        amp(part)?.subRatings?.maxOfOrNull { it.rmsWatts }?.toDouble()
    },
    ChoiceFacet("dsp", R.string.facet_dsp) { part -> listOfNotNull(amp(part)?.let { if (it.dsp) "Built in" else "None" }) },
)

private val dspFacets = listOf(
    ChoiceFacet("inputs", R.string.facet_inputs) { part -> listOfNotNull(dsp(part)?.inputs?.toString()) },
    ChoiceFacet("inputType", R.string.facet_input_type) { part ->
        listOfNotNull(dsp(part)?.let { if (it.speakerLevelInputs) "Speaker-level and RCA" else "RCA only" })
    },
    ChoiceFacet("bluetooth", R.string.facet_bluetooth) { part -> listOfNotNull(dsp(part)?.let { if (it.bluetooth) "Yes" else "No" }) },
)

private val converterFacets = listOf(
    ChoiceFacet("kind", R.string.facet_type) { part -> listOfNotNull(converter(part)?.let { activeLabel(it.active) }) },
    RangeFacet("maxInput", R.string.facet_max_input, "W", 5.0) { part -> converter(part)?.maxInputWatts?.toDouble() },
    ChoiceFacet("remote", R.string.facet_remote_turn_on) { part -> listOfNotNull(converter(part)?.let { if (it.remoteTurnOn) "Yes" else "No" }) },
)

private val enclosureFacets = listOf(
    ChoiceFacet("subCount", R.string.facet_sub_count) { part -> listOfNotNull(box(part)?.let { countLabel(it.subCount) }) },
    ChoiceFacet("boxType", R.string.facet_box_type) { part -> listOfNotNull(box(part)?.boxType?.name) },
    ChoiceFacet("shape", R.string.facet_shape) { part -> listOfNotNull(box(part)?.shape?.label()) },
    RangeFacet("netVolume", R.string.facet_net_volume, "ft³", 0.05) { part -> box(part)?.netCuFt },
    RangeFacet("volumePerSub", R.string.facet_volume_per_sub, "ft³", 0.05) { part -> box(part)?.cuFtPerSub },
    RangeFacet("tuning", R.string.facet_tuning, "Hz", 0.5) { part -> box(part)?.tuningHz },
    RangeFacet("portArea", R.string.facet_port_area, "sq in", 1.0) { part -> box(part)?.portAreaSqIn },
    ChoiceFacet("builtFor", R.string.facet_built_for) { part -> listOfNotNull(box(part)?.let { it.builtFor?.brand ?: ANY_SUB }) },
    ChoiceFacet("fit", R.string.facet_fit) { part ->
        listOfNotNull(box(part)?.let { if (it.vehicle == null) UNIVERSAL else VEHICLE_SPECIFIC })
    },
    ChoiceFacet("vehicle", R.string.facet_vehicle) { part -> listOfNotNull(vehicleMake(box(part)?.vehicle)) },
    ChoiceFacet("material", R.string.facet_material) { part -> listOfNotNull(box(part)?.material?.label()) },
    RangeFacet("width", R.string.facet_width, "\"", 0.25) { part -> box(part)?.widthInches },
    RangeFacet("height", R.string.facet_height, "\"", 0.25) { part -> box(part)?.heightInches },
    RangeFacet("depth", R.string.facet_depth, "\"", 0.25) { part -> box(part)?.depthInches },
    RangeFacet("mountingDepth", R.string.facet_max_sub_depth, "\"", 0.1) { part -> box(part)?.mountingDepthInches },
)

private val wiringKitFacets = listOf(
    RangeFacet("fuse", R.string.facet_fuse, "A", 5.0) { part -> kit(part)?.fuseAmps?.toDouble() },
    RangeFacet("length", R.string.facet_power_wire_length, "ft", 1.0) { part -> kit(part)?.powerLengthFeet?.toDouble() },
)

private val big3Facets = listOf(
    RangeFacet("powerLength", R.string.facet_power_cable, "ft", 1.0) { part -> big3(part)?.powerCableFeet?.toDouble() },
    RangeFacet("groundLength", R.string.facet_ground_cable, "ft", 1.0) { part -> big3(part)?.groundCableFeet?.toDouble() },
)

private val wireFacets = listOf(
    ChoiceFacet("use", R.string.facet_use) { part -> listOfNotNull(wire(part)?.use?.label()) },
    ChoiceFacet("copper", R.string.facet_copper) { part -> listOfNotNull(wire(part)?.copperLabel()) },
)

private val batteryFacets = listOf(
    ChoiceFacet("chemistry", R.string.facet_chemistry) { part -> listOfNotNull(battery(part)?.chemistry?.label()) },
    RangeFacet("ampHours", R.string.facet_amp_hours, "Ah", 1.0) { part -> battery(part)?.ampHours?.toDouble() },
    ChoiceFacet("groupSize", R.string.facet_group_size) { part -> listOfNotNull(battery(part)?.groupSize) },
)

private val alternatorFacets = listOf(
    ChoiceFacet("make", R.string.facet_make) { part -> alternator(part)?.fits?.map { it.make }?.distinct().orEmpty() },
)

private val fuseFacets = listOf(
    ChoiceFacet("kind", R.string.facet_kind) { part -> listOfNotNull(fuse(part)?.kind?.label()) },
    RangeFacet("amps", R.string.facet_amps, "A", 5.0) { part -> fuse(part)?.amps?.toDouble() },
    RangeFacet("count", R.string.facet_pack, "", 1.0) { part -> fuse(part)?.count?.toDouble() },
)

private val blockFacets = listOf(
    ChoiceFacet("outputs", R.string.facet_outputs) { part -> listOfNotNull(block(part)?.outputs?.toString()) },
    ChoiceFacet("outputGauge", R.string.facet_output_gauge, order = { block(it)?.outputGauge ?: 0 }) { part ->
        listOfNotNull(block(part)?.let { "${awgLabel(it.outputGauge)} AWG" })
    },
    ChoiceFacet("fused", R.string.facet_fused) { part -> listOfNotNull(block(part)?.let { if (it.fused) "Fused" else "Not fused" }) },
)

private val terminalFacets = listOf(
    ChoiceFacet("kind", R.string.facet_kind) { part -> listOfNotNull(terminal(part)?.kind?.label()) },
    RangeFacet("count", R.string.facet_pack, "", 1.0) { part -> terminal(part)?.count?.toDouble() },
)

// Option names show in English, like the spec summaries.
private const val NOT_STATED = "Not stated"
private const val ANY_SUB = "Any sub"
private const val UNIVERSAL = "Universal"
private const val VEHICLE_SPECIFIC = "Vehicle-specific"

private fun activeLabel(active: Boolean?) = when (active) {
    true -> "Active"
    false -> "Passive"
    null -> NOT_STATED
}

private fun pairsLabel(pairs: Int) = if (pairs == 1) "1 pair" else "$pairs pairs"

private fun countLabel(count: Int) = if (count == 1) "1 sub" else "$count subs"

private fun classLabel(specs: AmplifierSpecs): String {
    val ampClass = specs.ampClass ?: return NOT_STATED
    return "Class ${ampClass.label()}"
}

private fun soldAsLabel(single: Boolean) = if (single) "One at a time" else "Pair"

private fun SpeakerKind.label() = when (this) {
    SpeakerKind.Coaxial -> "Coaxial"
    SpeakerKind.Component -> "Component set"
    SpeakerKind.Midrange -> "Pro audio mid"
}

fun BoxShape.label() = when (this) {
    BoxShape.Standard -> "Standard"
    BoxShape.Wedge -> "Wedge"
    BoxShape.DownFire -> "Down-firing"
}

fun BoxMaterial.label() = when (this) {
    BoxMaterial.Mdf -> "MDF"
    BoxMaterial.Birch -> "Birch"
}

private val MAKES = listOf(
    "GM/Chevy" to Regex("""gm|chevy|chevrolet|silverado|sierra""", RegexOption.IGNORE_CASE),
    "Ford" to Regex("""ford|f-?150|super duty""", RegexOption.IGNORE_CASE),
    "Ram/Dodge" to Regex("""\bram\b|dodge""", RegexOption.IGNORE_CASE),
    "Toyota" to Regex("""toyota|tundra|tacoma""", RegexOption.IGNORE_CASE),
    "Jeep" to Regex("""jeep|wrangler|gladiator""", RegexOption.IGNORE_CASE),
    "Nissan" to Regex("""nissan|titan|frontier""", RegexOption.IGNORE_CASE),
    "Honda" to Regex("""honda|civic|accord""", RegexOption.IGNORE_CASE),
)

/** "2007-2013 Chevy/GM Crew Cab" → "GM/Chevy". Anything else goes by its first word. */
fun vehicleMake(vehicle: String?): String? {
    if (vehicle.isNullOrBlank()) return null
    return MAKES.firstOrNull { (_, pattern) -> pattern.containsMatchIn(vehicle) }?.first
        ?: vehicle.split(' ').firstOrNull { word -> word.any(Char::isLetter) }
}

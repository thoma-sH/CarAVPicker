package com.caravpicker.core.ui

import androidx.annotation.StringRes
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.BoxMaterial
import com.caravpicker.core.domain.BoxShape
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TweeterSpecs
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

/** Price, brand and the store's rating, then the specs that matter for each kind of part. */
fun PartCategory.facets(): List<Facet> {
    val price = RangeFacet("price", R.string.facet_price, "$", step = 1.0) { it.pairPriceCents / 100.0 }
    val brand = ChoiceFacet("brand", R.string.facet_brand) { listOf(it.brand) }
    val size = ChoiceFacet("size", sizeLabel(), order = { it.specs.sizeOrder() }) { listOf(it.specs.sizeLabel()) }
    val rating = RangeFacet("rating", R.string.facet_rating, "★", step = 0.1) { it.rating?.stars }
    val store = ChoiceFacet("store", R.string.facet_store) { part -> part.atEveryStore().mapNotNull { it.store?.displayName } }
    val specs = when (this) {
        PartCategory.HeadUnit -> headUnitFacets
        PartCategory.Speaker -> speakerFacets
        PartCategory.Tweeter -> tweeterFacets
        PartCategory.Subwoofer -> subwooferFacets
        PartCategory.Amplifier -> amplifierFacets
        PartCategory.Enclosure -> enclosureFacets
        PartCategory.WiringKit -> wiringKitFacets
        PartCategory.Electrical -> big3Facets
    }
    return listOf(price, brand, size) + specs + listOf(rating, store)
}

@StringRes
private fun PartCategory.sizeLabel(): Int = when (this) {
    PartCategory.HeadUnit -> R.string.facet_chassis
    PartCategory.Amplifier -> R.string.facet_channels
    PartCategory.Enclosure -> R.string.facet_sub_size
    PartCategory.WiringKit, PartCategory.Electrical -> R.string.facet_gauge
    else -> R.string.facet_size
}

// Each facet reads one spec. These return a part's specs when it's that kind of part, or null.
private fun headUnit(part: Product) = part.specs as? HeadUnitSpecs
private fun speaker(part: Product) = part.specs as? SpeakerSpecs
private fun tweeter(part: Product) = part.specs as? TweeterSpecs
private fun sub(part: Product) = part.specs as? SubwooferSpecs
private fun amp(part: Product) = part.specs as? AmplifierSpecs
private fun box(part: Product) = part.specs as? EnclosureSpecs
private fun kit(part: Product) = part.specs as? WiringKitSpecs
private fun big3(part: Product) = part.specs as? Big3KitSpecs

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
    ChoiceFacet("material", R.string.facet_material) { part -> listOfNotNull(kit(part)?.material?.label()) },
    RangeFacet("fuse", R.string.facet_fuse, "A", 5.0) { part -> kit(part)?.fuseAmps?.toDouble() },
    RangeFacet("length", R.string.facet_power_wire_length, "ft", 1.0) { part -> kit(part)?.powerLengthFeet?.toDouble() },
)

private val big3Facets = listOf(
    ChoiceFacet("material", R.string.facet_material) { part -> listOfNotNull(big3(part)?.material?.label()) },
    RangeFacet("powerLength", R.string.facet_power_cable, "ft", 1.0) { part -> big3(part)?.powerCableFeet?.toDouble() },
    RangeFacet("groundLength", R.string.facet_ground_cable, "ft", 1.0) { part -> big3(part)?.groundCableFeet?.toDouble() },
)

// Option names show in English, like the spec summaries.
private const val NOT_STATED = "Not stated"
private const val ANY_SUB = "Any sub"
private const val UNIVERSAL = "Universal"
private const val VEHICLE_SPECIFIC = "Vehicle-specific"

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

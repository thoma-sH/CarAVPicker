package com.caravpicker.core.ui

import androidx.annotation.StringRes
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.BoxMaterial
import com.caravpicker.core.domain.BoxShape
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.PartSpecs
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
 * have every picked one when [matchAll] is set. Options are listed by [order], smallest first.
 */
class ChoiceFacet(
    override val key: String,
    @StringRes override val label: Int,
    val matchAll: Boolean = false,
    val order: (Product) -> Double = { 0.0 },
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
    val size = ChoiceFacet("size", sizeLabel(), order = { it.specs.sizeOrder().toDouble() }) { listOf(it.specs.sizeLabel()) }
    val rating = RangeFacet("rating", R.string.facet_rating, "★", step = 0.1) { it.rating?.stars }
    val store = ChoiceFacet("store", R.string.facet_store) { listOfNotNull(it.store?.displayName) }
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

private inline fun <reified S : PartSpecs> choice(
    key: String,
    @StringRes label: Int,
    matchAll: Boolean = false,
    crossinline order: (S) -> Double = { 0.0 },
    crossinline values: (S) -> List<String>,
) = ChoiceFacet(key, label, matchAll, order = { (it.specs as? S)?.let(order) ?: 0.0 }) { (it.specs as? S)?.let(values).orEmpty() }

private inline fun <reified S : PartSpecs> range(key: String, @StringRes label: Int, unit: String, step: Double, crossinline value: (S) -> Double?) =
    RangeFacet(key, label, unit, step) { (it.specs as? S)?.let(value) }

private val headUnitFacets = listOf(
    choice<HeadUnitSpecs>("features", R.string.facet_features, matchAll = true) { specs -> specs.features.sorted().map { it.label() } },
    choice<HeadUnitSpecs>("preouts", R.string.facet_preouts, order = { it.preoutPairs.toDouble() }) { listOf(pairsLabel(it.preoutPairs)) },
    range<HeadUnitSpecs>("preoutVolts", R.string.facet_preout_volts, "V", 0.1) { it.preoutVolts },
    range<HeadUnitSpecs>("builtInPower", R.string.facet_built_in_power, "W", 1.0) { it.rmsWattsPerChannel?.toDouble() },
)

private val speakerFacets = listOf(
    choice<SpeakerSpecs>("kind", R.string.facet_type) { listOf(it.kind.label()) },
    range<SpeakerSpecs>("rms", R.string.facet_rms, "W", 5.0) { it.rmsWatts.toDouble() },
    choice<SpeakerSpecs>("impedance", R.string.facet_impedance, order = { it.ohms }) { listOf(it.ohms.ohmsLabel()) },
    range<SpeakerSpecs>("sensitivity", R.string.facet_sensitivity, "dB", 0.5) { it.sensitivityDb },
    range<SpeakerSpecs>("mountingDepth", R.string.facet_mounting_depth, "\"", 0.1) { it.mountingDepthInches },
    choice<SpeakerSpecs>("soldAs", R.string.facet_sold_as) { listOf(soldAsLabel(it.soldSingly)) },
)

private val tweeterFacets = listOf(
    choice<TweeterSpecs>("kind", R.string.facet_type) { listOf(it.kind.name) },
    range<TweeterSpecs>("rms", R.string.facet_rms, "W", 5.0) { it.rmsWatts.toDouble() },
    choice<TweeterSpecs>("impedance", R.string.facet_impedance, order = { it.ohms }) { listOf(it.ohms.ohmsLabel()) },
    range<TweeterSpecs>("sensitivity", R.string.facet_sensitivity, "dB", 0.5) { it.sensitivityDb },
    choice<TweeterSpecs>("soldAs", R.string.facet_sold_as) { listOf(soldAsLabel(it.soldSingly)) },
)

private val subwooferFacets = listOf(
    choice<SubwooferSpecs>("coil", R.string.facet_voice_coil, order = { it.voiceCoils * 10 + it.ohmsPerCoil }) { listOf(it.coilLabel()) },
    range<SubwooferSpecs>("rms", R.string.facet_rms, "W", 25.0) { it.rmsWatts.toDouble() },
    range<SubwooferSpecs>("mountingDepth", R.string.facet_mounting_depth, "\"", 0.1) { it.mountingDepthInches },
    range<SubwooferSpecs>("sealedBox", R.string.facet_sealed_box, "ft³", 0.05) { it.sealedCuFt },
    range<SubwooferSpecs>("portedBox", R.string.facet_ported_box, "ft³", 0.05) { it.portedCuFt },
)

private val amplifierFacets = listOf(
    choice<AmplifierSpecs>("class", R.string.facet_class) { listOf(it.ampClass?.label()?.let { label -> "Class $label" } ?: NOT_STATED) },
    range<AmplifierSpecs>("rms4", R.string.facet_rms_4, "W", 25.0) { it.rmsAt(4.0)?.toDouble() },
    range<AmplifierSpecs>("rms2", R.string.facet_rms_2, "W", 25.0) { it.rmsAt(2.0)?.toDouble() },
    range<AmplifierSpecs>("rms1", R.string.facet_rms_1, "W", 25.0) { it.rmsAt(1.0)?.toDouble() },
    choice<AmplifierSpecs>("minimumLoad", R.string.facet_minimum_load, order = { it.minimumOhms }) { listOf(it.minimumOhms.ohmsLabel()) },
    range<AmplifierSpecs>("fuse", R.string.facet_fuse, "A", 5.0) { it.fuseAmps?.toDouble() },
)

private val enclosureFacets = listOf(
    choice<EnclosureSpecs>("subCount", R.string.facet_sub_count, order = { it.subCount.toDouble() }) { listOf(countLabel(it.subCount)) },
    choice<EnclosureSpecs>("boxType", R.string.facet_box_type) { listOf(it.boxType.name) },
    choice<EnclosureSpecs>("shape", R.string.facet_shape, order = { it.shape.ordinal.toDouble() }) { listOf(it.shape.label()) },
    range<EnclosureSpecs>("netVolume", R.string.facet_net_volume, "ft³", 0.05) { it.netCuFt },
    range<EnclosureSpecs>("volumePerSub", R.string.facet_volume_per_sub, "ft³", 0.05) { it.cuFtPerSub },
    range<EnclosureSpecs>("tuning", R.string.facet_tuning, "Hz", 0.5) { it.tuningHz },
    range<EnclosureSpecs>("portArea", R.string.facet_port_area, "sq in", 1.0) { it.portAreaSqIn },
    // "Any sub" goes first, ahead of the brands a box can be cut for.
    choice<EnclosureSpecs>("builtFor", R.string.facet_built_for, order = { if (it.builtFor == null) -1.0 else 0.0 }) {
        listOf(it.builtFor?.brand ?: ANY_SUB)
    },
    choice<EnclosureSpecs>("fit", R.string.facet_fit) { listOf(if (it.vehicle == null) UNIVERSAL else VEHICLE_SPECIFIC) },
    choice<EnclosureSpecs>("vehicle", R.string.facet_vehicle) { listOfNotNull(vehicleMake(it.vehicle)) },
    choice<EnclosureSpecs>("material", R.string.facet_material) { listOfNotNull(it.material?.label()) },
    range<EnclosureSpecs>("width", R.string.facet_width, "\"", 0.25) { it.widthInches },
    range<EnclosureSpecs>("height", R.string.facet_height, "\"", 0.25) { it.heightInches },
    range<EnclosureSpecs>("depth", R.string.facet_depth, "\"", 0.25) { it.depthInches },
    range<EnclosureSpecs>("mountingDepth", R.string.facet_max_sub_depth, "\"", 0.1) { it.mountingDepthInches },
)

private val wiringKitFacets = listOf(
    choice<WiringKitSpecs>("material", R.string.facet_material) { listOf(it.material.label()) },
    range<WiringKitSpecs>("fuse", R.string.facet_fuse, "A", 5.0) { it.fuseAmps.toDouble() },
    range<WiringKitSpecs>("length", R.string.facet_power_wire_length, "ft", 1.0) { it.powerLengthFeet?.toDouble() },
)

private val big3Facets = listOf(
    choice<Big3KitSpecs>("material", R.string.facet_material) { listOf(it.material.label()) },
    range<Big3KitSpecs>("powerLength", R.string.facet_power_cable, "ft", 1.0) { it.powerCableFeet.toDouble() },
    range<Big3KitSpecs>("groundLength", R.string.facet_ground_cable, "ft", 1.0) { it.groundCableFeet.toDouble() },
)

// Option names show in English, like the spec summaries.
private const val NOT_STATED = "Not stated"
private const val ANY_SUB = "Any sub"
private const val UNIVERSAL = "Universal"
private const val VEHICLE_SPECIFIC = "Vehicle-specific"

private fun pairsLabel(pairs: Int) = if (pairs == 1) "1 pair" else "$pairs pairs"

private fun countLabel(count: Int) = listOf("Single", "Dual", "Triple", "Quad").getOrElse(count - 1) { "$count subs" }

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

package com.caravpicker.core.domain

/** The subwoofer in the build, and how many of it, which the enclosure list matches boxes to. */
data class BuildSub(val product: Product, val specs: SubwooferSpecs, val count: Int)

/** The first subwoofer in the build, or null when there isn't one. */
fun findBuildSub(lines: List<BuildLine>): BuildSub? {
    for (line in lines) {
        val specs = line.product.specs
        if (specs is SubwooferSpecs) return BuildSub(line.product, specs, line.quantity)
    }
    return null
}

/** How far a box's volume per sub can be from the maker's suggestion, as a share of it. */
const val BOX_VOLUME_TOLERANCE = 0.25

/** Why a box doesn't suit the build's subs. */
enum class BoxMismatch { Size, Count, BuiltForOtherSub, TooShallow, Volume }

/**
 * Null when [box] suits the build's subs: the same size and count, deep enough for the sub,
 * close to the volume the sub's maker suggests for that box type, and not cut for another sub.
 * A check is skipped when the sub or the box doesn't list the number it needs.
 */
fun boxMismatch(box: EnclosureSpecs, sub: BuildSub): BoxMismatch? {
    if (box.subSizeInches != sub.specs.sizeInches) return BoxMismatch.Size
    if (box.subCount != sub.count) return BoxMismatch.Count

    val builtFor = box.builtFor
    if (builtFor != null && !isBuiltFor(builtFor, sub.product)) return BoxMismatch.BuiltForOtherSub

    val subDepth = sub.specs.mountingDepthInches
    val boxDepth = box.mountingDepthInches
    if (subDepth != null && boxDepth != null && subDepth > boxDepth) return BoxMismatch.TooShallow

    val suggested = suggestedCuFt(box, sub.specs)
    if (suggested != null) {
        val low = suggested * (1 - BOX_VOLUME_TOLERANCE)
        val high = suggested * (1 + BOX_VOLUME_TOLERANCE)
        if (box.cuFtPerSub < low || box.cuFtPerSub > high) return BoxMismatch.Volume
    }
    return null
}

fun boxFits(box: EnclosureSpecs, sub: BuildSub): Boolean = boxMismatch(box, sub) == null

/** The volume the sub's maker suggests for this kind of box, or null when it doesn't say. */
fun suggestedCuFt(box: EnclosureSpecs, sub: SubwooferSpecs): Double? = when (box.boxType) {
    BoxType.Sealed -> sub.sealedCuFt
    BoxType.Ported -> sub.portedCuFt
    BoxType.Bandpass -> null
}

/** Box makers name the sub loosely ("Skar Audio" "EVL-12"), so the sub's model only has to contain it. */
private fun isBuiltFor(builtFor: BuiltFor, sub: Product): Boolean =
    builtFor.brand.equals(sub.brand, ignoreCase = true) && lettersAndDigits(sub.model).contains(lettersAndDigits(builtFor.model))

private fun lettersAndDigits(text: String): String = text.lowercase().filter { it.isLetterOrDigit() }

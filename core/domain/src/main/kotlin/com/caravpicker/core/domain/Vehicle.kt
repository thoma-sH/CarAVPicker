package com.caravpicker.core.domain

import kotlinx.serialization.Serializable

/** The car the build goes in. Builds saved before the app asked for a year have none. */
@Serializable
data class Vehicle(val make: String, val model: String, val year: Int? = null) {
    val name: String get() = if (year == null) "$make $model" else "$year $make $model"
}

enum class BodyStyle { Sedan, Coupe, Convertible, Hatchback, Wagon, SUV, Truck, Van }

/** [Factory] means the dash is shaped for its own radio, so a new one needs a kit made for that car. */
enum class RadioFit { SingleDin, DoubleDin, Factory }

/**
 * What a stereo shop would look up about one generation of a car: its body, the alternator it
 * left the factory with, the speakers and radio it takes, and the room it has for a sub box.
 * The numbers are typical ones, so the app always shows them as "about".
 */
@Serializable
data class VehicleInfo(
    val make: String,
    val model: String,
    val yearFrom: Int,
    val yearTo: Int,
    val body: BodyStyle,
    /** The usual factory alternator. */
    val stockAlternatorAmps: Int? = null,
    /** The biggest alternator the factory offered, with a tow package or a bigger engine. */
    val stockAlternatorMaxAmps: Int? = null,
    val boxSpace: BoxSpace? = null,
    val frontSpeaker: SpeakerSize? = null,
    val rearSpeaker: SpeakerSize? = null,
    val radio: RadioFit? = null,
    /** The names alternator stores use for this car, like "Silverado" for the Silverado 1500. */
    val aliases: List<String> = emptyList(),
    /** Other makes a store lists this car under. */
    val aliasMakes: List<String> = emptyList(),
)

/** The biggest sub box that goes in the car, and the [place] it goes: "in the trunk", "under the rear seat". */
@Serializable
data class BoxSpace(val place: String, val widthInches: Double, val heightInches: Double, val depthInches: Double)

interface VehicleRepository {
    suspend fun vehicles(): List<VehicleInfo>
}

/** The facts for [vehicle], or null when the vehicles file doesn't have that car and year. */
fun vehicleInfo(vehicle: Vehicle?, vehicles: List<VehicleInfo>): VehicleInfo? {
    val year = vehicle?.year ?: return null
    return vehicles.firstOrNull { it.make == vehicle.make && it.model == vehicle.model && year in it.yearFrom..it.yearTo }
}

/** Every make in the vehicles file with its models, both sorted. */
fun vehicleMakes(vehicles: List<VehicleInfo>): Map<String, List<String>> {
    val models = mutableMapOf<String, MutableSet<String>>()
    for (info in vehicles) models.getOrPut(info.make) { mutableSetOf() }.add(info.model)
    return models.toSortedMap().mapValues { (_, names) -> names.sorted() }
}

/** The model years the file covers for one model, newest first. */
fun vehicleYears(make: String, model: String, vehicles: List<VehicleInfo>): List<Int> {
    val years = mutableSetOf<Int>()
    for (info in vehicles) {
        if (info.make == make && info.model == model) years.addAll(info.yearFrom..info.yearTo)
    }
    return years.sortedDescending()
}

/**
 * True when the alternator is listed for the car. Stores name cars their own way, so [info]'s
 * aliases count as the model too. A listing that gives years has to cover the car's year.
 */
fun AlternatorSpecs.fits(vehicle: Vehicle, info: VehicleInfo?): Boolean {
    val makes = listOf(vehicle.make) + info?.aliasMakes.orEmpty()
    val models = listOf(vehicle.model) + info?.aliases.orEmpty()
    for (fit in fits) {
        if (makes.none { it.equals(fit.make, ignoreCase = true) }) continue
        if (models.none { it.equals(fit.model, ignoreCase = true) }) continue
        val years = fitYears(fit.detail)
        if (years == null || vehicle.year == null || vehicle.year in years) return true
    }
    return false
}

/** The years a listing names: "2007 5.9L V8" is one year and "2004-2010" a range. Null when it names none. */
fun fitYears(detail: String): IntRange? {
    val match = YEARS.find(detail) ?: return null
    val from = match.groupValues[1].toInt()
    val to = match.groupValues[2].toIntOrNull() ?: from
    return from..to
}

private val YEARS = Regex("""\b((?:19|20)\d\d)(?:\s*-\s*((?:19|20)\d\d))?\b""")

/**
 * Universal boxes fit any vehicle. Box makers write the vehicle loosely ("2007-2013 Chevy
 * Silverado & GMC Sierra Crew Cab"), so a vehicle-specific box only has to name the model
 * and, when it gives years, cover the car's year.
 */
fun EnclosureSpecs.fits(vehicle: Vehicle, info: VehicleInfo?): Boolean {
    val madeFor = this.vehicle ?: return true
    val models = listOf(vehicle.model) + info?.aliases.orEmpty()
    val named = models.any { Regex("""\b${Regex.escape(it)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(madeFor) }
    if (!named) return false
    val years = fitYears(madeFor)
    return years == null || vehicle.year == null || vehicle.year in years
}

/**
 * Whether the box's outside size goes in the car's [space], turned either way on the floor.
 * Null when the store doesn't give the box's size.
 */
fun boxFitsSpace(box: EnclosureSpecs, space: BoxSpace): Boolean? {
    val width = box.widthInches ?: return null
    val height = box.heightInches ?: return null
    val depth = box.depthInches ?: return null
    if (height > space.heightInches) return false
    val asListed = width <= space.widthInches && depth <= space.depthInches
    val turned = depth <= space.widthInches && width <= space.depthInches
    return asListed || turned
}

package com.caravpicker.core.data

import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.SavedBuild
import com.caravpicker.core.domain.Vehicle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/** Keeps the build in a small JSON file, so it's still there the next time the app opens. */
class FileBuildRepository(private val file: File) : BuildRepository {
    private val saved = read()
    private val items = MutableStateFlow(saved.items)
    private val car = MutableStateFlow(saved.vehicle)
    private val orderedIds = MutableStateFlow(saved.ordered)

    override val quantities: StateFlow<Map<String, Int>> = items.asStateFlow()
    override val vehicle: StateFlow<Vehicle?> = car.asStateFlow()
    override val ordered: StateFlow<Set<String>> = orderedIds.asStateFlow()

    override suspend fun setQuantity(productId: String, quantity: Int) {
        items.update { build ->
            if (quantity > 0) build + (productId to quantity) else build - productId
        }
        // A part taken out of the build is no longer on the checklist.
        if (quantity <= 0) orderedIds.update { it - productId }
        save()
    }

    override suspend fun setOrdered(productIds: List<String>, isOrdered: Boolean) {
        orderedIds.update { if (isOrdered) it + productIds else it - productIds.toSet() }
        save()
    }

    override suspend fun setVehicle(vehicle: Vehicle?) {
        car.value = vehicle
        save()
    }

    private fun read(): SavedBuild =
        if (file.exists()) runCatching { Json.decodeFromString<SavedBuild>(file.readText()) }.getOrDefault(SavedBuild()) else SavedBuild()

    private suspend fun save() = withContext(Dispatchers.IO) {
        file.writeText(Json.encodeToString(SavedBuild(car.value, items.value, orderedIds.value)))
    }
}

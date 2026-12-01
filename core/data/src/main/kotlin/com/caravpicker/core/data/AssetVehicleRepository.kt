package com.caravpicker.core.data

import android.content.res.AssetManager
import com.caravpicker.core.domain.VehicleInfo
import com.caravpicker.core.domain.VehicleRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Reads the vehicles file bundled with the app once, then keeps it in memory. */
class AssetVehicleRepository(private val assets: AssetManager) : VehicleRepository {
    private var cached: List<VehicleInfo>? = null

    override suspend fun vehicles(): List<VehicleInfo> {
        val saved = cached
        if (saved != null) return saved
        val vehicles = withContext(Dispatchers.IO) {
            assets.open(VEHICLES_FILE).bufferedReader().use { decodeVehicles(it.readText()) }
        }
        cached = vehicles
        return vehicles
    }

    private companion object {
        const val VEHICLES_FILE = "vehicles.json"
    }
}

internal fun decodeVehicles(text: String): List<VehicleInfo> = Json.decodeFromString(text)

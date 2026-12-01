package com.caravpicker

import android.content.Context
import com.caravpicker.core.data.AssetCatalogRepository
import com.caravpicker.core.data.AssetVehicleRepository
import com.caravpicker.core.data.CatalogUpdater
import com.caravpicker.core.data.FileBuildRepository
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.VehicleRepository
import java.io.File

class AppContainer(context: Context) {
    private val downloadedCatalog = File(context.filesDir, "catalog.json")

    val catalogRepository: CatalogRepository = AssetCatalogRepository(context.assets, downloadedCatalog)
    val catalogUpdater = CatalogUpdater(CATALOG_URL, downloadedCatalog)
    val buildRepository: BuildRepository = FileBuildRepository(File(context.filesDir, "build.json"))
    val vehicleRepository: VehicleRepository = AssetVehicleRepository(context.assets)

    private companion object {
        // Where the daily import job publishes the catalog. Left blank, the app would keep its bundled copy.
        const val CATALOG_URL =
            "https://raw.githubusercontent.com/thoma-sH/CarAVPicker/master/core/data/src/main/assets/catalog.json"
    }
}

package com.caravpicker

import android.content.Context
import com.caravpicker.core.data.AssetCatalogRepository
import com.caravpicker.core.domain.CatalogRepository

class AppContainer(context: Context) {
    val catalogRepository: CatalogRepository = AssetCatalogRepository(context.assets)
}

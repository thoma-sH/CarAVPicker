package com.caravpicker

import android.content.Context
import com.caravpicker.core.data.AssetCatalogRepository
import com.caravpicker.core.data.InMemoryBuildRepository
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.CatalogRepository

class AppContainer(context: Context) {
    val catalogRepository: CatalogRepository = AssetCatalogRepository(context.assets)
    val buildRepository: BuildRepository = InMemoryBuildRepository()
}

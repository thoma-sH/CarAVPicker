package com.caravpicker

import android.content.Context
import com.caravpicker.core.data.AssetCatalogRepository
import com.caravpicker.core.data.FileBuildRepository
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.CatalogRepository
import java.io.File

class AppContainer(context: Context) {
    val catalogRepository: CatalogRepository = AssetCatalogRepository(context.assets)
    val buildRepository: BuildRepository = FileBuildRepository(File(context.filesDir, "build.json"))
}

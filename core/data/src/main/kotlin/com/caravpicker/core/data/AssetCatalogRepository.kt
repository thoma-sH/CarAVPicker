package com.caravpicker.core.data

import android.content.res.AssetManager
import com.caravpicker.core.domain.Catalog
import com.caravpicker.core.domain.CatalogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class AssetCatalogRepository(private val assets: AssetManager) : CatalogRepository {
    private val mutex = Mutex()
    private var cached: Catalog? = null

    override suspend fun catalog(): Catalog = mutex.withLock {
        cached ?: withContext(Dispatchers.IO) {
            assets.open(CATALOG_FILE).bufferedReader().use { decodeCatalog(it.readText()) }
        }.also { cached = it }
    }

    private companion object {
        const val CATALOG_FILE = "catalog.json"
    }
}

// Default Json is strict on purpose: a catalog that doesn't match the app's types should fail loudly.
internal fun decodeCatalog(text: String): Catalog = Json.decodeFromString(text)

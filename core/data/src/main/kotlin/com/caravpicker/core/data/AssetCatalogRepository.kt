package com.caravpicker.core.data

import android.content.res.AssetManager
import com.caravpicker.core.domain.Catalog
import com.caravpicker.core.domain.CatalogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Reads the catalog once, then keeps it in memory. It starts from the copy bundled with the app
 * and switches to the [downloaded] one when [CatalogUpdater] has saved a newer catalog there.
 */
class AssetCatalogRepository(
    private val assets: AssetManager,
    private val downloaded: File? = null,
) : CatalogRepository {
    private var cached: Catalog? = null

    override suspend fun catalog(): Catalog {
        val saved = cached
        if (saved != null) return saved
        val catalog = withContext(Dispatchers.IO) { newestCatalog() }
        cached = catalog
        return catalog
    }

    private fun newestCatalog(): Catalog {
        val bundled = assets.open(CATALOG_FILE).bufferedReader().use { it.readText() }
        if (downloaded == null || !downloaded.exists()) return decodeCatalog(bundled)
        val later = downloaded.readText()
        val bundledDate = catalogDate(bundled) ?: return decodeCatalog(bundled)
        val laterDate = catalogDate(later) ?: return decodeCatalog(bundled)
        if (laterDate <= bundledDate) return decodeCatalog(bundled)
        // A download the app can't read falls back to the bundled copy.
        return runCatching { decodeCatalog(later) }.getOrElse { decodeCatalog(bundled) }
    }

    private companion object {
        const val CATALOG_FILE = "catalog.json"
    }
}

// Default Json is strict on purpose: a catalog that doesn't match the app's types should fail loudly.
internal fun decodeCatalog(text: String): Catalog = Json.decodeFromString(text)

/** The catalog's date sits at the top of the file, so it can be read without parsing every part. */
internal fun catalogDate(text: String): String? =
    Regex(""""updatedOn"\s*:\s*"([^"]+)"""").find(text.take(200))?.groupValues?.get(1)

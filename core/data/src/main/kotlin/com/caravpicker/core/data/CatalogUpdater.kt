package com.caravpicker.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

/**
 * Downloads the catalog from [url], where a scheduled job publishes a fresh one each day, and
 * saves it to [file] when it's newer than the one the app has. Prices, stock and ratings
 * change daily, and this is how the app keeps up without a new version of itself.
 */
class CatalogUpdater(private val url: String, private val file: File) {

    /**
     * True when a newer catalog was saved. [currentDate] is the date of the catalog in use.
     * A failed download or a file the app can't read leaves the old catalog in place.
     */
    suspend fun update(currentDate: String): Boolean = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext false
        val text = runCatching { download() }.getOrNull() ?: return@withContext false
        val catalog = runCatching { decodeCatalog(text) }.getOrNull() ?: return@withContext false
        // Dates are written year first, so comparing them as text puts them in order.
        if (catalog.updatedOn <= currentDate || catalog.products.size < SMALLEST_CATALOG) return@withContext false
        file.writeText(text)
        true
    }

    private fun download(): String {
        val connection = URL(url).openConnection()
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        return connection.getInputStream().bufferedReader().use { it.readText() }
    }

    private companion object {
        // A download with far fewer parts than this was cut short or came from a failed import.
        const val SMALLEST_CATALOG = 1_000
    }
}

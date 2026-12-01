package com.caravpicker.core.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CatalogUpdaterTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val saved: File get() = File(folder.root, "catalog.json")

    /** A catalog file on disk stands in for the published one, since a file link downloads the same way. */
    private fun published(date: String, parts: Int = 1_200): String {
        val products = (1..parts).joinToString(",") { i ->
            """{"id":"part-$i","brand":"Test","model":"T$i","priceCents":10000,""" +
                """"sourceUrl":"https://www.skaraudio.com/products/t$i","specs":{"type":"wire","gauge":4,"use":"PowerGround"}}"""
        }
        val file = folder.newFile()
        file.writeText("""{"updatedOn":"$date","products":[$products]}""")
        return file.toURI().toString()
    }

    @Test
    fun newerCatalogIsSaved() = runBlocking {
        val updater = CatalogUpdater(published("2026-12-02"), saved)
        assertTrue(updater.update(currentDate = "2026-11-30"))
        assertEquals("2026-12-02", catalogDate(saved.readText()))
    }

    @Test
    fun sameOrOlderCatalogIsIgnored() = runBlocking {
        assertFalse(CatalogUpdater(published("2026-11-30"), saved).update(currentDate = "2026-11-30"))
        assertFalse(CatalogUpdater(published("2026-11-02"), saved).update(currentDate = "2026-11-30"))
        assertFalse(saved.exists())
    }

    @Test
    fun brokenOrCutShortDownloadIsIgnored() = runBlocking {
        val broken = folder.newFile()
        broken.writeText("""{"updatedOn":"2026-12-02","products":[{"id":""")
        assertFalse(CatalogUpdater(broken.toURI().toString(), saved).update(currentDate = "2026-11-30"))
        assertFalse(CatalogUpdater(published("2026-12-02", parts = 40), saved).update(currentDate = "2026-11-30"))
        assertFalse(saved.exists())
    }

    @Test
    fun missingLinkOrFileChangesNothing() = runBlocking {
        assertFalse(CatalogUpdater("", saved).update(currentDate = "2026-11-30"))
        assertFalse(CatalogUpdater(File(folder.root, "gone.json").toURI().toString(), saved).update(currentDate = "2026-11-30"))
    }

    @Test
    fun dateIsReadFromTheTopOfTheFile() {
        assertEquals("2026-11-30", catalogDate("{\n    \"updatedOn\": \"2026-11-30\",\n    \"products\": ["))
        assertEquals(null, catalogDate("not a catalog"))
    }
}

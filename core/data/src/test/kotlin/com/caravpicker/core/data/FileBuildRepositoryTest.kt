package com.caravpicker.core.data

import com.caravpicker.core.domain.Vehicle
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileBuildRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file: File get() = File(folder.root, "build.json")

    @Test
    fun keepsPartsInTheOrderAdded() = runBlocking {
        val build = FileBuildRepository(file)
        build.setQuantity("skar-evl-12-d2", 2)
        build.setQuantity("pioneer-avh-w4500nex", 1)
        assertEquals(listOf("skar-evl-12-d2", "pioneer-avh-w4500nex"), build.quantities.value.keys.toList())
    }

    @Test
    fun zeroTakesAPartOut() = runBlocking {
        val build = FileBuildRepository(file)
        build.setQuantity("skar-evl-12-d2", 2)
        build.setQuantity("skar-evl-12-d2", 0)
        assertEquals(emptyMap<String, Int>(), build.quantities.value)
    }

    @Test
    fun buildIsStillThereNextLaunch() = runBlocking {
        FileBuildRepository(file).setQuantity("skar-evl-12-d2", 3)
        assertEquals(mapOf("skar-evl-12-d2" to 3), FileBuildRepository(file).quantities.value)
    }

    @Test
    fun vehicleIsSavedWithTheBuild() = runBlocking {
        FileBuildRepository(file).setVehicle(Vehicle("Chevrolet", "Silverado 1500", 2016))
        assertEquals(Vehicle("Chevrolet", "Silverado 1500", 2016), FileBuildRepository(file).vehicle.value)
    }

    @Test
    fun orderedPartsAreSavedWithTheBuild() = runBlocking {
        val build = FileBuildRepository(file)
        build.setQuantity("skar-evl-12-d2", 2)
        build.setQuantity("skar-rp-2000-1d", 1)
        build.setOrdered(listOf("skar-evl-12-d2", "skar-rp-2000-1d"), true)
        build.setOrdered(listOf("skar-rp-2000-1d"), false)
        assertEquals(setOf("skar-evl-12-d2"), FileBuildRepository(file).ordered.value)
    }

    @Test
    fun partTakenOutIsNoLongerOrdered() = runBlocking {
        val build = FileBuildRepository(file)
        build.setQuantity("skar-evl-12-d2", 2)
        build.setOrdered(listOf("skar-evl-12-d2"), true)
        build.setQuantity("skar-evl-12-d2", 0)
        assertEquals(emptySet<String>(), build.ordered.value)
    }

    @Test
    fun buildSavedByAnOlderVersionStillOpens() {
        // Before the app asked for the year and kept a checklist, the file had neither.
        file.writeText("""{"vehicle":{"make":"Ford","model":"F-150"},"items":{"skar-evl-12-d2":2}}""")
        val build = FileBuildRepository(file)
        assertEquals(Vehicle("Ford", "F-150"), build.vehicle.value)
        assertEquals(mapOf("skar-evl-12-d2" to 2), build.quantities.value)
        assertEquals(emptySet<String>(), build.ordered.value)
    }

    @Test
    fun unreadableFileStartsEmpty() {
        file.writeText("not json")
        assertEquals(emptyMap<String, Int>(), FileBuildRepository(file).quantities.value)
        assertEquals(null, FileBuildRepository(file).vehicle.value)
    }
}

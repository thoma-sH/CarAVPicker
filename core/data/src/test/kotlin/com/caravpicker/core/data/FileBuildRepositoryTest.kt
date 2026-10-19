package com.caravpicker.core.data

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
    fun unreadableFileStartsEmpty() {
        file.writeText("not json")
        assertEquals(emptyMap<String, Int>(), FileBuildRepository(file).quantities.value)
    }
}

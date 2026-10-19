package com.caravpicker.core.data

import com.caravpicker.core.domain.BuildRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/** Keeps the build in a small JSON file, so it's still there the next time the app opens. */
class FileBuildRepository(private val file: File) : BuildRepository {
    private val state = MutableStateFlow(read())

    override val quantities: StateFlow<Map<String, Int>> = state.asStateFlow()

    override suspend fun setQuantity(productId: String, quantity: Int) {
        state.update { build ->
            if (quantity > 0) build + (productId to quantity) else build - productId
        }
        save()
    }

    private fun read(): Map<String, Int> =
        if (file.exists()) runCatching { Json.decodeFromString<Map<String, Int>>(file.readText()) }.getOrDefault(emptyMap()) else emptyMap()

    private suspend fun save() = withContext(Dispatchers.IO) {
        file.writeText(Json.encodeToString(state.value))
    }
}

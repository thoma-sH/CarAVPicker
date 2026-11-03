package com.caravpicker.feature.parts.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.startingQuantity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PartDetailViewModel(
    private val catalogRepository: CatalogRepository,
    private val buildRepository: BuildRepository,
    private val productId: String,
) : ViewModel() {
    private val _uiState = MutableStateFlow<PartDetailUiState>(PartDetailUiState.Loading)
    val uiState: StateFlow<PartDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val product = catalogRepository.product(productId)
            if (product == null) {
                _uiState.value = PartDetailUiState.NotFound
                return@launch
            }
            // Keeps the "in your build" button up to date.
            buildRepository.quantities.collect { build ->
                _uiState.value = PartDetailUiState.Loaded(product, build[productId] ?: 0)
            }
        }
    }

    fun addToBuild() {
        val state = _uiState.value
        if (state !is PartDetailUiState.Loaded) return
        viewModelScope.launch { buildRepository.setQuantity(productId, state.product.startingQuantity) }
    }
}

sealed interface PartDetailUiState {
    data object Loading : PartDetailUiState

    data object NotFound : PartDetailUiState

    data class Loaded(val product: Product, val inBuild: Int = 0) : PartDetailUiState
}

package com.caravpicker.feature.parts.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.startingQuantity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PartDetailViewModel(
    catalogRepository: CatalogRepository,
    private val buildRepository: BuildRepository,
    private val productId: String,
) : ViewModel() {
    val uiState: StateFlow<PartDetailUiState> = combine(
        flow { emit(catalogRepository.product(productId)) },
        buildRepository.quantities,
    ) { product, build ->
        if (product == null) PartDetailUiState.NotFound else PartDetailUiState.Loaded(product, build[productId] ?: 0)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PartDetailUiState.Loading)

    fun addToBuild() {
        val product = (uiState.value as? PartDetailUiState.Loaded)?.product ?: return
        viewModelScope.launch { buildRepository.setQuantity(productId, product.startingQuantity) }
    }
}

sealed interface PartDetailUiState {
    data object Loading : PartDetailUiState

    data object NotFound : PartDetailUiState

    data class Loaded(val product: Product, val inBuild: Int = 0) : PartDetailUiState
}

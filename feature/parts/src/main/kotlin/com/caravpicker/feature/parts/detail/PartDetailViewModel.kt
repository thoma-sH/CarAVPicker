package com.caravpicker.feature.parts.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.Product
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

class PartDetailViewModel(repository: CatalogRepository, productId: String) : ViewModel() {
    val uiState: StateFlow<PartDetailUiState> = flow {
        val product = repository.product(productId)
        emit(if (product == null) PartDetailUiState.NotFound else PartDetailUiState.Loaded(product))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PartDetailUiState.Loading)
}

sealed interface PartDetailUiState {
    data object Loading : PartDetailUiState

    data object NotFound : PartDetailUiState

    data class Loaded(val product: Product) : PartDetailUiState
}

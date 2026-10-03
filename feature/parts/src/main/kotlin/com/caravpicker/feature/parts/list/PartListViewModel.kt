package com.caravpicker.feature.parts.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.Product
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

class PartListViewModel(repository: CatalogRepository, category: PartCategory) : ViewModel() {
    val uiState: StateFlow<PartListUiState> = flow {
        val products = repository.products(category).sortedBy { it.priceCents }
        emit(PartListUiState.Loaded(products))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PartListUiState.Loading)
}

sealed interface PartListUiState {
    data object Loading : PartListUiState

    data class Loaded(val products: List<Product>) : PartListUiState
}

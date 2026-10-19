package com.caravpicker.feature.build

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.BuildLine
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.StoreOrder
import com.caravpicker.core.domain.buildLines
import com.caravpicker.core.domain.storeOrders
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BuildViewModel(
    catalogRepository: CatalogRepository,
    private val buildRepository: BuildRepository,
) : ViewModel() {
    val uiState: StateFlow<BuildUiState> = combine(
        flow { emit(catalogRepository.catalog()) },
        buildRepository.quantities,
    ) { catalog, quantities ->
        BuildUiState.Loaded(buildLines(quantities, catalog))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BuildUiState.Loading)

    fun setQuantity(productId: String, quantity: Int) {
        viewModelScope.launch { buildRepository.setQuantity(productId, quantity) }
    }
}

sealed interface BuildUiState {
    data object Loading : BuildUiState

    data class Loaded(val lines: List<BuildLine>) : BuildUiState {
        val totalCents: Int get() = lines.sumOf { it.totalCents }
        val orders: List<StoreOrder> get() = storeOrders(lines)
    }
}

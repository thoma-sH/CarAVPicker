package com.caravpicker.feature.build

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.BuildLine
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.StoreOrder
import com.caravpicker.core.domain.buildLines
import com.caravpicker.core.domain.storeOrders
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BuildViewModel(
    private val catalogRepository: CatalogRepository,
    private val buildRepository: BuildRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<BuildUiState>(BuildUiState.Loading)
    val uiState: StateFlow<BuildUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val catalog = catalogRepository.catalog()
            buildRepository.quantities.collect { quantities ->
                _uiState.value = BuildUiState.Loaded(buildLines(quantities, catalog))
            }
        }
    }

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

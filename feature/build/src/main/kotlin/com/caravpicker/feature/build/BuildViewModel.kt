package com.caravpicker.feature.build

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.BuildLine
import com.caravpicker.core.domain.BuildNote
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.StoreOrder
import com.caravpicker.core.domain.Vehicle
import com.caravpicker.core.domain.VehicleRepository
import com.caravpicker.core.domain.buildLines
import com.caravpicker.core.domain.checkBuild
import com.caravpicker.core.domain.storeOrders
import com.caravpicker.core.domain.vehicleInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class BuildViewModel(
    private val catalogRepository: CatalogRepository,
    private val buildRepository: BuildRepository,
    private val vehicleRepository: VehicleRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<BuildUiState>(BuildUiState.Loading)
    val uiState: StateFlow<BuildUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val catalog = catalogRepository.catalog()
            val vehicles = vehicleRepository.vehicles()
            // The check runs again whenever a part, the car or the checklist changes.
            combine(buildRepository.quantities, buildRepository.vehicle, buildRepository.ordered) { quantities, vehicle, ordered ->
                val lines = buildLines(quantities, catalog, ordered)
                BuildUiState.Loaded(lines, vehicle, checkBuild(lines, vehicle, vehicleInfo(vehicle, vehicles)))
            }.collect { _uiState.value = it }
        }
    }

    fun setOrdered(productIds: List<String>, isOrdered: Boolean) {
        viewModelScope.launch { buildRepository.setOrdered(productIds, isOrdered) }
    }

    fun setQuantity(productId: String, quantity: Int) {
        viewModelScope.launch { buildRepository.setQuantity(productId, quantity) }
    }
}

sealed interface BuildUiState {
    data object Loading : BuildUiState

    data class Loaded(
        val lines: List<BuildLine>,
        val vehicle: Vehicle? = null,
        val notes: List<BuildNote> = emptyList(),
    ) : BuildUiState {
        val totalCents: Int get() = lines.sumOf { it.totalCents }
        val orderedCount: Int get() = lines.count { it.ordered }
        val leftToBuyCents: Int get() = lines.filter { !it.ordered }.sumOf { it.totalCents }
        val orders: List<StoreOrder> get() = storeOrders(lines)
    }
}

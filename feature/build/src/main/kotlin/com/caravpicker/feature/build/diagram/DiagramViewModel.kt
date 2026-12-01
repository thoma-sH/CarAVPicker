package com.caravpicker.feature.build.diagram

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.BodyStyle
import com.caravpicker.core.domain.BuildParts
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.Vehicle
import com.caravpicker.core.domain.VehicleRepository
import com.caravpicker.core.domain.buildLines
import com.caravpicker.core.domain.buildParts
import com.caravpicker.core.domain.vehicleInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class DiagramViewModel(
    private val catalogRepository: CatalogRepository,
    private val buildRepository: BuildRepository,
    private val vehicleRepository: VehicleRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<DiagramUiState>(DiagramUiState.Loading)
    val uiState: StateFlow<DiagramUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val catalog = catalogRepository.catalog()
            val vehicles = vehicleRepository.vehicles()
            combine(buildRepository.quantities, buildRepository.vehicle) { quantities, vehicle ->
                val lines = buildLines(quantities, catalog)
                val info = vehicleInfo(vehicle, vehicles)
                DiagramUiState.Loaded(
                    parts = buildParts(lines),
                    isEmpty = lines.isEmpty(),
                    vehicle = vehicle,
                    // A sedan stands in until the car is picked.
                    body = info?.body ?: BodyStyle.Sedan,
                    stockAlternatorAmps = info?.stockAlternatorAmps,
                )
            }.collect { _uiState.value = it }
        }
    }
}

sealed interface DiagramUiState {
    data object Loading : DiagramUiState

    data class Loaded(
        val parts: BuildParts,
        val isEmpty: Boolean,
        val vehicle: Vehicle? = null,
        val body: BodyStyle = BodyStyle.Sedan,
        val stockAlternatorAmps: Int? = null,
    ) : DiagramUiState
}

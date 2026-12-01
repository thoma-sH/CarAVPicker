package com.caravpicker.feature.build.vehicle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.Vehicle
import com.caravpicker.core.domain.VehicleInfo
import com.caravpicker.core.domain.VehicleRepository
import com.caravpicker.core.domain.vehicleInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Offers every make, model and year in the vehicles file. */
class VehicleViewModel(
    private val vehicleRepository: VehicleRepository,
    private val buildRepository: BuildRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<VehicleUiState>(VehicleUiState.Loading)
    val uiState: StateFlow<VehicleUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val vehicles = vehicleRepository.vehicles()
            buildRepository.vehicle.collect { current ->
                _uiState.value = VehicleUiState.Loaded(vehicles, current, vehicleInfo(current, vehicles))
            }
        }
    }

    fun setVehicle(vehicle: Vehicle?) {
        viewModelScope.launch { buildRepository.setVehicle(vehicle) }
    }
}

sealed interface VehicleUiState {
    data object Loading : VehicleUiState

    /** [current] is the build's car and [currentInfo] what the file knows about it. */
    data class Loaded(
        val vehicles: List<VehicleInfo>,
        val current: Vehicle?,
        val currentInfo: VehicleInfo? = null,
    ) : VehicleUiState
}

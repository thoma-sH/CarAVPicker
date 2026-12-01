package com.caravpicker.feature.parts.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.AlternatorSpecs
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.BuildSub
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.DinSize
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.RadioFit
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.Vehicle
import com.caravpicker.core.domain.VehicleInfo
import com.caravpicker.core.domain.VehicleRepository
import com.caravpicker.core.domain.boxFits
import com.caravpicker.core.domain.boxFitsSpace
import com.caravpicker.core.domain.buildLines
import com.caravpicker.core.domain.findBuildSub
import com.caravpicker.core.domain.fits
import com.caravpicker.core.domain.vehicleInfo
import com.caravpicker.core.ui.FacetState
import com.caravpicker.core.ui.PartFilter
import com.caravpicker.core.ui.facetStates
import com.caravpicker.core.ui.facets
import com.caravpicker.core.ui.sortedFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PartListViewModel(
    private val catalogRepository: CatalogRepository,
    private val buildRepository: BuildRepository,
    private val vehicleRepository: VehicleRepository,
    private val category: PartCategory,
) : ViewModel() {
    private val _uiState = MutableStateFlow<PartListUiState>(PartListUiState.Loading)
    val uiState: StateFlow<PartListUiState> = _uiState.asStateFlow()

    private val facets = category.facets()
    private var allParts = listOf<Product>()
    private var filter = PartFilter()
    private var buildSub: BuildSub? = null
    private var vehicle: Vehicle? = null
    private var info: VehicleInfo? = null
    private var onlyPartsThatFit = true
    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            val catalog = catalogRepository.catalog()
            val vehicles = vehicleRepository.vehicles()
            allParts = catalog.products.filter { it.category == category }
            // The lists that depend on the build follow it as parts are added or the car changes.
            combine(buildRepository.quantities, buildRepository.vehicle) { quantities, car -> quantities to car }
                .collect { (quantities, car) ->
                    if (category == PartCategory.Enclosure) buildSub = findBuildSub(buildLines(quantities, catalog))
                    vehicle = car
                    info = vehicleInfo(car, vehicles)
                    refresh()
                }
        }
    }

    fun setFilter(filter: PartFilter) {
        this.filter = filter
        refresh()
    }

    fun setOnlyPartsThatFit(on: Boolean) {
        onlyPartsThatFit = on
        refresh()
    }

    // Filtering and sorting a few thousand parts takes long enough to drop frames, so it runs off
    // the main thread. A newer refresh replaces one that's still running.
    private fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.value = withContext(Dispatchers.Default) { loaded() }
        }
    }

    private fun loaded(): PartListUiState.Loaded {
        // Alternators are made per vehicle, so the list waits for the car instead of showing every one.
        val needsVehicle = category == PartCategory.Alternator && vehicle == null
        val parts = when {
            needsVehicle -> emptyList()
            onlyPartsThatFit -> allParts.filter { fitsBuild(it) }
            else -> allParts
        }
        return PartListUiState.Loaded(
            products = parts.filter { filter.matches(it, facets) }.sortedFor(filter.sort),
            filter = filter,
            facets = facetStates(parts, facets, filter),
            buildSub = buildSub,
            vehicle = vehicle,
            vehicleInfo = info,
            onlyPartsThatFit = onlyPartsThatFit,
            needsVehicle = needsVehicle,
        )
    }

    /**
     * Boxes have to suit the build's sub and go in the car. Alternators have to be listed for the
     * car. Speakers and head units have to be a size the car takes, when the app knows it.
     */
    private fun fitsBuild(part: Product): Boolean {
        val sub = buildSub
        val car = vehicle
        val carInfo = info
        return when (val specs = part.specs) {
            is EnclosureSpecs -> {
                val space = carInfo?.boxSpace
                (sub == null || boxFits(specs, sub)) &&
                    (car == null || specs.fits(car, carInfo)) &&
                    (space == null || specs.vehicle != null || boxFitsSpace(specs, space) != false)
            }
            is AlternatorSpecs -> car == null || specs.fits(car, carInfo)
            is SpeakerSpecs -> {
                val front = carInfo?.frontSpeaker
                val rear = carInfo?.rearSpeaker
                (front == null && rear == null) || specs.kind == SpeakerKind.Midrange || specs.size == front || specs.size == rear
            }
            is HeadUnitSpecs -> carInfo?.radio != RadioFit.SingleDin || specs.dinSize == DinSize.SingleDin
            else -> true
        }
    }
}

sealed interface PartListUiState {
    data object Loading : PartListUiState

    /**
     * [products] are the ones that pass [filter], in its order; [facets] are what the filter sheet
     * shows. [buildSub] is the sub in the build when this is the box list and the build has one,
     * [vehicle] is the car the build goes in and [vehicleInfo] what the app knows about it.
     * [needsVehicle] is set on the alternator list until the car is picked.
     */
    data class Loaded(
        val products: List<Product>,
        val filter: PartFilter,
        val facets: List<FacetState>,
        val buildSub: BuildSub? = null,
        val vehicle: Vehicle? = null,
        val vehicleInfo: VehicleInfo? = null,
        val onlyPartsThatFit: Boolean = false,
        val needsVehicle: Boolean = false,
    ) : PartListUiState
}

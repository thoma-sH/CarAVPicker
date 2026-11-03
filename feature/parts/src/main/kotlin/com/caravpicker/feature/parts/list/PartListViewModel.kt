package com.caravpicker.feature.parts.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.BuildSub
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.boxFits
import com.caravpicker.core.domain.buildLines
import com.caravpicker.core.domain.findBuildSub
import com.caravpicker.core.ui.FacetState
import com.caravpicker.core.ui.PartFilter
import com.caravpicker.core.ui.facetStates
import com.caravpicker.core.ui.facets
import com.caravpicker.core.ui.sortedFor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PartListViewModel(
    private val catalogRepository: CatalogRepository,
    private val buildRepository: BuildRepository,
    private val category: PartCategory,
) : ViewModel() {
    private val _uiState = MutableStateFlow<PartListUiState>(PartListUiState.Loading)
    val uiState: StateFlow<PartListUiState> = _uiState.asStateFlow()

    private val facets = category.facets()
    private var allParts = listOf<Product>()
    private var filter = PartFilter()
    private var buildSub: BuildSub? = null
    private var onlyBoxesThatFit = true

    init {
        viewModelScope.launch {
            val catalog = catalogRepository.catalog()
            allParts = catalog.products.filter { it.category == category }
            // Only the box list cares about the build, and it follows it as parts are added or removed.
            buildRepository.quantities.collect { quantities ->
                if (category == PartCategory.Enclosure) buildSub = findBuildSub(buildLines(quantities, catalog))
                refresh()
            }
        }
    }

    fun setFilter(filter: PartFilter) {
        this.filter = filter
        refresh()
    }

    fun setOnlyBoxesThatFit(on: Boolean) {
        onlyBoxesThatFit = on
        refresh()
    }

    private fun refresh() {
        val sub = buildSub
        val parts = if (sub != null && onlyBoxesThatFit) {
            allParts.filter { part ->
                val box = part.specs
                box is EnclosureSpecs && boxFits(box, sub)
            }
        } else {
            allParts
        }
        _uiState.value = PartListUiState.Loaded(
            products = parts.filter { filter.matches(it, facets) }.sortedFor(filter.sort),
            filter = filter,
            facets = facetStates(parts, facets, filter),
            buildSub = sub,
            onlyBoxesThatFit = onlyBoxesThatFit,
        )
    }
}

sealed interface PartListUiState {
    data object Loading : PartListUiState

    /**
     * [products] are the ones that pass [filter], in its order; [facets] are what the filter sheet
     * shows. [buildSub] is the sub in the build when this is the box list and the build has one.
     */
    data class Loaded(
        val products: List<Product>,
        val filter: PartFilter,
        val facets: List<FacetState>,
        val buildSub: BuildSub? = null,
        val onlyBoxesThatFit: Boolean = false,
    ) : PartListUiState
}

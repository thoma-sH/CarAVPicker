package com.caravpicker.feature.parts.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.Product
import com.caravpicker.core.ui.FacetState
import com.caravpicker.core.ui.PartFilter
import com.caravpicker.core.ui.facetStates
import com.caravpicker.core.ui.facets
import com.caravpicker.core.ui.sortedFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

class PartListViewModel(repository: CatalogRepository, category: PartCategory) : ViewModel() {
    private val facets = category.facets()
    private val filter = MutableStateFlow(PartFilter())
    private val products = flow { emit(repository.products(category)) }

    // Counting every option against every other filter takes a moment with 1,800 boxes, so it runs off the main thread.
    val uiState: StateFlow<PartListUiState> = combine(products, filter) { all, filter ->
        PartListUiState.Loaded(
            products = all.filter { filter.matches(it, facets) }.sortedFor(filter.sort),
            filter = filter,
            facets = facetStates(all, facets, filter),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PartListUiState.Loading)

    fun setFilter(filter: PartFilter) {
        this.filter.value = filter
    }
}

sealed interface PartListUiState {
    data object Loading : PartListUiState

    /** [products] are the ones that pass [filter], in its order; [facets] are what the filter sheet shows. */
    data class Loaded(
        val products: List<Product>,
        val filter: PartFilter,
        val facets: List<FacetState>,
    ) : PartListUiState
}

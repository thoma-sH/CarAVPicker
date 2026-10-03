package com.caravpicker.feature.parts.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.Product
import com.caravpicker.core.ui.FilterOptions
import com.caravpicker.core.ui.PartFilter
import com.caravpicker.core.ui.filterOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

class PartListViewModel(repository: CatalogRepository, category: PartCategory) : ViewModel() {
    private val filter = MutableStateFlow(PartFilter())
    private val products = flow { emit(repository.products(category).sortedBy { it.priceCents }) }

    val uiState: StateFlow<PartListUiState> = combine(products, filter) { all, filter ->
        PartListUiState.Loaded(
            products = all.filter(filter::matches),
            filter = filter,
            filterOptions = filterOptions(all),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PartListUiState.Loading)

    fun setFilter(filter: PartFilter) {
        this.filter.value = filter
    }
}

sealed interface PartListUiState {
    data object Loading : PartListUiState

    /** [products] are the ones that pass [filter]; [filterOptions] come from the whole category. */
    data class Loaded(
        val products: List<Product>,
        val filter: PartFilter,
        val filterOptions: FilterOptions,
    ) : PartListUiState
}

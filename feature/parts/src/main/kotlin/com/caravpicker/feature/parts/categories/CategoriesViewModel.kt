package com.caravpicker.feature.parts.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.buildLines
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

class CategoriesViewModel(catalogRepository: CatalogRepository, buildRepository: BuildRepository) : ViewModel() {
    val uiState: StateFlow<CategoriesUiState> = combine(
        flow { emit(catalogRepository.catalog()) },
        buildRepository.quantities,
    ) { catalog, quantities ->
        val build = buildLines(quantities, catalog)
        CategoriesUiState.Loaded(
            partCounts = catalog.products.groupingBy { it.category }.eachCount(),
            updatedOn = LocalDate.parse(catalog.updatedOn),
            buildParts = build.size,
            buildTotalCents = build.sumOf { it.totalCents },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState.Loading)
}

sealed interface CategoriesUiState {
    data object Loading : CategoriesUiState

    data class Loaded(
        val partCounts: Map<PartCategory, Int>,
        val updatedOn: LocalDate,
        val buildParts: Int = 0,
        val buildTotalCents: Int = 0,
    ) : CategoriesUiState
}

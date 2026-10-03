package com.caravpicker.feature.parts.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.PartCategory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

class CategoriesViewModel(repository: CatalogRepository) : ViewModel() {
    val uiState: StateFlow<CategoriesUiState> = flow {
        val catalog = repository.catalog()
        emit(
            CategoriesUiState.Loaded(
                partCounts = catalog.products.groupingBy { it.category }.eachCount(),
                updatedOn = LocalDate.parse(catalog.updatedOn),
            ),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState.Loading)
}

sealed interface CategoriesUiState {
    data object Loading : CategoriesUiState

    data class Loaded(
        val partCounts: Map<PartCategory, Int>,
        val updatedOn: LocalDate,
    ) : CategoriesUiState
}

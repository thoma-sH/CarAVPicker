package com.caravpicker.feature.parts.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.buildLines
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

class CategoriesViewModel(
    private val catalogRepository: CatalogRepository,
    private val buildRepository: BuildRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<CategoriesUiState>(CategoriesUiState.Loading)
    val uiState: StateFlow<CategoriesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val catalog = catalogRepository.catalog()
            val partCounts = catalog.products.groupingBy { it.category }.eachCount()
            // The build row on the home screen updates whenever a part is added or removed.
            buildRepository.quantities.collect { quantities ->
                val build = buildLines(quantities, catalog)
                _uiState.value = CategoriesUiState.Loaded(
                    partCounts = partCounts,
                    updatedOn = LocalDate.parse(catalog.updatedOn),
                    buildParts = build.size,
                    buildTotalCents = build.sumOf { it.totalCents },
                )
            }
        }
    }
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

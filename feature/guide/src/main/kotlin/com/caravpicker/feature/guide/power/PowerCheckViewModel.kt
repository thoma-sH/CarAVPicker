package com.caravpicker.feature.guide.power

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.Build
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.Catalog
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.DEFAULT_ALTERNATOR_AMPS
import com.caravpicker.core.domain.PowerAdvice
import com.caravpicker.core.domain.PowerVerdict
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.pickedProducts
import com.caravpicker.core.domain.powerAdvice
import com.caravpicker.core.domain.powerBudget
import com.caravpicker.core.domain.powerVerdict
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class PowerCheckViewModel(catalog: CatalogRepository, private val builds: BuildRepository) : ViewModel() {
    val uiState: StateFlow<PowerCheckUiState> = builds.build
        .map { build -> if (build == null) PowerCheckUiState.Loading else powerState(build, catalog.catalog()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PowerCheckUiState.Loading)

    fun setAlternator(amps: Int?) = builds.update { it.copy(alternatorAmps = amps) }

    fun toggleBig3Kit(id: String) = builds.update { it.copy(big3KitId = if (it.big3KitId == id) null else id) }

    fun markChecked() = builds.update { it.copy(powerChecked = true) }
}

sealed interface PowerCheckUiState {
    data object Loading : PowerCheckUiState

    data class Ready(
        val drawAmps: Int,
        val alternatorAmps: Int,
        val alternatorKnown: Boolean,
        val verdict: PowerVerdict,
        val advice: List<PowerAdvice>,
        val big3Kits: List<Product>,
        val big3KitId: String?,
    ) : PowerCheckUiState
}

private fun powerState(build: Build, catalog: Catalog): PowerCheckUiState.Ready {
    val pickedSpecs = build.pickedProducts(catalog).mapValues { (_, product) -> product.specs }
    val drawAmps = powerBudget(build, pickedSpecs).drawAmps
    val alternatorAmps = build.alternatorAmps ?: DEFAULT_ALTERNATOR_AMPS
    val verdict = powerVerdict(drawAmps, alternatorAmps)
    return PowerCheckUiState.Ready(
        drawAmps = drawAmps,
        alternatorAmps = alternatorAmps,
        alternatorKnown = build.alternatorAmps != null,
        verdict = verdict,
        advice = powerAdvice(verdict, build.bassLevel),
        big3Kits = catalog.products.filter { it.specs is Big3KitSpecs }.sortedBy { it.priceCents },
        big3KitId = build.big3KitId,
    )
}

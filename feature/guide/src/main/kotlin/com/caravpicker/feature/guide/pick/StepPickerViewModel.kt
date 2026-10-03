package com.caravpicker.feature.guide.pick

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.Build
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.BuildStep
import com.caravpicker.core.domain.Catalog
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.Match
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.matchForStep
import com.caravpicker.core.domain.pickedProducts
import com.caravpicker.core.domain.powerBudget
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class StepPickerViewModel(
    catalog: CatalogRepository,
    private val builds: BuildRepository,
    private val step: BuildStep,
) : ViewModel() {
    val uiState: StateFlow<StepPickerUiState> = builds.build
        .map { build -> if (build == null) StepPickerUiState.Loading else pickerState(step, build, catalog.catalog()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StepPickerUiState.Loading)

    fun pick(product: Product) = builds.update { it.withPick(step, product.id) }

    fun skip() = builds.update { it.withSkip(step) }

    fun setSubCount(count: Int) = builds.update { it.copy(subCount = count) }

    fun setSpeakerPairs(pairs: Int) = builds.update { it.copy(speakerPairs = pairs) }
}

sealed interface StepPickerUiState {
    data object Loading : StepPickerUiState

    data class Ready(
        val step: BuildStep,
        val subCount: Int,
        val speakerPairs: Int,
        /** The part the options are matched against, e.g. the sub when picking a box. */
        val rankedFor: Product?,
        val drawAmps: Int?,
        val options: List<PickOption>,
        val pickedId: String?,
    ) : StepPickerUiState
}

data class PickOption(val product: Product, val match: Match?)

private fun pickerState(step: BuildStep, build: Build, catalog: Catalog): StepPickerUiState.Ready {
    val picked = build.pickedProducts(catalog)
    val pickedSpecs = picked.mapValues { (_, product) -> product.specs }
    val options = catalog.products
        .filter { it.category == step.category }
        .map { PickOption(it, matchForStep(step, it.specs, build, pickedSpecs)) }
        .sortedWith(compareBy<PickOption> { it.match?.fit?.ordinal ?: 0 }.thenBy { it.product.priceCents })
    val rankedFor = when (step) {
        BuildStep.Enclosure, BuildStep.SubAmp -> picked[BuildStep.Subwoofer]
        BuildStep.SpeakerAmp -> picked[BuildStep.Speakers]
        else -> null
    }
    return StepPickerUiState.Ready(
        step = step,
        subCount = build.subCount,
        speakerPairs = build.speakerPairs,
        rankedFor = rankedFor,
        drawAmps = powerBudget(build, pickedSpecs).drawAmps.takeIf { step == BuildStep.WiringKit && it > 0 },
        options = options,
        pickedId = build.picks[step],
    )
}

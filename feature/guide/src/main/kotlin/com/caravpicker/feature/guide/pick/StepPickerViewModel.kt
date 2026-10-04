package com.caravpicker.feature.guide.pick

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.Build
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.BuildStep
import com.caravpicker.core.domain.Catalog
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.Match
import com.caravpicker.core.domain.PowerSource
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.matchForStep
import com.caravpicker.core.domain.pickedProducts
import com.caravpicker.core.domain.powerBudget
import com.caravpicker.core.ui.FilterOptions
import com.caravpicker.core.ui.PartFilter
import com.caravpicker.core.ui.filterOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class StepPickerViewModel(
    catalog: CatalogRepository,
    private val builds: BuildRepository,
    private val step: BuildStep,
) : ViewModel() {
    private val filter = MutableStateFlow(PartFilter())

    val uiState: StateFlow<StepPickerUiState> = combine(builds.build, filter) { build, filter ->
        if (build == null) StepPickerUiState.Loading else pickerState(step, build, catalog.catalog(), filter)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StepPickerUiState.Loading)

    fun setFilter(filter: PartFilter) {
        this.filter.value = filter
    }

    fun pick(product: Product) = builds.update { it.withPick(step, product.id) }

    fun skip() = builds.update { it.withSkip(step) }

    fun setSubCount(count: Int) = builds.update { it.copy(subCount = count) }

    fun setSpeakerPairs(pairs: Int) = builds.update { it.copy(speakerPairs = pairs) }
}

sealed interface StepPickerUiState {
    data object Loading : StepPickerUiState

    data class Ready(
        val step: BuildStep,
        val canSkip: Boolean,
        val speakerKind: SpeakerKind?,
        val powerSource: PowerSource?,
        val subCount: Int,
        val speakerPairs: Int,
        /** The part the options are matched against, e.g. the sub when picking a box. */
        val rankedFor: Product?,
        val drawAmps: Int?,
        /** Best fit first, then cheapest, after the shopper's [filter]. */
        val options: List<PickOption>,
        val pickedId: String?,
        val filter: PartFilter,
        val filterOptions: FilterOptions,
    ) : StepPickerUiState
}

data class PickOption(val product: Product, val match: Match?)

private fun pickerState(step: BuildStep, build: Build, catalog: Catalog, filter: PartFilter): StepPickerUiState.Ready {
    val picked = build.pickedProducts(catalog)
    val pickedSpecs = picked.mapValues { (_, product) -> product.specs }
    val candidates = catalog.products.filter { it.category == step.category }
    val options = candidates
        .filter(filter::matches)
        .map { PickOption(it, matchForStep(step, it.specs, build, pickedSpecs)) }
        .sortedWith(compareBy<PickOption> { it.match?.fit?.ordinal ?: 0 }.thenBy { it.product.priceCents })
    val rankedFor = when (step) {
        BuildStep.Enclosure, BuildStep.SubAmp -> picked[BuildStep.Subwoofer]
        BuildStep.SpeakerAmp -> picked[BuildStep.Speakers]
        else -> null
    }
    return StepPickerUiState.Ready(
        step = step,
        canSkip = build.canSkip(step),
        speakerKind = build.speakerKind,
        powerSource = build.powerSource,
        subCount = build.subCount,
        speakerPairs = build.speakerPairs,
        rankedFor = rankedFor,
        drawAmps = powerBudget(build, pickedSpecs).drawAmps.takeIf { step == BuildStep.WiringKit && it > 0 },
        options = options,
        pickedId = build.picks[step],
        filter = filter,
        filterOptions = filterOptions(candidates),
    )
}

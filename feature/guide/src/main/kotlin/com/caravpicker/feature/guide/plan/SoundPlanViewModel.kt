package com.caravpicker.feature.guide.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.Build
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.BuildStep
import com.caravpicker.core.domain.Catalog
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.Loudness
import com.caravpicker.core.domain.PowerPick
import com.caravpicker.core.domain.PowerSource
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SystemGoal
import com.caravpicker.core.domain.recommendPower
import com.caravpicker.core.domain.typicalCost
import com.caravpicker.core.domain.typicalPrice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

class SoundPlanViewModel(catalog: CatalogRepository, private val builds: BuildRepository) : ViewModel() {
    private val startingBuild = builds.build.value
    private val answers = MutableStateFlow(Answers(startingBuild?.speakerKind, startingBuild?.powerSource))

    val uiState: StateFlow<SoundPlanUiState> = combine(builds.build, answers) { build, answers ->
        if (build == null) {
            SoundPlanUiState.Loading
        } else {
            planState(build, answers, catalog.catalog(), isChange = startingBuild?.speakerKind != null)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SoundPlanUiState.Loading)

    fun setKind(kind: SpeakerKind) = answers.update { it.copy(kind = kind) }

    fun setPower(power: PowerSource) = answers.update { it.copy(power = power) }

    fun setLoudness(loudness: Loudness) = answers.update { it.copy(loudness = loudness) }

    fun setSubLater(subLater: Boolean) = answers.update { it.copy(subLater = subLater) }

    fun savePlan() {
        val state = uiState.value as? SoundPlanUiState.Ready ?: return
        val kind = state.kind ?: return
        builds.update { it.withPlan(kind, state.power) }
    }
}

private data class Answers(
    val kind: SpeakerKind? = null,
    /** Null until the shopper taps a card, so the recommendation stands in. */
    val power: PowerSource? = null,
    val loudness: Loudness = Loudness.TurnedUp,
    val subLater: Boolean = false,
)

sealed interface SoundPlanUiState {
    data object Loading : SoundPlanUiState

    data class Ready(
        val goal: SystemGoal,
        val kind: SpeakerKind?,
        val power: PowerSource,
        val recommended: PowerPick,
        val loudness: Loudness,
        val subLater: Boolean,
        val coaxialPrices: IntRange?,
        val componentPrices: IntRange?,
        /** The checklist this plan leads to. */
        val steps: List<BuildStep>,
        val budget: IntRange,
        /** The build already had a plan, so this changes it. */
        val isChange: Boolean,
    ) : SoundPlanUiState
}

private fun planState(build: Build, answers: Answers, catalog: Catalog, isChange: Boolean): SoundPlanUiState.Ready {
    // A full system has its sub on the way already.
    val subComing = build.goal == SystemGoal.FullSystem || answers.subLater
    val recommended = recommendPower(answers.kind, answers.loudness, subComing)
    val power = answers.power ?: recommended.source
    val planned = build.withPlan(answers.kind ?: SpeakerKind.Coaxial, power)
    val speakers = catalog.products.filter { it.specs is SpeakerSpecs }
    fun pricesOf(kind: SpeakerKind) = typicalPrice(speakers.filter { (it.specs as SpeakerSpecs).kind == kind })
    return SoundPlanUiState.Ready(
        goal = build.goal,
        kind = answers.kind,
        power = power,
        recommended = recommended,
        loudness = answers.loudness,
        subLater = answers.subLater,
        coaxialPrices = pricesOf(SpeakerKind.Coaxial),
        componentPrices = pricesOf(SpeakerKind.Component),
        steps = planned.steps,
        budget = typicalCost(planned, catalog),
        isChange = isChange,
    )
}

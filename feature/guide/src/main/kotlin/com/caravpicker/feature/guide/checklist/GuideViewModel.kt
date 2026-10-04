package com.caravpicker.feature.guide.checklist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caravpicker.core.domain.Build
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.BuildStep
import com.caravpicker.core.domain.Catalog
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.DEFAULT_ALTERNATOR_AMPS
import com.caravpicker.core.domain.Fit
import com.caravpicker.core.domain.Match
import com.caravpicker.core.domain.PowerSource
import com.caravpicker.core.domain.PowerVerdict
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SystemGoal
import com.caravpicker.core.domain.matchForStep
import com.caravpicker.core.domain.pickedProducts
import com.caravpicker.core.domain.powerBudget
import com.caravpicker.core.domain.powerVerdict
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class GuideViewModel(catalog: CatalogRepository, private val builds: BuildRepository) : ViewModel() {
    val uiState: StateFlow<GuideUiState> = builds.build
        .map { build -> if (build == null) GuideUiState.NoBuild else guideState(build, catalog.catalog()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GuideUiState.Loading)

    fun startOver() = builds.clear()
}

sealed interface GuideUiState {
    data object Loading : GuideUiState

    data object NoBuild : GuideUiState

    data class Ready(
        val goal: SystemGoal,
        /** The walkthrough's answers, null when it was skipped. */
        val speakerKind: SpeakerKind?,
        val powerSource: PowerSource?,
        val steps: List<StepRow>,
        val nextStep: BuildStep?,
        val started: Boolean,
        val totalCents: Int,
        val big3Kit: Product?,
        val power: PowerSummary?,
    ) : GuideUiState {
        val hasProblems: Boolean get() = steps.any { it.match?.fit == Fit.Poor || it.match?.fit == Fit.NoFit }
    }
}

data class StepRow(
    val step: BuildStep,
    val number: Int,
    val status: StepStatus,
    val product: Product?,
    val quantity: Int,
    val match: Match?,
    val optional: Boolean,
)

enum class StepStatus { Done, Next, Upcoming, Skipped }

data class PowerSummary(val drawAmps: Int, val alternatorAmps: Int, val verdict: PowerVerdict)

private fun guideState(build: Build, catalog: Catalog): GuideUiState.Ready {
    val picked = build.pickedProducts(catalog)
    val pickedSpecs = picked.mapValues { (_, product) -> product.specs }
    val rows = build.steps.mapIndexed { index, step ->
        val product = picked[step]
        StepRow(
            step = step,
            number = index + 1,
            status = when {
                step in build.skipped -> StepStatus.Skipped
                build.isDone(step) -> StepStatus.Done
                step == build.nextStep -> StepStatus.Next
                else -> StepStatus.Upcoming
            },
            product = product,
            quantity = build.quantityOf(step),
            match = product?.let { matchForStep(step, it.specs, build, pickedSpecs) },
            optional = build.canSkip(step),
        )
    }
    val big3Kit = catalog.products.find { it.id == build.big3KitId }
    val drawAmps = powerBudget(build, pickedSpecs).drawAmps
    val alternatorAmps = build.alternatorAmps ?: DEFAULT_ALTERNATOR_AMPS
    return GuideUiState.Ready(
        goal = build.goal,
        speakerKind = build.speakerKind,
        powerSource = build.powerSource,
        steps = rows,
        nextStep = build.nextStep,
        started = build.picks.isNotEmpty() || build.skipped.isNotEmpty(),
        totalCents = rows.sumOf { (it.product?.priceCents ?: 0) * it.quantity } + (big3Kit?.priceCents ?: 0),
        big3Kit = big3Kit,
        power = if (drawAmps > 0) {
            PowerSummary(drawAmps, alternatorAmps, powerVerdict(drawAmps, alternatorAmps))
        } else {
            null
        },
    )
}

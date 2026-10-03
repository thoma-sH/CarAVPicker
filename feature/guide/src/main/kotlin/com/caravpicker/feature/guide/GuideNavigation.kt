package com.caravpicker.feature.guide

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.BuildStep
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.feature.guide.checklist.GuideScreen
import com.caravpicker.feature.guide.checklist.GuideViewModel
import com.caravpicker.feature.guide.pick.StepPickerScreen
import com.caravpicker.feature.guide.pick.StepPickerViewModel
import com.caravpicker.feature.guide.power.PowerCheckScreen
import com.caravpicker.feature.guide.power.PowerCheckViewModel
import com.caravpicker.feature.guide.start.GuideStartScreen
import kotlinx.serialization.Serializable

@Serializable
data object GuideStartRoute

@Serializable
data object GuideRoute

@Serializable
data class StepPickerRoute(val step: BuildStep)

@Serializable
data object PowerCheckRoute

fun NavGraphBuilder.guideScreens(
    catalog: CatalogRepository,
    builds: BuildRepository,
    navController: NavController,
    onOpenPart: (String) -> Unit,
    onBrowse: () -> Unit,
) {
    composable<GuideStartRoute> {
        GuideStartScreen(
            onStart = { goal, level ->
                builds.start(goal, level)
                navController.navigate(GuideRoute)
            },
            onBrowse = onBrowse,
        )
    }
    composable<GuideRoute> {
        val viewModel = viewModel { GuideViewModel(catalog, builds) }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        GuideScreen(
            uiState = uiState,
            onStepClick = { step ->
                if (step == BuildStep.PowerCheck) {
                    navController.navigate(PowerCheckRoute)
                } else {
                    navController.navigate(StepPickerRoute(step))
                }
            },
            onStartOver = {
                viewModel.startOver()
                navController.popBackStack(GuideStartRoute, inclusive = false)
            },
            onBack = { navController.navigateUp() },
        )
    }
    composable<StepPickerRoute> { entry ->
        val step = entry.toRoute<StepPickerRoute>().step
        val viewModel = viewModel { StepPickerViewModel(catalog, builds, step) }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        StepPickerScreen(
            uiState = uiState,
            onPick = { product ->
                viewModel.pick(product)
                navController.navigateUp()
            },
            onSkip = {
                viewModel.skip()
                navController.navigateUp()
            },
            onSubCount = viewModel::setSubCount,
            onSpeakerPairs = viewModel::setSpeakerPairs,
            onFilterChange = viewModel::setFilter,
            onOpenPart = onOpenPart,
            onBack = { navController.navigateUp() },
        )
    }
    composable<PowerCheckRoute> {
        val viewModel = viewModel { PowerCheckViewModel(catalog, builds) }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        PowerCheckScreen(
            uiState = uiState,
            onAlternator = viewModel::setAlternator,
            onToggleKit = viewModel::toggleBig3Kit,
            onOpenPart = onOpenPart,
            onDone = {
                viewModel.markChecked()
                navController.navigateUp()
            },
            onBack = { navController.navigateUp() },
        )
    }
}

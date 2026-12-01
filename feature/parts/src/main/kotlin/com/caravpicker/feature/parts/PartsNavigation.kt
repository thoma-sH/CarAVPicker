package com.caravpicker.feature.parts

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.VehicleRepository
import com.caravpicker.feature.parts.categories.CategoriesScreen
import com.caravpicker.feature.parts.categories.CategoriesViewModel
import com.caravpicker.feature.parts.detail.PartDetailScreen
import com.caravpicker.feature.parts.detail.PartDetailViewModel
import com.caravpicker.feature.parts.list.PartListScreen
import com.caravpicker.feature.parts.list.PartListViewModel
import kotlinx.serialization.Serializable

@Serializable
data object CategoriesRoute

@Serializable
data class PartListRoute(val category: PartCategory)

@Serializable
data class PartDetailRoute(val productId: String)

fun NavGraphBuilder.partsScreens(
    repository: CatalogRepository,
    buildRepository: BuildRepository,
    vehicleRepository: VehicleRepository,
    navController: NavController,
    onOpenBuild: () -> Unit,
    onOpenVehicle: () -> Unit,
    onOpenLearn: () -> Unit,
    onOpenHowWePick: () -> Unit,
) {
    composable<CategoriesRoute> {
        val viewModel = viewModel { CategoriesViewModel(repository, buildRepository) }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        CategoriesScreen(
            uiState = uiState,
            onCategoryClick = { navController.navigate(PartListRoute(it)) },
            onBuildClick = onOpenBuild,
            onLearnClick = onOpenLearn,
            onHowWePickClick = onOpenHowWePick,
        )
    }
    composable<PartListRoute> { entry ->
        val category = entry.toRoute<PartListRoute>().category
        val viewModel = viewModel { PartListViewModel(repository, buildRepository, vehicleRepository, category) }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        PartListScreen(
            category = category,
            uiState = uiState,
            onFilterChange = viewModel::setFilter,
            onOnlyPartsThatFitChange = viewModel::setOnlyPartsThatFit,
            onSetVehicle = onOpenVehicle,
            onPartClick = { navController.navigate(PartDetailRoute(it.id)) },
            onBack = { navController.navigateUp() },
        )
    }
    composable<PartDetailRoute> { entry ->
        val productId = entry.toRoute<PartDetailRoute>().productId
        val viewModel = viewModel { PartDetailViewModel(repository, buildRepository, productId) }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        PartDetailScreen(
            uiState = uiState,
            onAddToBuild = viewModel::addToBuild,
            onOpenBuild = onOpenBuild,
            onBack = { navController.navigateUp() },
        )
    }
}

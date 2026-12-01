package com.caravpicker.feature.build

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.caravpicker.core.domain.BuildRepository
import com.caravpicker.core.domain.CatalogRepository
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.VehicleRepository
import com.caravpicker.feature.build.diagram.DiagramScreen
import com.caravpicker.feature.build.diagram.DiagramViewModel
import com.caravpicker.feature.build.vehicle.VehicleScreen
import com.caravpicker.feature.build.vehicle.VehicleViewModel
import kotlinx.serialization.Serializable

@Serializable
data object BuildRoute

@Serializable
data object VehicleRoute

@Serializable
data object DiagramRoute

/** The build screens. Picking parts happens in feature:parts, so the app wires [onChooseParts] and [onPartClick]. */
fun NavGraphBuilder.buildScreens(
    catalogRepository: CatalogRepository,
    buildRepository: BuildRepository,
    vehicleRepository: VehicleRepository,
    navController: NavController,
    onChooseParts: (PartCategory) -> Unit,
    onPartClick: (String) -> Unit,
) {
    composable<BuildRoute> {
        val viewModel = viewModel { BuildViewModel(catalogRepository, buildRepository, vehicleRepository) }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        BuildScreen(
            uiState = uiState,
            onQuantityChange = viewModel::setQuantity,
            onOrderedChange = viewModel::setOrdered,
            onChooseParts = onChooseParts,
            onPartClick = onPartClick,
            onOpenVehicle = { navController.navigate(VehicleRoute) },
            onOpenDiagram = { navController.navigate(DiagramRoute) },
            onBack = { navController.navigateUp() },
        )
    }
    composable<VehicleRoute> {
        val viewModel = viewModel { VehicleViewModel(vehicleRepository, buildRepository) }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        VehicleScreen(
            uiState = uiState,
            onVehiclePicked = { vehicle ->
                viewModel.setVehicle(vehicle)
                navController.navigateUp()
            },
            onBack = { navController.navigateUp() },
        )
    }
    composable<DiagramRoute> {
        val viewModel = viewModel { DiagramViewModel(catalogRepository, buildRepository, vehicleRepository) }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        DiagramScreen(uiState = uiState, onBack = { navController.navigateUp() })
    }
}

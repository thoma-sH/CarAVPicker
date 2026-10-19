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
import kotlinx.serialization.Serializable

@Serializable
data object BuildRoute

/** The build screen. Picking parts happens in feature:parts, so the app wires [onChooseParts] and [onPartClick]. */
fun NavGraphBuilder.buildScreens(
    catalogRepository: CatalogRepository,
    buildRepository: BuildRepository,
    navController: NavController,
    onChooseParts: (PartCategory) -> Unit,
    onPartClick: (String) -> Unit,
) {
    composable<BuildRoute> {
        val viewModel = viewModel { BuildViewModel(catalogRepository, buildRepository) }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        BuildScreen(
            uiState = uiState,
            onQuantityChange = viewModel::setQuantity,
            onChooseParts = onChooseParts,
            onPartClick = onPartClick,
            onBack = { navController.navigateUp() },
        )
    }
}

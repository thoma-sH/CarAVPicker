package com.caravpicker

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.caravpicker.feature.build.BuildRoute
import com.caravpicker.feature.build.buildScreens
import com.caravpicker.feature.learn.LearnRoute
import com.caravpicker.feature.learn.learnScreens
import com.caravpicker.feature.parts.CategoriesRoute
import com.caravpicker.feature.parts.PartDetailRoute
import com.caravpicker.feature.parts.PartListRoute
import com.caravpicker.feature.parts.partsScreens

@Composable
fun AppNavHost(container: AppContainer, modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = CategoriesRoute,
        modifier = modifier,
    ) {
        partsScreens(
            repository = container.catalogRepository,
            buildRepository = container.buildRepository,
            navController = navController,
            // Back to the build when the user came from it, so the stack doesn't grow a second copy.
            onOpenBuild = { if (!navController.popBackStack(BuildRoute, inclusive = false)) navController.navigate(BuildRoute) },
            onOpenLearn = { navController.navigate(LearnRoute) },
        )
        buildScreens(
            catalogRepository = container.catalogRepository,
            buildRepository = container.buildRepository,
            navController = navController,
            onChooseParts = { navController.navigate(PartListRoute(it)) },
            onPartClick = { navController.navigate(PartDetailRoute(it)) },
        )
        learnScreens(navController)
    }
}

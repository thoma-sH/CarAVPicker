package com.caravpicker

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.caravpicker.feature.guide.GuideStartRoute
import com.caravpicker.feature.guide.guideScreens
import com.caravpicker.feature.learn.LearnRoute
import com.caravpicker.feature.learn.LearnTopicRoute
import com.caravpicker.feature.learn.learnScreens
import com.caravpicker.feature.parts.CategoriesRoute
import com.caravpicker.feature.parts.PartDetailRoute
import com.caravpicker.feature.parts.partsScreens

@Composable
fun AppNavHost(container: AppContainer, modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = GuideStartRoute,
        modifier = modifier,
    ) {
        guideScreens(
            catalog = container.catalogRepository,
            builds = container.buildRepository,
            navController = navController,
            onOpenPart = { navController.navigate(PartDetailRoute(it)) },
            onBrowse = { navController.navigate(CategoriesRoute) },
            onLearnBasics = { navController.navigate(LearnRoute) },
            onLearn = { navController.navigate(LearnTopicRoute(it)) },
        )
        partsScreens(container.catalogRepository, navController)
        learnScreens(navController)
    }
}

package com.caravpicker

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.caravpicker.feature.parts.CategoriesRoute
import com.caravpicker.feature.parts.partsScreens

@Composable
fun AppNavHost(container: AppContainer, modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = CategoriesRoute,
        modifier = modifier,
    ) {
        partsScreens(container.catalogRepository, navController)
    }
}

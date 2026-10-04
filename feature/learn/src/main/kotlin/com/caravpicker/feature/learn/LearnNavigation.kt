package com.caravpicker.feature.learn

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.caravpicker.core.ui.LearnTopic
import kotlinx.serialization.Serializable

@Serializable
data object LearnRoute

@Serializable
data class LearnTopicRoute(val topic: LearnTopic)

fun NavGraphBuilder.learnScreens(navController: NavController) {
    composable<LearnRoute> {
        LearnScreen(
            onOpenTopic = { navController.navigate(LearnTopicRoute(it)) },
            onBack = { navController.navigateUp() },
        )
    }
    composable<LearnTopicRoute> { entry ->
        LearnTopicScreen(
            topic = entry.toRoute<LearnTopicRoute>().topic,
            onOpenTopic = { navController.navigate(LearnTopicRoute(it)) },
            onBack = { navController.navigateUp() },
        )
    }
}

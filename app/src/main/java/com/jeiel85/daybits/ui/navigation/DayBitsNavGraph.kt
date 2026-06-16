package com.jeiel85.daybits.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.jeiel85.daybits.ui.screen.CameraCaptureScreen
import com.jeiel85.daybits.ui.screen.SettingsScreen
import com.jeiel85.daybits.ui.screen.TimelineScreen
import com.jeiel85.daybits.ui.viewmodel.VlogViewModel

@Composable
fun DayBitsNavGraph(
    navController: NavHostController,
    viewModel: VlogViewModel,
    startDestination: String = NavRoutes.TIMELINE
) {
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(NavRoutes.TIMELINE) {
            TimelineScreen(navController = navController, viewModel = viewModel)
        }
        composable(NavRoutes.CAMERA) {
            CameraCaptureScreen(navController = navController, viewModel = viewModel)
        }
        composable(NavRoutes.SETTINGS) {
            SettingsScreen(navController = navController, viewModel = viewModel)
        }
    }
}

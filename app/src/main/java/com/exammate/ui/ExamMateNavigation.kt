package com.exammate.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.exammate.ui.examschedule.ExamScheduleScreen
import com.exammate.ui.home.HomeScreen
import com.exammate.ui.importfiles.ImportScreen
import com.exammate.ui.processing.ProcessingScreen
import com.exammate.ui.review.ReviewScreen
import com.exammate.ui.settings.SettingsScreen

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Import : Screen("import")
    data object Settings : Screen("settings")
    data object Processing : Screen("processing/{scheduleId}") {
        fun createRoute(scheduleId: Long) = "processing/$scheduleId"
    }
    data object Review : Screen("review/{scheduleId}") {
        fun createRoute(scheduleId: Long) = "review/$scheduleId"
    }
    data object ExamSchedule : Screen("exam_schedule/{scheduleId}") {
        fun createRoute(scheduleId: Long) = "exam_schedule/$scheduleId"
    }
}

@Composable
fun ExamMateNavHost(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route
    ) {
        composable(Screen.Home.route) {
            HomeScreen(
                onCreateSchedule = { navController.navigate(Screen.Import.route) },
                onOpenSchedule = { id ->
                    navController.navigate(Screen.ExamSchedule.createRoute(id))
                },
                onOpenSettings = { navController.navigate(Screen.Settings.route) }
            )
        }
        composable(Screen.Import.route) {
            ImportScreen(
                onStartProcessing = { scheduleId ->
                    navController.navigate(Screen.Processing.createRoute(scheduleId)) {
                        popUpTo(Screen.Import.route) { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Processing.route) { backStackEntry ->
            val scheduleId = backStackEntry.arguments?.getString("scheduleId")?.toLongOrNull() ?: 0L
            ProcessingScreen(
                scheduleId = scheduleId,
                onProcessingComplete = {
                    navController.navigate(Screen.Review.createRoute(scheduleId)) {
                        popUpTo(Screen.Processing.route) { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Review.route) { backStackEntry ->
            val scheduleId = backStackEntry.arguments?.getString("scheduleId")?.toLongOrNull() ?: 0L
            ReviewScreen(
                scheduleId = scheduleId,
                onConfirm = {
                    navController.navigate(Screen.ExamSchedule.createRoute(scheduleId)) {
                        popUpTo(Screen.Home.route)
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Screen.ExamSchedule.route) { backStackEntry ->
            val scheduleId = backStackEntry.arguments?.getString("scheduleId")?.toLongOrNull() ?: 0L
            ExamScheduleScreen(
                scheduleId = scheduleId,
                onReview = { navController.navigate(Screen.Review.createRoute(scheduleId)) },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Settings.route) {
            SettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}

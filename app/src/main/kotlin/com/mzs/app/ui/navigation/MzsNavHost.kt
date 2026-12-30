package com.mzs.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mzs.app.ui.screens.home.HomeScreen
import com.mzs.app.ui.screens.login.LoginScreen
import com.mzs.app.ui.screens.pair.PairScreen
import com.mzs.app.ui.screens.settings.SettingsScreen
import com.mzs.app.ui.screens.splash.SplashDestination
import com.mzs.app.ui.screens.splash.SplashScreen

@Composable
fun MzsNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = MzsRoute.Splash,
        modifier = modifier,
        enterTransition = {
            fadeIn(animationSpec = tween(320)) +
                slideInHorizontally(animationSpec = tween(320)) { it / 10 }
        },
        exitTransition = {
            fadeOut(animationSpec = tween(260)) +
                slideOutHorizontally(animationSpec = tween(260)) { -it / 12 }
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(280)) +
                slideInHorizontally(animationSpec = tween(280)) { -it / 12 }
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(240)) +
                slideOutHorizontally(animationSpec = tween(240)) { it / 10 }
        },
    ) {
        composable<MzsRoute.Splash>(
            enterTransition = { fadeIn(tween(260)) },
            exitTransition = { fadeOut(tween(340)) },
        ) {
            SplashScreen(
                onNavigate = { destination ->
                    val target = when (destination) {
                        SplashDestination.Login -> MzsRoute.Login
                        SplashDestination.Pair -> MzsRoute.Pair
                        SplashDestination.Home -> MzsRoute.Home
                    }
                    navController.navigate(target) {
                        popUpTo(MzsRoute.Splash) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable<MzsRoute.Login> {
            LoginScreen(
                onAuthenticated = { isPaired ->
                    val target = if (isPaired) MzsRoute.Home else MzsRoute.Pair
                    navController.navigate(target) {
                        popUpTo(MzsRoute.Login) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable<MzsRoute.Pair> {
            PairScreen(
                onPaired = {
                    navController.navigate(MzsRoute.Home) {
                        popUpTo(MzsRoute.Pair) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onOpenSettings = {
                    navController.navigate(MzsRoute.Settings) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable<MzsRoute.Home> {
            HomeScreen(
                onOpenSettings = {
                    navController.navigate(MzsRoute.Settings) {
                        launchSingleTop = true
                    }
                },
                onUnpaired = {
                    navController.navigate(MzsRoute.Pair) {
                        popUpTo(MzsRoute.Home) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable<MzsRoute.Settings> {
            SettingsScreen(
                onBackClick = { navController.popBackStack() },
                onLoggedOut = {
                    navController.navigate(MzsRoute.Login) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onUnpaired = {
                    navController.navigate(MzsRoute.Pair) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}

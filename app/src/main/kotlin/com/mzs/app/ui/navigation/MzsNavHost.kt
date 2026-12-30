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
                onNavigateToLogin = {
                    navController.navigate(MzsRoute.Login) {
                        popUpTo(MzsRoute.Splash) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable<MzsRoute.Login> {
            LoginScreen(
                onContinueToHome = {
                    navController.navigate(MzsRoute.Home) {
                        popUpTo(MzsRoute.Login) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable<MzsRoute.Home> {
            HomeScreen(
                onBackToLogin = {
                    navController.navigate(MzsRoute.Login) {
                        popUpTo(MzsRoute.Home) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}

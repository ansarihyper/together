package com.mzs.app.ui.screens.main

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mzs.app.ui.components.MzsBottomNavBar
import com.mzs.app.ui.components.MzsBottomNavReservedHeight
import com.mzs.app.ui.components.MzsBottomTab
import com.mzs.app.ui.navigation.MzsRoute
import com.mzs.app.ui.screens.chat.ChatScreen
import com.mzs.app.ui.screens.home.HomeScreen
import com.mzs.app.ui.screens.movie.MovieHubScreen
import com.mzs.app.ui.screens.movie.MoviePlayerScreen
import com.mzs.app.ui.screens.music.MusicLibraryScreen
import com.mzs.app.ui.screens.music.NowPlayingScreen
import com.mzs.app.ui.screens.music.TogetherHubScreen
import com.mzs.app.ui.screens.placeholder.PlaceholderFeatureScreen
import com.mzs.app.ui.screens.settings.SettingsScreen
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground

@Composable
fun MainScreen(
    onLoggedOut: () -> Unit,
    onUnpaired: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MainViewModel = hiltViewModel(),
) {
    val tabNavController = rememberNavController()
    val backStackEntry by tabNavController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val chatUnreadCount by viewModel.chatUnreadCount.collectAsStateWithLifecycle()

    val selectedTab = when {
        destination?.hierarchy?.any { it.hasRoute<MzsRoute.ChatTab>() } == true -> MzsBottomTab.Chat
        destination?.hierarchy?.any { it.hasRoute<MzsRoute.TogetherTab>() } == true -> MzsBottomTab.Together
        destination?.hierarchy?.any { it.hasRoute<MzsRoute.SettingsTab>() } == true -> MzsBottomTab.Settings
        else -> MzsBottomTab.Home
    }

    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val isTopLevelTab = destination == null || MzsBottomTab.entries.any { tab ->
        when (tab) {
            MzsBottomTab.Home -> destination.hasRoute<MzsRoute.HomeTab>()
            MzsBottomTab.Chat -> destination.hasRoute<MzsRoute.ChatTab>()
            MzsBottomTab.Together -> destination.hasRoute<MzsRoute.TogetherTab>()
            MzsBottomTab.Settings -> destination.hasRoute<MzsRoute.SettingsTab>()
        }
    }
    val showBottomBar = isTopLevelTab && !(selectedTab == MzsBottomTab.Chat && isImeVisible)

    LifecycleResumeEffect(selectedTab) {
        if (selectedTab != MzsBottomTab.Chat) {
            viewModel.refreshUnreadCount()
        }
        onPauseOrDispose { }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == MzsBottomTab.Chat) {
            viewModel.clearUnreadBadge()
        } else {
            viewModel.refreshUnreadCount()
        }
    }

    fun navigateToTab(tab: MzsBottomTab) {
        val target: MzsRoute = when (tab) {
            MzsBottomTab.Home -> MzsRoute.HomeTab
            MzsBottomTab.Chat -> MzsRoute.ChatTab
            MzsBottomTab.Together -> MzsRoute.TogetherTab
            MzsBottomTab.Settings -> MzsRoute.SettingsTab
        }
        tabNavController.navigate(target) {
            popUpTo(tabNavController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MzsBackground),
    ) {
        NavHost(
            navController = tabNavController,
            startDestination = MzsRoute.HomeTab,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(animationSpec = tween(220)) },
            exitTransition = { fadeOut(animationSpec = tween(180)) },
            popEnterTransition = { fadeIn(animationSpec = tween(220)) },
            popExitTransition = { fadeOut(animationSpec = tween(180)) },
        ) {
            composable<MzsRoute.HomeTab> {
                HomeScreen(
                    bottomBarPadding = MzsBottomNavReservedHeight,
                    onWatchMovieClick = {
                        tabNavController.navigate(MzsRoute.MovieHub) { launchSingleTop = true }
                    },
                    onOpenMoviePlayer = {
                        tabNavController.navigate(MzsRoute.MoviePlayer) { launchSingleTop = true }
                    },
                    onListenMusicClick = {
                        tabNavController.navigate(MzsRoute.NowPlaying) { launchSingleTop = true }
                    },
                    onChatClick = { navigateToTab(MzsBottomTab.Chat) },
                    onVideoCallClick = {
                        tabNavController.navigate(MzsRoute.VideoCall) { launchSingleTop = true }
                    },
                    onUnpaired = onUnpaired,
                )
            }

            composable<MzsRoute.ChatTab> {
                ChatScreen(
                    bottomBarPadding = if (isImeVisible) 0.dp else MzsBottomNavReservedHeight,
                )
            }

            composable<MzsRoute.TogetherTab> {
                TogetherHubScreen(
                    onOpenNowPlaying = {
                        tabNavController.navigate(MzsRoute.NowPlaying) { launchSingleTop = true }
                    },
                    onOpenLibrary = {
                        tabNavController.navigate(MzsRoute.MusicLibrary) { launchSingleTop = true }
                    },
                    onOpenWatchMovie = {
                        tabNavController.navigate(MzsRoute.MovieHub) { launchSingleTop = true }
                    },
                    bottomBarPadding = MzsBottomNavReservedHeight,
                )
            }

            composable<MzsRoute.SettingsTab> {
                SettingsScreen(
                    showBackButton = false,
                    bottomBarPadding = MzsBottomNavReservedHeight,
                    onBackClick = {},
                    onLoggedOut = onLoggedOut,
                    onUnpaired = onUnpaired,
                )
            }

            composable<MzsRoute.WatchMovie>(
                enterTransition = {
                    fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 8 }
                },
                popExitTransition = {
                    fadeOut(tween(220)) + slideOutHorizontally(tween(220)) { it / 8 }
                },
            ) {
                MovieHubScreen(
                    onBackClick = { tabNavController.popBackStack() },
                    onOpenPlayer = {
                        tabNavController.navigate(MzsRoute.MoviePlayer) { launchSingleTop = true }
                    },
                )
            }

            composable<MzsRoute.MovieHub>(
                enterTransition = {
                    fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 8 }
                },
                popExitTransition = {
                    fadeOut(tween(220)) + slideOutHorizontally(tween(220)) { it / 8 }
                },
            ) {
                MovieHubScreen(
                    onBackClick = { tabNavController.popBackStack() },
                    onOpenPlayer = {
                        tabNavController.navigate(MzsRoute.MoviePlayer) { launchSingleTop = true }
                    },
                )
            }

            composable<MzsRoute.MoviePlayer>(
                enterTransition = { fadeIn(tween(220)) },
                popExitTransition = { fadeOut(tween(200)) },
            ) {
                MoviePlayerScreen(
                    onBackClick = { tabNavController.popBackStack() },
                )
            }

            composable<MzsRoute.ListenMusic>(
                enterTransition = {
                    fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 8 }
                },
                popExitTransition = {
                    fadeOut(tween(220)) + slideOutHorizontally(tween(220)) { it / 8 }
                },
            ) {
                NowPlayingScreen(
                    onBackClick = { tabNavController.popBackStack() },
                    onOpenLibrary = {
                        tabNavController.navigate(MzsRoute.MusicLibrary) { launchSingleTop = true }
                    },
                )
            }

            composable<MzsRoute.NowPlaying>(
                enterTransition = {
                    fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 8 }
                },
                popExitTransition = {
                    fadeOut(tween(220)) + slideOutHorizontally(tween(220)) { it / 8 }
                },
            ) {
                NowPlayingScreen(
                    onBackClick = { tabNavController.popBackStack() },
                    onOpenLibrary = {
                        tabNavController.navigate(MzsRoute.MusicLibrary) { launchSingleTop = true }
                    },
                )
            }

            composable<MzsRoute.MusicLibrary>(
                enterTransition = {
                    fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 8 }
                },
                popExitTransition = {
                    fadeOut(tween(220)) + slideOutHorizontally(tween(220)) { it / 8 }
                },
            ) {
                MusicLibraryScreen(
                    onBackClick = { tabNavController.popBackStack() },
                    onSongSelected = {
                        val returnedToPlayer = tabNavController.popBackStack(
                            route = MzsRoute.NowPlaying,
                            inclusive = false,
                        )
                        if (!returnedToPlayer) {
                            tabNavController.navigate(MzsRoute.NowPlaying) { launchSingleTop = true }
                        }
                    },
                )
            }

            composable<MzsRoute.VideoCall>(
                enterTransition = {
                    fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 8 }
                },
                popExitTransition = {
                    fadeOut(tween(220)) + slideOutHorizontally(tween(220)) { it / 8 }
                },
            ) {
                PlaceholderFeatureScreen(
                    title = "Video Call",
                    subtitle = "Face to face",
                    description = "Coming in next phase",
                    icon = Icons.Rounded.Videocam,
                    accentColor = MzsAccent,
                    onBackClick = { tabNavController.popBackStack() },
                )
            }
        }

        if (showBottomBar) {
            MzsBottomNavBar(
                selectedTab = selectedTab,
                chatUnreadCount = chatUnreadCount,
                onSelectTab = ::navigateToTab,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

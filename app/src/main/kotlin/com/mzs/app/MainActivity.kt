package com.mzs.app

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.mzs.app.data.media.PipStateHolder
import com.mzs.app.data.remote.ForegroundScreenTracker
import com.mzs.app.data.remote.MzsNotificationHelper
import com.mzs.app.domain.repository.PushRepository
import com.mzs.app.ui.navigation.MzsNavHost
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsBackground
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var pipStateHolder: PipStateHolder

    @Inject
    lateinit var foregroundScreenTracker: ForegroundScreenTracker

    @Inject
    lateinit var notificationHelper: MzsNotificationHelper

    @Inject
    lateinit var pushRepository: PushRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        notificationHelper.ensureChannels()
        handleDeepLinkIntent(intent)
        lifecycleScope.launch {
            pushRepository.refreshAndSyncCurrentToken()
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        setContent {
            MZSTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MzsBackground,
                ) {
                    MzsNavHost()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        foregroundScreenTracker.setAppInForeground(true)
    }

    override fun onPause() {
        foregroundScreenTracker.setAppInForeground(false)
        super.onPause()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipStateHolder.updatePipMode(isInPictureInPictureMode)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val route = intent?.getStringExtra(MzsNotificationHelper.EXTRA_DEEP_LINK_ROUTE)
        if (!route.isNullOrBlank()) {
            foregroundScreenTracker.enqueueRoute(route)
            intent.removeExtra(MzsNotificationHelper.EXTRA_DEEP_LINK_ROUTE)
        }
    }
}

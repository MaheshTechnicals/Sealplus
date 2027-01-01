package com.junkfood.seal

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.LocalNetworkPrompt
import com.junkfood.seal.ui.common.SettingsProvider
import com.junkfood.seal.ui.common.StoragePermissionEffect
import com.junkfood.seal.ui.common.ThemedToastHost
import com.junkfood.seal.ui.page.AppEntry
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.onboarding.OnboardingScreen
import com.junkfood.seal.ui.page.security.LockScreen
import com.junkfood.seal.ui.page.splash.SplashScreen
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.AuthenticationManager
import com.junkfood.seal.util.ONBOARDING_COMPLETED
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.matchUrlFromSharedText
import com.junkfood.seal.util.setLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.compose.KoinContext

class MainActivity : AppCompatActivity() {
    private val dialogViewModel: DownloadDialogViewModel by viewModel()
    private var isAppInBackground = false

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT < 33) {
            lifecycleScope.launch(Dispatchers.IO) {
                setLanguage(PreferenceUtil.getLocaleFromPreference())
            }
        }
        enableEdgeToEdge()

        // Handle shared URL from intent on cold launch. A recreated activity still has its old
        // intent, which must not replace a newer link that is waiting behind the lock screen.
        if (savedInstanceState == null) {
            handleLink(intent)
        }
        
        setContent {
            KoinContext {
                val windowSizeClass = calculateWindowSizeClass(this)
                // Someone who taps a notification or shares a link wants to see that at once.
                var showSplash by rememberSaveable {
                    mutableStateOf(intent.hasCategory(Intent.CATEGORY_LAUNCHER))
                }
                var showOnboarding by remember { mutableStateOf(!ONBOARDING_COMPLETED.getBoolean()) }
                // Read before the first frame, so the app is never shown before the lock screen.
                var isLocked by remember {
                    mutableStateOf(!showOnboarding && AuthenticationManager.isAuthenticationNeeded())
                }
                
                SettingsProvider(windowWidthSizeClass = windowSizeClass.widthSizeClass) {
                    SealTheme(
                        darkTheme = LocalDarkTheme.current.isDarkTheme(),
                        isHighContrastModeEnabled = LocalDarkTheme.current.isHighContrastModeEnabled,
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            when {
                                showSplash -> {
                                    SplashScreen(
                                        onSplashFinished = {
                                            showSplash = false
                                        }
                                    )
                                }
                                showOnboarding -> {
                                    OnboardingScreen(
                                        onFinish = {
                                            ONBOARDING_COMPLETED.updateBoolean(true)
                                            isLocked = AuthenticationManager.isAuthenticationNeeded()
                                            showOnboarding = false
                                        }
                                    )
                                }
                                // The app is not composed while locked. An overlay is not enough:
                                // dialogs and sheets open above it, and screen readers read under it.
                                // A shared link stays in dialogViewModel until the home page is shown.
                                isLocked -> {
                                    LockScreen(
                                        onUnlocked = {
                                            isLocked = false
                                        }
                                    )
                                }
                                else -> {
                                    StoragePermissionEffect()
                                    LocalNetworkPrompt()
                                    AppEntry(dialogViewModel = dialogViewModel)
                                }
                            }

                            // Themed toast overlay – always on top
                            ThemedToastHost()
                        }
                    }
                }
            }
        }
    }
    
    override fun onPause() {
        super.onPause()
        isAppInBackground = true
        AuthenticationManager.onAppPaused()
    }
    
    override fun onResume() {
        super.onResume()
        val wasInBackground = isAppInBackground
        isAppInBackground = false
        if (wasInBackground && AuthenticationManager.isSecurityEnabled() && 
            AuthenticationManager.isAuthenticationNeeded()) {
            // Trigger re-authentication by recreating activity
            recreate()
            return
        }
        // If a download's foreground-service promotion was blocked earlier while the app was
        // backgrounded without a battery-optimization exemption (see DownloadService), the app
        // being visible now satisfies Android's visible-app exemption — retry immediately so
        // the download notification/foreground status catches up without waiting on the next
        // task-state change.
        App.retryForegroundPromotionIfNeeded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    /** A link for the download sheet or for the browser. Both wait until the app is unlocked. */
    private fun handleLink(intent: Intent) {
        if (intent.action == ACTION_OPEN_IN_BROWSER) {
            intent.getStringExtra(Intent.EXTRA_TEXT)
                ?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                ?.let(dialogViewModel::openInBrowser)
        } else {
            intent.getSharedURL()?.let(dialogViewModel::setSharedUrl)
        }
    }

    private fun Intent.getSharedURL(): String? {
        val intent = this

        return when (intent.action) {
            Intent.ACTION_SEND -> {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedContent ->
                    intent.removeExtra(Intent.EXTRA_TEXT)
                    matchUrlFromSharedText(sharedContent).also { matchedUrl ->
                        if (sharedUrlCached != matchedUrl) {
                            sharedUrlCached = matchedUrl
                        }
                    }
                }
            }

            else -> {
                null
            }
        }
    }

    companion object {
        /** Opens the link in [Intent.EXTRA_TEXT] in the browser of the app. */
        const val ACTION_OPEN_IN_BROWSER = "com.junkfood.seal.action.OPEN_IN_BROWSER"
        private const val TAG = "MainActivity"
        private var sharedUrlCached = ""
    }
}

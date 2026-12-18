package com.mealplanner.app

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mealplanner.app.data.media.ImportedJsonRecipe
import com.mealplanner.app.data.media.RecipeJsonImporter
import com.mealplanner.app.data.media.RecipeUrlImporter
import com.mealplanner.app.domain.model.AppPreferences
import com.mealplanner.app.ui.auth.AccessDeniedScreen
import com.mealplanner.app.ui.auth.AuthGateUiState
import com.mealplanner.app.ui.auth.AuthViewModel
import com.mealplanner.app.ui.auth.LoginScreen
import com.mealplanner.app.ui.common.StartupSplashOverlay
import com.mealplanner.app.ui.common.StartupSplashState
import com.mealplanner.app.ui.navigation.AppDestination
import com.mealplanner.app.ui.navigation.MealPlannerApp
import com.mealplanner.app.ui.theme.MealPlannerTheme
import com.mealplanner.app.ui.theme.isDarkThemeActive
import com.mealplanner.app.ui.theme.resolveAppHeaderColors
import com.mealplanner.app.widget.WidgetSyncHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

data class IncomingNavigationRequest(
    val id: Long = System.nanoTime(),
    val targetTab: AppDestination? = null,
    val focusShoppingManualInput: Boolean = false,
    val sharedRecipeUrl: String? = null,
    val sharedRecipeText: String? = null,
    val sharedRecipeJson: ImportedJsonRecipe? = null
)

class MainActivity : ComponentActivity() {

    private val pendingNavRequest = MutableStateFlow<IncomingNavigationRequest?>(null)

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch {
            WidgetSyncHelper.updateAllWidgets(applicationContext)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        val container = (application as MealPlannerApplication).container

        setContent {
            val preferences by container.settingsRepository.preferences
                .collectAsStateWithLifecycle(initialValue = AppPreferences())
            val isDark = isDarkThemeActive(preferences.themeMode)
            val navRequest by pendingNavRequest.collectAsStateWithLifecycle()

            MealPlannerTheme(
                themeMode = preferences.themeMode,
                useDynamicColor = preferences.useDynamicColor
            ) {
                val authViewModel: AuthViewModel = viewModel(
                    factory = AuthViewModel.factory(container)
                )
                val authState by authViewModel.uiState.collectAsStateWithLifecycle()
                val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
                val shouldPlaySplash = remember { !StartupSplashState.hasPlayed && animatorsEnabled }
                var minDurationElapsed by remember { mutableStateOf(!shouldPlaySplash) }

                LaunchedEffect(shouldPlaySplash) {
                    if (shouldPlaySplash) {
                        delay(550)
                        minDurationElapsed = true
                    }
                }

                val showSplash = shouldPlaySplash && (authState is AuthGateUiState.Loading || !minDurationElapsed)

                LaunchedEffect(showSplash) {
                    if (!showSplash && shouldPlaySplash) {
                        StartupSplashState.hasPlayed = true
                    }
                }

                val (headerBg, _) = resolveAppHeaderColors()
                val headerNeedsLightIcons = headerBg.luminance() < 0.5f
                val useLightStatusBarIcons = isDark || (showSplash && headerNeedsLightIcons)

                DisposableEffect(isDark, useLightStatusBarIcons) {
                    enableEdgeToEdge(
                        statusBarStyle = if (useLightStatusBarIcons) {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        },
                        navigationBarStyle = if (isDark) {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        }
                    )
                    onDispose {}
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (val gate = authState) {
                        AuthGateUiState.Loading -> {
                            if (showSplash) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(headerBg)
                                )
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.background,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator()
                                    }
                                }
                            }
                        }

                        is AuthGateUiState.SignedOut -> LoginScreen(
                            isSigningIn = gate.isSigningIn,
                            errorMessage = gate.errorMessage,
                            onSignInClick = { authViewModel.signInWithGoogle(this@MainActivity) }
                        )

                        is AuthGateUiState.AccessDenied -> AccessDeniedScreen(
                            user = gate.user,
                            message = gate.message,
                            onRetryClick = authViewModel::retryAccess,
                            onSignOutClick = { authViewModel.signOut(this@MainActivity) }
                        )

                        is AuthGateUiState.Authenticated -> MealPlannerApp(
                            container = container,
                            incomingNavigationRequest = navRequest,
                            onConsumeNavigationRequest = { consumedId ->
                                if (pendingNavRequest.value?.id == consumedId) {
                                    pendingNavRequest.value = null
                                }
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = showSplash,
                        exit = fadeOut(animationSpec = tween(durationMillis = 200))
                    ) {
                        StartupSplashOverlay()
                    }
                }
            }
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            val importedJson = RecipeJsonImporter.parse(sharedText)
            if (importedJson != null) {
                pendingNavRequest.value = IncomingNavigationRequest(
                    targetTab = AppDestination.DISHES,
                    sharedRecipeJson = importedJson
                )
                return
            }
            val extractedUrl = RecipeUrlImporter.extractFirstUrl(sharedText)
            if (extractedUrl != null) {
                val captionText = if (RecipeUrlImporter.isSocialMediaUrl(extractedUrl)) {
                    RecipeUrlImporter.extractSharedCaptionWithoutUrl(sharedText, extractedUrl)
                } else {
                    null
                }
                pendingNavRequest.value = IncomingNavigationRequest(
                    targetTab = AppDestination.DISHES,
                    sharedRecipeUrl = extractedUrl,
                    sharedRecipeText = captionText
                )
                return
            } else if (sharedText.isNotBlank()) {
                pendingNavRequest.value = IncomingNavigationRequest(
                    targetTab = AppDestination.DISHES,
                    sharedRecipeText = sharedText.trim()
                )
                return
            }
        }

        val startTabName = intent.getStringExtra(EXTRA_START_TAB)
        val focusManual = intent.getBooleanExtra(EXTRA_FOCUS_MANUAL_ADD, false)
        val targetTab = startTabName?.let { raw ->
            runCatching { AppDestination.valueOf(raw) }.getOrNull()
        }
        if (targetTab != null || focusManual) {
            intent.removeExtra(EXTRA_START_TAB)
            intent.removeExtra(EXTRA_FOCUS_MANUAL_ADD)
            pendingNavRequest.value = IncomingNavigationRequest(
                targetTab = targetTab ?: AppDestination.SHOPPING,
                focusShoppingManualInput = focusManual
            )
        }
    }

    companion object {
        const val EXTRA_START_TAB = "extra_start_tab"
        const val EXTRA_FOCUS_MANUAL_ADD = "extra_focus_manual_add"
    }
}

package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ar.configureAppCheck
import com.example.core.AppConstants
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.studio.StudioScreen
import com.example.ui.studio.StudioViewModel
import com.example.ui.theme.AirDrawTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            AirDrawTheme {
                AirDrawApp()
            }
        }
    }
}

@Composable
fun AirDrawApp(viewModel: StudioViewModel = viewModel()) {
    val navController = rememberNavController()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = AppConstants.ROUTE_SPLASH,
    ) {
        composable(AppConstants.ROUTE_SPLASH) {
            SplashScreen(
                onFinished = {
                    val dest = if (settings.onboardingCompleted) {
                        AppConstants.ROUTE_STUDIO
                    } else {
                        AppConstants.ROUTE_ONBOARDING
                    }
                    navController.navigate(dest) {
                        popUpTo(AppConstants.ROUTE_SPLASH) { inclusive = true }
                    }
                },
            )
        }

        composable(AppConstants.ROUTE_ONBOARDING) {
            OnboardingScreen(
                onFinish = {
                    viewModel.setOnboardingCompleted(true)
                    navController.navigate(AppConstants.ROUTE_STUDIO) {
                        popUpTo(AppConstants.ROUTE_ONBOARDING) { inclusive = true }
                    }
                },
            )
        }

        composable(AppConstants.ROUTE_STUDIO) {
            StudioScreen(
                viewModel = viewModel,
                onOpenGallery = { navController.navigate(AppConstants.ROUTE_GALLERY) },
                onOpenSettings = { navController.navigate(AppConstants.ROUTE_SETTINGS) },
            )
        }

        composable(AppConstants.ROUTE_GALLERY) {
            GalleryScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(AppConstants.ROUTE_SETTINGS) {
            SettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenAbout = { navController.navigate(AppConstants.ROUTE_ABOUT) },
                onReplayOnboarding = {
                    navController.navigate(AppConstants.ROUTE_ONBOARDING)
                },
            )
        }

        composable(AppConstants.ROUTE_ABOUT) {
            AboutScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

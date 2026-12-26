package com.gramm.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.gramm.app.features.biochem.BiochemicalScreen
import com.gramm.app.features.body.BodyMetricsScreen
import com.gramm.app.features.dashboard.DashboardScreen
import com.gramm.app.features.diary.DiaryScreen
import com.gramm.app.features.food.FoodAddScreen
import com.gramm.app.features.hydration.HydrationScreen
import com.gramm.app.features.onboarding.OnboardingScreen
import com.gramm.app.features.recipes.RecipesScreen
import com.gramm.app.features.scanner.BarcodeScannerScreen
import com.gramm.app.features.settings.AppIconPickerScreen
import com.gramm.app.features.settings.SettingsScreen
import com.gramm.app.presentation.components.GrammFloatingNavBar
import com.gramm.app.presentation.components.GrammNavItem
import com.gramm.app.presentation.components.GrammStatusBanner
import com.gramm.app.presentation.motion.GrammMotion
import com.gramm.app.presentation.theme.GrammTheme
import com.gramm.app.presentation.viewmodel.GrammViewModel
import kotlinx.coroutines.delay

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as GrammApplication
        val factory = GrammViewModel.Factory(
            repository = app.container.repository
        )

        setContent {
            val viewModel: GrammViewModel = viewModel(factory = factory)
            val themeSettings by viewModel.themeSettings.collectAsState()
            val appSettings by viewModel.appSettings.collectAsState()
            val profile by viewModel.profile.collectAsState()

            GrammTheme(settings = themeSettings) {
                if (!appSettings.onboardingCompleted) {
                    OnboardingScreen(
                        initialProfile = profile,
                        onSaveDraft = { draft, stepIdx ->
                            viewModel.saveOnboardingDraft(draft, stepIdx)
                        },
                        onPauseForLater = { draft, stepIdx ->
                            viewModel.pauseOnboardingForLater(draft, stepIdx)
                        },
                        onComplete = { updatedProfile, isGuest, customGoals ->
                            viewModel.completeOnboarding(updatedProfile, isGuest, customGoals)
                        }
                    )
                } else {
                    GrammMainScaffold(viewModel = viewModel)
                }
            }
        }
    }
}

private enum class BottomTab(val route: String, val labelRes: Int) {
    DASHBOARD("dashboard", R.string.nav_dashboard),
    DIARY("diary", R.string.nav_diary),
    HYDRATION("hydration", R.string.nav_hydration),
    BIOCHEM("biochem", R.string.nav_biochem),
    SETTINGS("settings", R.string.nav_settings)
}

@Composable
private fun GrammMainScaffold(viewModel: GrammViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val meals by viewModel.meals.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
    val defaultMealId = meals.firstOrNull { !it.isHidden }?.id ?: 1L
    val reducedMotion = GrammMotion.rememberReducedMotion()

    LaunchedEffect(statusBanner) {
        if (!statusBanner.isNullOrBlank()) {
            delay(3600)
            viewModel.clearStatusBanner()
        }
    }

    val navItems = remember {
        listOf(
            GrammNavItem(BottomTab.DASHBOARD.route, BottomTab.DASHBOARD.labelRes, Icons.Rounded.DonutLarge),
            GrammNavItem(BottomTab.DIARY.route, BottomTab.DIARY.labelRes, Icons.AutoMirrored.Rounded.MenuBook),
            GrammNavItem(BottomTab.HYDRATION.route, BottomTab.HYDRATION.labelRes, Icons.Rounded.WaterDrop),
            GrammNavItem(BottomTab.BIOCHEM.route, BottomTab.BIOCHEM.labelRes, Icons.Rounded.Biotech),
            GrammNavItem(BottomTab.SETTINGS.route, BottomTab.SETTINGS.labelRes, Icons.Rounded.Tune)
        )
    }

    val showBottomBar = BottomTab.entries.any { it.route == currentRoute }

    // Root Box eliminates double status-bar insets and removes the heavy black bottom container
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavHost(
            navController = navController,
            startDestination = BottomTab.DASHBOARD.route,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { GrammMotion.screenEnter(reducedMotion) },
            exitTransition = { GrammMotion.screenExit(reducedMotion) },
            popEnterTransition = { GrammMotion.screenEnter(reducedMotion) },
            popExitTransition = { GrammMotion.screenExit(reducedMotion) }
        ) {
            composable(BottomTab.DASHBOARD.route) {
                DashboardScreen(
                    viewModel = viewModel,
                    onOpenAddFood = { navController.navigate("food_add/$defaultMealId") },
                    onOpenBiochem = { navController.navigate(BottomTab.BIOCHEM.route) },
                    onOpenHydration = { navController.navigate(BottomTab.HYDRATION.route) },
                    onOpenBody = { navController.navigate("body") },
                    onOpenDiary = { navController.navigate(BottomTab.DIARY.route) },
                    onOpenScanner = { navController.navigate("scanner/$defaultMealId") }
                )
            }
            composable(BottomTab.DIARY.route) {
                DiaryScreen(
                    viewModel = viewModel,
                    onAddFoodToMeal = { mealId -> navController.navigate("food_add/$mealId") }
                )
            }
            composable(BottomTab.HYDRATION.route) {
                HydrationScreen(
                    viewModel = viewModel,
                    onBack = null
                )
            }
            composable(BottomTab.BIOCHEM.route) {
                BiochemicalScreen(viewModel = viewModel)
            }
            composable("body") {
                BodyMetricsScreen(viewModel = viewModel)
            }
            composable(BottomTab.SETTINGS.route) {
                SettingsScreen(
                    viewModel = viewModel,
                    onOpenRecipes = { navController.navigate("recipes") },
                    onOpenHydration = { navController.navigate(BottomTab.HYDRATION.route) },
                    onOpenBody = { navController.navigate("body") },
                    onOpenIconPicker = { navController.navigate("app_icon_picker") }
                )
            }
            composable("app_icon_picker") {
                AppIconPickerScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = "food_add/{mealId}",
                arguments = listOf(navArgument("mealId") { type = NavType.LongType })
            ) { entry ->
                val mealId = entry.arguments?.getLong("mealId") ?: defaultMealId
                FoodAddScreen(
                    viewModel = viewModel,
                    initialMealId = mealId,
                    onBack = { navController.popBackStack() },
                    onOpenScanner = { navController.navigate("scanner/$mealId") },
                    onOpenRecipes = { navController.navigate("recipes") }
                )
            }
            composable(
                route = "scanner/{mealId}",
                arguments = listOf(navArgument("mealId") { type = NavType.LongType })
            ) { entry ->
                val mealId = entry.arguments?.getLong("mealId") ?: defaultMealId
                BarcodeScannerScreen(
                    viewModel = viewModel,
                    targetMealId = mealId,
                    onBack = { navController.popBackStack() },
                    onOpenSearchByName = {
                        navController.popBackStack()
                        navController.navigate("food_add/$mealId")
                    }
                )
            }
            composable("recipes") {
                RecipesScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        if (showBottomBar) {
            GrammFloatingNavBar(
                items = navItems,
                currentRoute = currentRoute,
                onSelect = { route ->
                    if (route != currentRoute) {
                        navController.navigate(route) {
                            popUpTo(BottomTab.DASHBOARD.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        GrammStatusBanner(
            message = statusBanner,
            onDismiss = { viewModel.clearStatusBanner() },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        )
    }
}

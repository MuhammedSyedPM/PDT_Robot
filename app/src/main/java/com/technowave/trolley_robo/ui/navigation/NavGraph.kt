package com.technowave.trolley_robo.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.technowave.trolley_robo.presentation.rfid.RfidViewModel
import com.technowave.trolley_robo.ui.home.HomeScreen
import com.technowave.trolley_robo.ui.login.LoginScreen
import com.technowave.trolley_robo.ui.splash.SplashScreen

private fun NavHostController.safePopBackStack() {
    val currentEntry = currentBackStackEntry
    if (currentEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED && previousBackStackEntry != null) {
        popBackStack()
    }
}

private fun NavHostController.safeNavigate(
    route: String,
    builder: (NavOptionsBuilder.() -> Unit)? = null
) {
    val currentEntry = currentBackStackEntry
    if (currentEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED && currentDestination?.route != route) {
        navigate(route) {
            launchSingleTop = true
            builder?.invoke(this)
        }
    }
}

@Composable
fun NavGraph(
    onExit: () -> Unit,
    viewModel: RfidViewModel = hiltViewModel()
) {
    val navController = rememberNavController()

    DisposableEffect(Unit) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                // App is going to background
                viewModel.stopReader()
                
                // Hijack the OS snapshot by navigating *before* it's fully backgrounded
                val currentRoute = navController.currentDestination?.route
                if (currentRoute != null && currentRoute != "splash" && currentRoute != "login" && currentRoute != "home") {
                    navController.navigate("home") {
                        popUpTo("home") { inclusive = false }
                        launchSingleTop = true
                    }
                }
            }
        }
        ProcessLifecycleOwner.get().lifecycle.addObserver(observer)
        onDispose {
            ProcessLifecycleOwner.get().lifecycle.removeObserver(observer)
        }
    }

    NavHost(
        navController = navController,
        startDestination = "splash",
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) {
        composable("splash") {
            SplashScreen(
                onTimeout = {
                    if (navController.currentDestination?.route == "splash") {
                        navController.navigate("login") {
                            popUpTo("splash") { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
        composable(
            route = "login",
            enterTransition = {
                if (initialState.destination.route == "splash") {
                    androidx.compose.animation.slideInHorizontally(
                        initialOffsetX = { -it }, // starts from left and slides to 0 (rightward)
                        animationSpec = androidx.compose.animation.core.tween(700, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                    ) + androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(700))
                } else {
                    EnterTransition.None
                }
            }
        ) {
            LoginScreen(
                onLoginSuccess = {
                    if (navController.currentDestination?.route == "login") {
                        navController.navigate("home") {
                            popUpTo("login") { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
                onExit = onExit
            )
        }
        composable("home") {
            HomeScreen(
                onScanClick = { navController.safeNavigate("scan") },
                onUploadClick = { /* Deprecated/Not used directly in HomeScreen anymore if handled via LaunchedEffect */ },
                onDownloadRackClick = { 
                    navController.safeNavigate("download_rack")
                },
                onLogout = {
                    navController.safeNavigate("login") {
                        popUpTo("home") { inclusive = true }
                    }
                },
                onReportClick = { type ->
                    when (type) {
                        "rack_status" -> navController.safeNavigate("rack_status")
                        "stock_status" -> navController.safeNavigate("stock_status")
                        "to_be_uploaded" -> navController.safeNavigate("to_be_uploaded")
                    }
                },
                viewModel = viewModel
            )
        }
        composable("scan") {
            com.technowave.trolley_robo.ui.scan.ScanScreen(
                onBack = { navController.safePopBackStack() },
                onRackStatusClick = { navController.safeNavigate("rack_status") },
                viewModel = viewModel
            )
        }
        composable("download_rack") {
            com.technowave.trolley_robo.ui.download.DownloadRackScreen(
                onBack = { navController.safePopBackStack() }
            )
        }
        composable("rack_status") {
            com.technowave.trolley_robo.ui.report.RackStatusScreen(
                onBack = { navController.safePopBackStack() }
            )
        }
        composable("stock_status") {
            com.technowave.trolley_robo.ui.report.StockStatusScreen(
                onBack = { navController.safePopBackStack() }
            )
        }
        composable("to_be_uploaded") {
            com.technowave.trolley_robo.ui.report.ToBeUploadedScreen(
                onBack = { navController.safePopBackStack() },
                viewModel = viewModel
            )
        }
    }
}

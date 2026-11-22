package com.example.fanmonitor.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.fanmonitor.screens.FanMonitorSplashScreen
import com.example.fanmonitor.screens.details.FanMonitorDetailsScreen
import com.example.fanmonitor.screens.home.FanMonitorHomeScreen
import com.example.fanmonitor.screens.home.DeviceSensorsScreen
import com.example.fanmonitor.screens.login.FanMonitorLoginScreen

@Composable
fun FanMonitorNavigation() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = FanMonitorScreens.SplashScreen.name){

        composable(FanMonitorScreens.SplashScreen.name){
            FanMonitorSplashScreen(navController = navController)
        }

        composable(FanMonitorScreens.HomeScreen.name){
            FanMonitorHomeScreen(navController = navController)
        }

        composable(FanMonitorScreens.LoginScreen.name){
            FanMonitorLoginScreen(navController = navController)
        }

        composable("${FanMonitorScreens.DeviceScreen.name}/{deviceId}") { entry ->
            val home = remember(entry) { navController.getBackStackEntry(FanMonitorScreens.HomeScreen.name) }
            DeviceSensorsScreen(navController, requireNotNull(entry.arguments?.getString("deviceId")), viewModel(home))
        }

        composable("${FanMonitorScreens.DetailsScreen.name}/{deviceId}/{sensorId}"){ entry ->
            FanMonitorDetailsScreen(navController, entry.arguments?.getString("deviceId").orEmpty(), entry.arguments?.getString("sensorId").orEmpty())
        }

    }
}

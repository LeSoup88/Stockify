package com.stockify.app.ui.navigation

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.stockify.app.StockifyApp
import com.stockify.app.data.local.Session
import com.stockify.app.ui.auth.LoginScreen
import com.stockify.app.ui.auth.RegisterScreen
import com.stockify.app.ui.start.CreateHouseholdScreen
import com.stockify.app.ui.start.JoinHouseholdScreen
import com.stockify.app.ui.start.StartScreen

object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val GATE = "gate"
    const val START = "start"
    const val CREATE_HOUSEHOLD = "start/create"
    const val JOIN_HOUSEHOLD = "start/join"
}

/** Pindah ke [route] dan membuang semua layar sebelumnya beserta ViewModel-nya. */
private fun NavHostController.restartAt(route: String) =
    navigate(route) { popUpTo(graph.id) { inclusive = true } }

@Composable
fun AppNavigation() {
    val container = (LocalContext.current.applicationContext as StockifyApp).container
    val session by container.accountRepository.session
        .collectAsStateWithLifecycle<Session?>(initialValue = null)
    val current = session ?: return // DataStore belum terbaca, hanya sesaat.

    val navController = rememberNavController()
    val loggedIn = current.token != null
    val start = remember { if (loggedIn) Routes.GATE else Routes.LOGIN }

    // Tiap layar mengurus sendiri jaraknya dari bar sistem.
    Surface(color = MaterialTheme.colorScheme.background) {
        NavHost(navController, startDestination = start) {
            composable(Routes.LOGIN) {
                LoginScreen(current.expired, onRegister = { navController.navigate(Routes.REGISTER) })
            }
            composable(Routes.REGISTER) { RegisterScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.GATE) {
                // Layar utama menyusul di 1.5; sementara semua kembali ke Mulai.
                GateScreen(onReady = { navController.restartAt(Routes.START) })
            }
            composable(Routes.START) {
                StartScreen(
                    onCreate = { navController.navigate(Routes.CREATE_HOUSEHOLD) },
                    onJoin = { navController.navigate(Routes.JOIN_HOUSEHOLD) },
                )
            }
            composable(Routes.CREATE_HOUSEHOLD) {
                CreateHouseholdScreen(
                    onBack = { navController.popBackStack() },
                    onDone = { navController.restartAt(Routes.GATE) },
                )
            }
            composable(Routes.JOIN_HOUSEHOLD) {
                JoinHouseholdScreen(
                    onBack = { navController.popBackStack() },
                    onDone = { navController.restartAt(Routes.GATE) },
                )
            }
        }
    }

    // Login, logout, dan sesi berakhir semuanya lewat sini.
    LaunchedEffect(loggedIn) {
        val route = navController.currentDestination?.route ?: return@LaunchedEffect
        val atAuth = route == Routes.LOGIN || route == Routes.REGISTER
        if (!loggedIn && !atAuth) navController.restartAt(Routes.LOGIN)
        if (loggedIn && atAuth) navController.restartAt(Routes.GATE)
    }
}

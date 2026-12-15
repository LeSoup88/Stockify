package com.stockify.app.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import com.stockify.app.data.remote.ApiException
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.balance.BalanceDetailScreen
import com.stockify.app.ui.balance.BalanceScreen
import com.stockify.app.ui.balance.ReviewScreen
import com.stockify.app.ui.balance.SettlementFormScreen
import com.stockify.app.ui.household.HouseholdScreen
import com.stockify.app.ui.household.ManageHouseholdScreen
import com.stockify.app.ui.profile.AvatarScreen
import com.stockify.app.ui.profile.PasswordScreen
import com.stockify.app.ui.profile.ProfileScreen
import com.stockify.app.ui.purchase.PurchaseDetailScreen
import com.stockify.app.ui.purchase.PurchaseFormScreen
import com.stockify.app.ui.shopping.AddMenu
import com.stockify.app.ui.shopping.ShoppingScreen
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.stockify.app.StockifyApp
import com.stockify.app.data.local.Session
import com.stockify.app.ui.auth.LoginScreen
import com.stockify.app.ui.auth.RegisterScreen
import com.stockify.app.ui.start.CreateHouseholdScreen
import com.stockify.app.ui.start.JoinHouseholdScreen
import com.stockify.app.ui.start.StartScreen
import com.stockify.app.ui.stock.ItemFormScreen
import com.stockify.app.ui.stock.StockScreen

object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val GATE = "gate"
    const val START = "start"
    const val CREATE_HOUSEHOLD = "start/create"
    const val JOIN_HOUSEHOLD = "start/join"
    const val MANAGE_HOUSEHOLD = "household/manage"
    const val PROFILE = "profile"
    const val PASSWORD = "profile/password"
    const val AVATAR = "profile/avatar"
    const val ADD_ITEM = "stock/add"
    const val EDIT_ITEM = "stock/edit/{id}"
    const val NEW_PURCHASE = "purchase/new?entries={entries}"
    fun newPurchase(entryIds: List<String> = emptyList()) = "purchase/new?entries=${entryIds.joinToString(",")}"
    const val PURCHASE = "purchases/{id}"
    fun purchase(id: String) = "purchases/$id"
    const val BALANCE = "balances/{userId}"
    fun balance(userId: String) = "balances/$userId"
    const val PAY = "balances/{userId}/pay"
    fun pay(userId: String) = "balances/$userId/pay"
    const val RECEIVE = "balances/{userId}/receive"
    fun receive(userId: String) = "balances/$userId/receive"
    const val REVIEW = "settlements/{id}/review"
    fun review(id: String) = "settlements/$id/review"
    fun editItem(id: String) = "stock/edit/$id"
}

/** Pindah ke [route] dan membuang semua layar sebelumnya beserta ViewModel-nya. */
private fun NavHostController.restartAt(route: String) =
    navigate(route) { popUpTo(graph.id) { inclusive = true } }

/** Stok menjadi dasar: tombol kembali dari tab lain pulang ke sana, lalu keluar aplikasi. */
private fun NavHostController.openTab(tab: Tab) =
    navigate(tab.route) {
        popUpTo(Tab.STOCK.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

@Composable
fun AppNavigation() {
    val container = (LocalContext.current.applicationContext as StockifyApp).container
    val session by container.accountRepository.session
        .collectAsStateWithLifecycle<Session?>(initialValue = null)
    val current = session ?: return // DataStore belum terbaca, hanya sesaat.

    val navController = rememberNavController()
    val loggedIn = current.token != null
    val start = remember { if (loggedIn) Routes.GATE else Routes.LOGIN }

    val me by container.accountRepository.me.collectAsStateWithLifecycle()
    val route = navController.currentBackStackEntryAsState().value?.destination?.route
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = remember {
        { message -> scope.launch { snackbar.showSnackbar(message) } }
    }

    // Menu Tambah (N1), dan permintaannya agar C1 menaruh kursor di field tambah.
    var addMenuOpen by rememberSaveable { mutableStateOf(false) }
    var focusAddEntry by rememberSaveable { mutableStateOf(false) }

    // Pembelian baru saja dicatat, jadi centang di C1 dilepas.
    var purchaseSaved by rememberSaveable { mutableStateOf(false) }

    // Setelah proses dimatikan sistem, layar dipulihkan tanpa lewat Gate, jadi dimuat di sini.
    LaunchedEffect(loggedIn) {
        val restored = navController.currentDestination?.route != Routes.GATE
        if (loggedIn && restored && me == null) {
            try {
                container.accountRepository.refreshMe()
            } catch (e: ApiException) {
                // Layar yang butuh datanya memuat ulang sendiri dan menampilkan errornya.
            }
        }
    }

    // Tiap layar mengurus sendiri jaraknya dari bar sistem; Scaffold hanya untuk bar bawah.
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (Tab.entries.any { it.route == route }) {
                BottomBar(
                    current = route.orEmpty(),
                    solo = me?.activeHousehold?.showBalances != true,
                    onSelect = { tab -> navController.openTab(tab) },
                    onAdd = { addMenuOpen = true },
                )
            }
        },
    ) { padding ->
        CompositionLocalProvider(LocalShowMessage provides showMessage) {
            NavHost(
                navController,
                startDestination = start,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            ) {
                composable(Routes.LOGIN) {
                    LoginScreen(current.expired, onRegister = { navController.navigate(Routes.REGISTER) })
                }
                composable(Routes.REGISTER) { RegisterScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.GATE) {
                    GateScreen(onReady = { me ->
                        navController.restartAt(if (me.activeHousehold == null) Routes.START else Tab.STOCK.route)
                    })
                }
                composable(Tab.STOCK.route) {
                    StockScreen(
                        onProfile = { navController.navigate(Routes.PROFILE) },
                        onAdd = { navController.navigate(Routes.ADD_ITEM) },
                        onEdit = { id -> navController.navigate(Routes.editItem(id)) },
                    )
                }
                composable(Routes.ADD_ITEM) {
                    ItemFormScreen(itemId = null, onBack = { navController.popBackStack() })
                }
                composable(Routes.EDIT_ITEM) { entry ->
                    ItemFormScreen(entry.arguments?.getString("id"), onBack = { navController.popBackStack() })
                }
                composable(Tab.SHOPPING.route) {
                    ShoppingScreen(
                        focusAdd = focusAddEntry,
                        onFocused = { focusAddEntry = false },
                        purchaseSaved = purchaseSaved,
                        onPurchaseSeen = { purchaseSaved = false },
                        onPurchase = { navController.navigate(Routes.newPurchase(it)) },
                        onOpenPurchase = { navController.navigate(Routes.purchase(it)) },
                    )
                }
                composable(
                    Routes.NEW_PURCHASE,
                    arguments = listOf(navArgument("entries") { defaultValue = "" }),
                ) { entry ->
                    PurchaseFormScreen(
                        entry.arguments?.getString("entries").orEmpty().split(",").filter { it.isNotEmpty() },
                        onBack = { navController.popBackStack() },
                        onSaved = {
                            purchaseSaved = true
                            navController.popBackStack()
                        },
                    )
                }
                composable(Routes.PURCHASE) { entry ->
                    PurchaseDetailScreen(
                        entry.arguments?.getString("id").orEmpty(),
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Tab.BALANCE.route) {
                    BalanceScreen(
                        onOpen = { navController.navigate(Routes.balance(it)) },
                        onPay = { navController.navigate(Routes.pay(it)) },
                        onReview = { navController.navigate(Routes.review(it)) },
                        onPurchase = { navController.navigate(Routes.newPurchase()) },
                    )
                }
                composable(Routes.BALANCE) { entry ->
                    BalanceDetailScreen(
                        entry.arguments?.getString("userId").orEmpty(),
                        onBack = { navController.popBackStack() },
                        onOpenPurchase = { navController.navigate(Routes.purchase(it)) },
                        onPay = { navController.navigate(Routes.pay(it)) },
                        onReceive = { navController.navigate(Routes.receive(it)) },
                        onReview = { navController.navigate(Routes.review(it)) },
                    )
                }
                composable(Routes.PAY) { entry ->
                    SettlementFormScreen(
                        entry.arguments?.getString("userId").orEmpty(),
                        receiving = false,
                        onBack = { navController.popBackStack() },
                        onDone = { navController.popBackStack() },
                        onReview = { navController.navigate(Routes.review(it)) },
                    )
                }
                composable(Routes.RECEIVE) { entry ->
                    SettlementFormScreen(
                        entry.arguments?.getString("userId").orEmpty(),
                        receiving = true,
                        onBack = { navController.popBackStack() },
                        onDone = { navController.popBackStack() },
                        onReview = { navController.navigate(Routes.review(it)) },
                    )
                }
                composable(Routes.REVIEW) { entry ->
                    ReviewScreen(
                        entry.arguments?.getString("id").orEmpty(),
                        onBack = { navController.popBackStack() },
                        onDone = { navController.popBackStack() },
                    )
                }
                composable(Tab.HOUSEHOLD.route) {
                    HouseholdScreen(
                        onLeft = { navController.restartAt(Routes.GATE) },
                        onProfile = { navController.navigate(Routes.PROFILE) },
                        onManage = { navController.navigate(Routes.MANAGE_HOUSEHOLD) },
                    )
                }
                composable(Routes.MANAGE_HOUSEHOLD) {
                    ManageHouseholdScreen(
                        onBack = { navController.popBackStack() },
                        onDeleted = { navController.restartAt(Routes.GATE) },
                    )
                }
                composable(Routes.PROFILE) {
                    ProfileScreen(
                        onBack = { navController.popBackStack() },
                        onPassword = { navController.navigate(Routes.PASSWORD) },
                        onAvatar = { navController.navigate(Routes.AVATAR) },
                    )
                }
                composable(Routes.AVATAR) {
                    AvatarScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.PASSWORD) {
                    PasswordScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.START) {
                    StartScreen(
                        onCreate = { navController.navigate(Routes.CREATE_HOUSEHOLD) },
                        onJoin = { navController.navigate(Routes.JOIN_HOUSEHOLD) },
                        onProfile = { navController.navigate(Routes.PROFILE) },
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
    }

    if (addMenuOpen) {
        AddMenu(
            onDismiss = { addMenuOpen = false },
            onAddItem = {
                addMenuOpen = false
                navController.navigate(Routes.ADD_ITEM)
            },
            onAddEntry = {
                addMenuOpen = false
                focusAddEntry = true
                navController.openTab(Tab.SHOPPING)
            },
            onPurchase = {
                addMenuOpen = false
                navController.navigate(Routes.newPurchase())
            },
        )
    }

    // Dikeluarkan atau household dihapus, dari layar mana pun. Penjelasannya ada di layar Mulai.
    LaunchedEffect(Unit) {
        container.accountRepository.closed.collect { id ->
            if (container.accountRepository.closeHousehold(id)) navController.restartAt(Routes.GATE)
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

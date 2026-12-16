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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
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
    fun editItem(id: String) = "stock/edit/$id"

    // Layar saldo dan struk juga dipakai untuk household lama (N2). `old` null = household aktif.
    private const val OLD = "?old={old}"
    private fun old(household: String?) = household?.let { "?old=$it" }.orEmpty()
    const val OLD_BALANCE = "old-balance/{old}"
    fun oldBalance(household: String) = "old-balance/$household"
    const val PURCHASE = "purchases/{id}$OLD"
    fun purchase(id: String, old: String? = null) = "purchases/$id${old(old)}"
    const val BALANCE = "balances/{userId}$OLD"
    fun balance(userId: String, old: String?) = "balances/$userId${old(old)}"
    const val PAY = "balances/{userId}/pay$OLD"
    fun pay(userId: String, old: String?) = "balances/$userId/pay${old(old)}"
    const val RECEIVE = "balances/{userId}/receive$OLD"
    fun receive(userId: String, old: String?) = "balances/$userId/receive${old(old)}"
    const val REVIEW = "settlements/{id}/review$OLD"
    fun review(id: String, old: String?) = "settlements/$id/review${old(old)}"
}

private val oldArgument = listOf(
    navArgument("old") {
        nullable = true
        defaultValue = null
    },
)
private val NavBackStackEntry.old get() = arguments?.getString("old")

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
fun AppNavigation(onReady: () -> Unit) {
    val container = (LocalContext.current.applicationContext as StockifyApp).container
    val session by container.accountRepository.session
        .collectAsStateWithLifecycle<Session?>(initialValue = null)
    val current = session ?: return // DataStore belum terbaca, hanya sesaat.
    SideEffect(onReady)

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
                composable(Routes.PURCHASE, oldArgument) { entry ->
                    PurchaseDetailScreen(
                        entry.arguments?.getString("id").orEmpty(),
                        entry.old,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Tab.BALANCE.route) {
                    BalanceScreen(
                        onOpenOld = { navController.navigate(Routes.oldBalance(it)) },
                        onOpen = { navController.navigate(Routes.balance(it, null)) },
                        onPay = { navController.navigate(Routes.pay(it, null)) },
                        onReview = { navController.navigate(Routes.review(it, null)) },
                        onPurchase = { navController.navigate(Routes.newPurchase()) },
                    )
                }
                composable(Routes.OLD_BALANCE) { entry ->
                    BalanceScreen(
                        entry.old,
                        onBack = { navController.popBackStack() },
                        onOpenOld = {},
                        onOpen = { navController.navigate(Routes.balance(it, entry.old)) },
                        onPay = { navController.navigate(Routes.pay(it, entry.old)) },
                        onReview = { navController.navigate(Routes.review(it, entry.old)) },
                        onPurchase = {},
                    )
                }
                composable(Routes.BALANCE, oldArgument) { entry ->
                    BalanceDetailScreen(
                        entry.arguments?.getString("userId").orEmpty(),
                        entry.old,
                        onBack = { navController.popBackStack() },
                        onOpenPurchase = { navController.navigate(Routes.purchase(it, entry.old)) },
                        onPay = { navController.navigate(Routes.pay(it, entry.old)) },
                        onReceive = { navController.navigate(Routes.receive(it, entry.old)) },
                        onReview = { navController.navigate(Routes.review(it, entry.old)) },
                    )
                }
                composable(Routes.PAY, oldArgument) { entry ->
                    SettlementFormScreen(
                        entry.arguments?.getString("userId").orEmpty(),
                        entry.old,
                        receiving = false,
                        onBack = { navController.popBackStack() },
                        onDone = { navController.popBackStack() },
                        onReview = { navController.navigate(Routes.review(it, entry.old)) },
                    )
                }
                composable(Routes.RECEIVE, oldArgument) { entry ->
                    SettlementFormScreen(
                        entry.arguments?.getString("userId").orEmpty(),
                        entry.old,
                        receiving = true,
                        onBack = { navController.popBackStack() },
                        onDone = { navController.popBackStack() },
                        onReview = { navController.navigate(Routes.review(it, entry.old)) },
                    )
                }
                composable(Routes.REVIEW, oldArgument) { entry ->
                    ReviewScreen(
                        entry.arguments?.getString("id").orEmpty(),
                        entry.old,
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
                        onOpenOld = { navController.navigate(Routes.oldBalance(it)) },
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

    // Dikeluarkan, household dihapus, atau saldo household lama selesai, dari layar mana pun.
    LaunchedEffect(Unit) {
        container.accountRepository.closed.collect { id ->
            if (container.accountRepository.closeHousehold(id)) navController.restartAt(Routes.GATE)
            else if (navController.popBackStack(Routes.OLD_BALANCE, inclusive = true)) {
                showMessage("Saldomu di household lama sudah selesai")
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

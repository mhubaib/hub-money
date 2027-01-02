package com.hubmoney.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.hubmoney.app.core.di.appModule
import com.hubmoney.app.core.navigation.Route
import com.hubmoney.app.core.notifications.loadBudgetAlertsEnabled
import com.hubmoney.app.core.notifications.saveBudgetAlertsEnabled
import com.hubmoney.app.core.security.BiometricLockGuard
import com.hubmoney.app.core.security.loadBiometricLockEnabled
import com.hubmoney.app.core.security.loadScreenProtectionEnabled
import com.hubmoney.app.core.security.saveBiometricLockEnabled
import com.hubmoney.app.core.security.saveScreenProtectionEnabled
import com.hubmoney.app.core.security.shouldMarkPendingRelockOnStop
import com.hubmoney.app.core.security.shouldRelockAfterSuppressedStop
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.theme.ThemeMode
import com.hubmoney.app.core.theme.loadSavedThemeMode
import com.hubmoney.app.core.theme.saveThemeMode
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.TransactionType
import com.hubmoney.app.core.ui.LoadingScreen
import com.hubmoney.app.presentation.accounts.AccountsScreen
import com.hubmoney.app.presentation.accounts.AccountsViewModel
import com.hubmoney.app.presentation.assets.AssetGrowthScreen
import com.hubmoney.app.presentation.assets.AssetGrowthViewModel
import com.hubmoney.app.presentation.auth.AuthEvent
import com.hubmoney.app.presentation.auth.AuthViewModel
import com.hubmoney.app.presentation.auth.BiometricLockScreen
import com.hubmoney.app.presentation.auth.FirebaseSetupRequiredScreen
import com.hubmoney.app.presentation.auth.LoginScreen
import com.hubmoney.app.presentation.auth.RegisterScreen
import com.hubmoney.app.presentation.bookmarks.BookmarksScreen
import com.hubmoney.app.presentation.bookmarks.BookmarksViewModel
import com.hubmoney.app.presentation.budgets.BudgetsScreen
import com.hubmoney.app.presentation.budgets.BudgetsViewModel
import com.hubmoney.app.presentation.calendar.CalendarScreen
import com.hubmoney.app.presentation.calendar.CalendarViewModel
import com.hubmoney.app.presentation.categories.CategoriesScreen
import com.hubmoney.app.presentation.categories.CategoriesViewModel
import com.hubmoney.app.presentation.dashboard.DashboardScreen
import com.hubmoney.app.presentation.dashboard.DashboardViewModel
import com.hubmoney.app.presentation.settings.DeleteDataScreen
import com.hubmoney.app.presentation.settings.ExportImportScreen
import com.hubmoney.app.presentation.settings.SettingsScreen
import com.hubmoney.app.presentation.settings.SettingsViewModel
import com.hubmoney.app.presentation.statistics.CategoryStatisticsDetailScreen
import com.hubmoney.app.presentation.statistics.StatisticsScreen
import com.hubmoney.app.presentation.statistics.StatisticsViewModel
import com.hubmoney.app.presentation.transactions.TransactionFormScreen
import com.hubmoney.app.presentation.transactions.TransactionListScreen
import com.hubmoney.app.presentation.transactions.TransactionSearchScreen
import com.hubmoney.app.presentation.transactions.TransactionsViewModel
import org.koin.compose.KoinApplication
import org.koin.compose.viewmodel.koinViewModel

private data class BottomNavTab(
    val route: Route,
    val label: String,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomNavTab(Route.Dashboard, "Beranda", Icons.Rounded.Dashboard),
    BottomNavTab(Route.Transactions, "Transaksi", Icons.AutoMirrored.Rounded.ReceiptLong),
    BottomNavTab(Route.Accounts, "Akun", Icons.Rounded.AccountBalanceWallet),
    BottomNavTab(Route.Categories, "Kategori", Icons.Rounded.Category),
    BottomNavTab(Route.Settings, "Menu", Icons.Rounded.Settings)
)

@Composable
fun App(
    firebaseConfigured: Boolean = true,
    onDarkThemeChanged: (Boolean) -> Unit = {},
    onScreenProtectionChanged: (Boolean) -> Unit = {}
) {
    var themeMode by remember { mutableStateOf(loadSavedThemeMode()) }
    var biometricLockEnabled by remember { mutableStateOf(loadBiometricLockEnabled()) }
    var screenProtectionEnabled by remember { mutableStateOf(loadScreenProtectionEnabled()) }
    var isLockOverlayVisible by remember { mutableStateOf(false) }
    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    LaunchedEffect(useDarkTheme, isLockOverlayVisible) {
        onDarkThemeChanged(useDarkTheme || isLockOverlayVisible)
    }

    LaunchedEffect(screenProtectionEnabled) {
        onScreenProtectionChanged(screenProtectionEnabled)
    }

    HubMoneyTheme(darkTheme = useDarkTheme) {
        if (!firebaseConfigured) {
            FirebaseSetupRequiredScreen()
            return@HubMoneyTheme
        }

        KoinApplication(application = { modules(appModule) }) {
            HubMoneyRoot(
                themeMode = themeMode,
                onThemeModeChange = { newMode ->
                    themeMode = newMode
                    saveThemeMode(newMode)
                },
                biometricLockEnabled = biometricLockEnabled,
                onBiometricLockChanged = { enabled ->
                    biometricLockEnabled = enabled
                    saveBiometricLockEnabled(enabled)
                    if (enabled && !screenProtectionEnabled) {
                        screenProtectionEnabled = true
                        saveScreenProtectionEnabled(true)
                    }
                },
                screenProtectionEnabled = screenProtectionEnabled,
                onScreenProtectionChanged = { enabled ->
                    screenProtectionEnabled = enabled
                    saveScreenProtectionEnabled(enabled)
                },
                onLockOverlayVisibleChanged = { isLockOverlayVisible = it }
            )
        }
    }
}

@Composable
private fun HubMoneyRoot(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    biometricLockEnabled: Boolean,
    onBiometricLockChanged: (Boolean) -> Unit,
    screenProtectionEnabled: Boolean,
    onScreenProtectionChanged: (Boolean) -> Unit,
    onLockOverlayVisibleChanged: (Boolean) -> Unit
) {
    val authViewModel: AuthViewModel = koinViewModel()
    val authState by authViewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    var isAppUnlocked by remember { mutableStateOf(!biometricLockEnabled) }
    var pendingRelock by remember { mutableStateOf(false) }
    var suppressedStopAtEpochMs by remember { mutableStateOf<Long?>(null) }
    var sawLoggedOutState by remember { mutableStateOf(false) }

    val isLoggedIn = authState.currentUser != null
    val showLockOverlay = !authState.isCheckingSession && isLoggedIn && biometricLockEnabled && !isAppUnlocked

    LaunchedEffect(showLockOverlay) {
        onLockOverlayVisibleChanged(showLockOverlay)
    }

    LaunchedEffect(authState.isCheckingSession, isLoggedIn) {
        if (!authState.isCheckingSession && !isLoggedIn) {
            sawLoggedOutState = true
            pendingRelock = false
            suppressedStopAtEpochMs = null
        } else if (!authState.isCheckingSession && isLoggedIn && sawLoggedOutState) {
            // Fresh sign-in: avoid an immediate redundant biometric prompt.
            sawLoggedOutState = false
            isAppUnlocked = true
            pendingRelock = false
            suppressedStopAtEpochMs = null
        }
    }

    DisposableEffect(lifecycleOwner, biometricLockEnabled, isLoggedIn) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    val wasSuppressed = BiometricLockGuard.consumeSuppressOnStop()
                    if (
                        shouldMarkPendingRelockOnStop(
                            biometricEnabled = biometricLockEnabled,
                            isLoggedIn = isLoggedIn,
                            isUnlocked = isAppUnlocked,
                            isPromptInProgress = BiometricLockGuard.isPromptInProgress,
                            wasSuppressed = wasSuppressed
                        )
                    ) {
                        pendingRelock = true
                        suppressedStopAtEpochMs = null
                    } else if (wasSuppressed && biometricLockEnabled && isLoggedIn && isAppUnlocked) {
                        suppressedStopAtEpochMs = currentEpochMs()
                    }
                }
                Lifecycle.Event.ON_START -> {
                    val shouldRelockForGrace = shouldRelockAfterSuppressedStop(
                        biometricEnabled = biometricLockEnabled,
                        isLoggedIn = isLoggedIn,
                        suppressedAtEpochMs = suppressedStopAtEpochMs,
                        nowEpochMs = currentEpochMs()
                    )
                    suppressedStopAtEpochMs = null
                    if (pendingRelock || shouldRelockForGrace) {
                        pendingRelock = false
                        if (biometricLockEnabled && isLoggedIn) {
                            isAppUnlocked = false
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (authState.isCheckingSession) {
        LoadingScreen("Memeriksa sesi...")
        return
    }

    if (!isLoggedIn) {
        val authNavController = rememberNavController()
        NavHost(navController = authNavController, startDestination = Route.Login) {
            composable<Route.Login> {
                LoginScreen(
                    uiState = authState,
                    onLogin = authViewModel::loginWithEmail,
                    onGoogleTokens = authViewModel::onGoogleSignInResult,
                    onForgotPassword = authViewModel::sendPasswordReset,
                    onNavigateToRegister = {
                        authViewModel.clearFeedback()
                        authNavController.navigate(Route.Register)
                    },
                    onClearFeedback = authViewModel::clearFeedback
                )
            }
            composable<Route.Register> {
                RegisterScreen(
                    uiState = authState,
                    onRegister = authViewModel::registerWithEmail,
                    onNavigateToLogin = {
                        authViewModel.clearFeedback()
                        authNavController.popBackStack()
                    },
                    onClearFeedback = authViewModel::clearFeedback
                )
            }
        }
    } else {
        Box {
            MainShell(
                authViewModel = authViewModel,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                biometricLockEnabled = biometricLockEnabled,
                onBiometricLockChanged = { enabled ->
                    onBiometricLockChanged(enabled)
                    isAppUnlocked = true
                    pendingRelock = false
                },
                screenProtectionEnabled = screenProtectionEnabled,
                onScreenProtectionChanged = onScreenProtectionChanged
            )
            if (showLockOverlay) {
                BiometricLockScreen(
                    onUnlocked = {
                        isAppUnlocked = true
                        pendingRelock = false
                    },
                    onSignOut = {
                        BiometricLockGuard.reset()
                        pendingRelock = false
                        authViewModel.signOut()
                    }
                )
            }
        }
    }
}

@Composable
private fun MainShell(
    authViewModel: AuthViewModel,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    biometricLockEnabled: Boolean,
    onBiometricLockChanged: (Boolean) -> Unit,
    screenProtectionEnabled: Boolean,
    onScreenProtectionChanged: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val dashboardViewModel: DashboardViewModel = koinViewModel()
    val transactionsViewModel: TransactionsViewModel = koinViewModel()
    val accountsViewModel: AccountsViewModel = koinViewModel()
    val categoriesViewModel: CategoriesViewModel = koinViewModel()
    val bookmarksViewModel: BookmarksViewModel = koinViewModel()
    val budgetsViewModel: BudgetsViewModel = koinViewModel()
    val statisticsViewModel: StatisticsViewModel = koinViewModel()
    val assetGrowthViewModel: AssetGrowthViewModel = koinViewModel()
    val calendarViewModel: CalendarViewModel = koinViewModel()
    val settingsViewModel: SettingsViewModel = koinViewModel()
    var hideBalance by rememberSaveable { mutableStateOf(false) }
    var budgetAlertsEnabled by remember { mutableStateOf(loadBudgetAlertsEnabled()) }

    LaunchedEffect(authViewModel) {
        authViewModel.events.collect { event ->
            if (event is AuthEvent.SignedOut) {
                navController.popBackStack(Route.Dashboard, inclusive = false)
            }
        }
    }

    val showBottomBar = bottomTabs.any { tab ->
        currentDestination?.hasRoute(tab.route::class) == true
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = HubMoneyTheme.semantic.borderSubtle
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = Route.Dashboard
            ) {
                composable<Route.Dashboard> {
                    val state by dashboardViewModel.uiState.collectAsState()
                    DashboardScreen(
                        uiState = state,
                        onAddTransaction = { navController.navigate(Route.TransactionForm(null)) },
                        onQuickTransfer = {
                            navController.navigate(
                                Route.TransactionForm(
                                    transactionId = null,
                                    initialType = TransactionType.TRANSFER.name
                                )
                            )
                        },
                        onOpenTransactions = {
                            navController.navigate(Route.Transactions) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenAccounts = {
                            navController.navigate(Route.Accounts) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenSettings = {
                            navController.navigate(Route.Settings) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onEditTransaction = { id -> navController.navigate(Route.TransactionForm(id)) },
                        hideBalance = hideBalance,
                        onToggleHideBalance = { hideBalance = !hideBalance },
                        onOpenBudgets = { navController.navigate(Route.Budgets) },
                        onOpenStatistics = { navController.navigate(Route.Statistics) },
                        onOpenAssetGrowth = { navController.navigate(Route.AssetGrowth(null)) },
                        onOpenBookmarks = { navController.navigate(Route.Bookmarks) },
                        onOpenCalendar = { navController.navigate(Route.Calendar) }
                    )
                }

                composable<Route.Calendar> {
                    val state by calendarViewModel.uiState.collectAsState()
                    CalendarScreen(
                        uiState = state,
                        onBack = { navController.popBackStack() },
                        onPreviousMonth = calendarViewModel::previousMonth,
                        onNextMonth = calendarViewModel::nextMonth,
                        onSelectDate = calendarViewModel::selectDate,
                        onJumpToToday = calendarViewModel::jumpToToday,
                        onAddTransactionOnDate = { dateEpochMs ->
                            navController.navigate(
                                Route.TransactionForm(
                                    transactionId = null,
                                    initialDateEpochMs = dateEpochMs
                                )
                            )
                        },
                        onEditTransaction = { id -> navController.navigate(Route.TransactionForm(id)) }
                    )
                }

                composable<Route.AssetGrowth> { entry ->
                    val route = entry.toRoute<Route.AssetGrowth>()
                    LaunchedEffect(route.initialAccountId) {
                        if (route.initialAccountId != null) {
                            assetGrowthViewModel.selectAccount(route.initialAccountId)
                        }
                    }
                    val state by assetGrowthViewModel.uiState.collectAsState()
                    AssetGrowthScreen(
                        uiState = state,
                        hideBalance = hideBalance,
                        onToggleHideBalance = { hideBalance = !hideBalance },
                        onBack = { navController.popBackStack() },
                        onSelectRange = assetGrowthViewModel::selectRange,
                        onSelectAccount = assetGrowthViewModel::selectAccount
                    )
                }

                composable<Route.Statistics> {
                    val state by statisticsViewModel.uiState.collectAsState()
                    StatisticsScreen(
                        uiState = state,
                        onBack = { navController.popBackStack() },
                        onSelectType = statisticsViewModel::selectType,
                        onSelectAccount = statisticsViewModel::selectAccount,
                        onPreviousMonth = statisticsViewModel::previousMonth,
                        onNextMonth = statisticsViewModel::nextMonth,
                        onOpenCategoryDetail = { catId, type, year, month, accountId ->
                            navController.navigate(
                                Route.CategoryStatisticsDetail(
                                    categoryId = catId,
                                    type = type.name,
                                    year = year,
                                    month = month,
                                    accountId = accountId
                                )
                            )
                        }
                    )
                }

                composable<Route.CategoryStatisticsDetail> { entry ->
                    val route = entry.toRoute<Route.CategoryStatisticsDetail>()
                    val state by statisticsViewModel.uiState.collectAsState()
                    val catType = CategoryType.entries.firstOrNull { it.name == route.type } ?: CategoryType.EXPENSE
                    val detail = statisticsViewModel.computeCategoryDetail(
                        categoryId = route.categoryId,
                        type = catType,
                        year = route.year,
                        month = route.month,
                        accountId = route.accountId
                    )
                    // Depend on state.transactions so editing a transaction refreshes detail immediately
                    CategoryStatisticsDetailScreen(
                        detail = detail,
                        accounts = state.accounts,
                        categories = state.categories,
                        subcategories = state.subcategories,
                        onBack = { navController.popBackStack() },
                        onEditTransaction = { id -> navController.navigate(Route.TransactionForm(id)) }
                    )
                }

                composable<Route.Budgets> {
                    val state by budgetsViewModel.uiState.collectAsState()
                    BudgetsScreen(
                        uiState = state,
                        messages = budgetsViewModel.messages,
                        onBack = { navController.popBackStack() },
                        onPreviousMonth = budgetsViewModel::previousMonth,
                        onNextMonth = budgetsViewModel::nextMonth,
                        onSaveBudget = budgetsViewModel::saveBudget,
                        onDeleteBudget = budgetsViewModel::deleteBudget
                    )
                }

                composable<Route.Bookmarks> {
                    val state by bookmarksViewModel.uiState.collectAsState()
                    BookmarksScreen(
                        uiState = state,
                        messages = bookmarksViewModel.messages,
                        onBack = { navController.popBackStack() },
                        onSelectType = bookmarksViewModel::selectType,
                        onUseBookmark = { bm ->
                            bookmarksViewModel.markUsed(bm.id)
                            navController.navigate(
                                Route.TransactionForm(
                                    transactionId = null,
                                    bookmarkId = bm.id
                                )
                            )
                        },
                        onSaveBookmark = bookmarksViewModel::saveBookmark,
                        onDeleteBookmark = bookmarksViewModel::deleteBookmark
                    )
                }

                composable<Route.Transactions> {
                    val state by transactionsViewModel.uiState.collectAsState()
                    LaunchedEffect(Unit) {
                        transactionsViewModel.clearSearch()
                    }
                    TransactionListScreen(
                        uiState = state,
                        messages = transactionsViewModel.messages,
                        onPreviousMonth = transactionsViewModel::previousMonth,
                        onNextMonth = transactionsViewModel::nextMonth,
                        onOpenSearch = { navController.navigate(Route.TransactionSearch) },
                        onUpdateFilter = transactionsViewModel::updateFilter,
                        onClearFilter = transactionsViewModel::clearFilter,
                        onAddTransaction = { navController.navigate(Route.TransactionForm(null)) },
                        onEditTransaction = { id -> navController.navigate(Route.TransactionForm(id)) }
                    )
                }

                composable<Route.TransactionSearch> {
                    val state by transactionsViewModel.uiState.collectAsState()
                    TransactionSearchScreen(
                        uiState = state,
                        onBack = {
                            transactionsViewModel.clearSearch()
                            navController.popBackStack()
                        },
                        onSearchChange = transactionsViewModel::updateSearchQuery,
                        onEditTransaction = { id -> navController.navigate(Route.TransactionForm(id)) }
                    )
                }

                composable<Route.TransactionForm> { entry ->
                    val route = entry.toRoute<Route.TransactionForm>()
                    val state by transactionsViewModel.uiState.collectAsState()
                    val bookmarkState by bookmarksViewModel.uiState.collectAsState()
                    val existing = transactionsViewModel.findTransaction(route.transactionId)
                    val initialBookmark = if (route.transactionId == null) {
                        bookmarksViewModel.findBookmark(route.bookmarkId)
                    } else {
                        null
                    }
                    val initialType = route.initialType?.let { name ->
                        TransactionType.entries.firstOrNull { it.name == name }
                    }
                    TransactionFormScreen(
                        existing = existing,
                        uiState = state,
                        messages = transactionsViewModel.messages,
                        onBack = { navController.popBackStack() },
                        onSave = { prev, type, amount, fee, accId, toAccId, catId, subId, note, occurredAt ->
                            transactionsViewModel.saveTransaction(
                                previous = prev,
                                type = type,
                                amountMinor = amount,
                                feeMinor = fee,
                                accountId = accId,
                                toAccountId = toAccId,
                                categoryId = catId,
                                subcategoryId = subId,
                                note = note,
                                occurredAtEpochMs = occurredAt,
                                onSaved = { navController.popBackStack() }
                            )
                        },
                        onDelete = { tx ->
                            transactionsViewModel.deleteTransaction(tx) { navController.popBackStack() }
                        },
                        initialType = initialType,
                        initialBookmark = initialBookmark,
                        bookmarks = bookmarkState.bookmarks,
                        onSaveBookmark = { title, type, amount, fee, accId, toAccId, catId, subId, note ->
                            bookmarksViewModel.saveBookmark(
                                existing = null,
                                title = title,
                                type = type,
                                amountMinor = amount,
                                feeMinor = fee,
                                accountId = accId,
                                toAccountId = toAccId,
                                categoryId = catId,
                                subcategoryId = subId,
                                note = note
                            )
                        },
                        onBookmarkUsed = bookmarksViewModel::markUsed,
                        bookmarkMessages = bookmarksViewModel.messages,
                        initialDateEpochMs = route.initialDateEpochMs
                    )
                }

                composable<Route.Accounts> {
                    val state by accountsViewModel.uiState.collectAsState()
                    AccountsScreen(
                        uiState = state,
                        messages = accountsViewModel.messages,
                        onToggleShowInactive = accountsViewModel::toggleShowInactive,
                        onSaveAccount = accountsViewModel::saveAccount,
                        onToggleAccountActive = accountsViewModel::toggleAccountActive,
                        onDeleteAccount = accountsViewModel::deleteAccount,
                        hideBalance = hideBalance,
                        onToggleHideBalance = { hideBalance = !hideBalance },
                        onOpenAssetGrowth = { navController.navigate(Route.AssetGrowth(null)) }
                    )
                }

                composable<Route.Categories> {
                    val state by categoriesViewModel.uiState.collectAsState()
                    CategoriesScreen(
                        uiState = state,
                        messages = categoriesViewModel.messages,
                        onSelectType = categoriesViewModel::selectType,
                        onToggleExpand = categoriesViewModel::toggleExpand,
                        onSaveCategory = categoriesViewModel::saveCategory,
                        onToggleCategoryActive = categoriesViewModel::toggleCategoryActive,
                        onDeleteCategory = categoriesViewModel::deleteCategory,
                        onSaveSubcategory = categoriesViewModel::saveSubcategory,
                        onToggleSubcategoryActive = categoriesViewModel::toggleSubcategoryActive,
                        onDeleteSubcategory = categoriesViewModel::deleteSubcategory
                    )
                }

                composable<Route.Settings> {
                    val state by settingsViewModel.uiState.collectAsState()
                    SettingsScreen(
                        uiState = state,
                        messages = settingsViewModel.messages,
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange,
                        biometricLockEnabled = biometricLockEnabled,
                        onBiometricLockChanged = onBiometricLockChanged,
                        screenProtectionEnabled = screenProtectionEnabled,
                        onScreenProtectionChanged = onScreenProtectionChanged,
                        onOpenCategories = {
                            navController.navigate(Route.Categories) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenExportImport = { navController.navigate(Route.ExportImport) },
                        onOpenDeleteData = { navController.navigate(Route.DeleteData) },
                        onRecalculateBalances = settingsViewModel::recalculateAllBalances,
                        onSyncFcmToken = settingsViewModel::syncFcmToken,
                        onUpdateDailyReminder = settingsViewModel::updateDailyReminder,
                        budgetAlertsEnabled = budgetAlertsEnabled,
                        onBudgetAlertsChanged = { enabled ->
                            budgetAlertsEnabled = enabled
                            saveBudgetAlertsEnabled(enabled)
                        },
                        onSignOut = authViewModel::signOut
                    )
                }

                composable<Route.DeleteData> {
                    val state by settingsViewModel.uiState.collectAsState()
                    DeleteDataScreen(
                        uiState = state,
                        messages = settingsViewModel.messages,
                        onBack = { navController.popBackStack() },
                        onOpenExportImport = { navController.navigate(Route.ExportImport) },
                        onClearAllTransactions = settingsViewModel::clearAllTransactions,
                        onClearAllData = settingsViewModel::clearAllData,
                        onDeleteAccount = { password, googleIdToken, googleAccessToken ->
                            settingsViewModel.deleteAccount(
                                password = password,
                                googleIdToken = googleIdToken,
                                googleAccessToken = googleAccessToken
                            )
                        }
                    )
                }

                composable<Route.ExportImport> {
                    val state by settingsViewModel.uiState.collectAsState()
                    ExportImportScreen(
                        uiState = state,
                        messages = settingsViewModel.messages,
                        onBack = { navController.popBackStack() },
                        onPrepareJsonExport = settingsViewModel::prepareJsonExport,
                        onPrepareCsvExport = settingsViewModel::prepareCsvExport,
                        onJsonFilePicked = settingsViewModel::onJsonFilePicked,
                        onCsvFilePicked = settingsViewModel::onCsvFilePicked,
                        onDismissPreview = settingsViewModel::dismissImportPreview,
                        onConfirmImport = settingsViewModel::confirmImport
                    )
                }
            }
        }
    }
}

package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.model.UiState
import com.example.data.model.UserSettings
import com.example.data.repository.FirestoreBusinessRepository
import com.example.ui.auth.signOut
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.SalesExpensesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionHistoryScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.MintTeal
import com.example.ui.theme.NavyBase
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.VyapaarViewModel
import com.example.voice.VoiceEngine
import com.google.firebase.firestore.FirebaseFirestore

object VyapaarRoutes {
    const val DASHBOARD = "dashboard"
    const val VOICE = "voice"
    const val SALES_EXPENSES = "sales_expenses"
    const val INVENTORY = "inventory"
    const val CUSTOMERS = "customers"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val primaryBottomNavItems = listOf(
    NavDestinationItem(VyapaarRoutes.DASHBOARD, "Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavDestinationItem(VyapaarRoutes.SALES_EXPENSES, "Ledger", Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    NavDestinationItem(VyapaarRoutes.VOICE, "Voice", Icons.Rounded.Mic, Icons.Outlined.Mic),
    NavDestinationItem(VyapaarRoutes.INVENTORY, "Stock", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    NavDestinationItem(VyapaarRoutes.CUSTOMERS, "Credit", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet)
)

private val allRailNavItems = listOf(
    NavDestinationItem(VyapaarRoutes.DASHBOARD, "Dashboard", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavDestinationItem(VyapaarRoutes.VOICE, "Voice", Icons.Rounded.Mic, Icons.Outlined.Mic),
    NavDestinationItem(VyapaarRoutes.SALES_EXPENSES, "Sales & Exp", Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    NavDestinationItem(VyapaarRoutes.INVENTORY, "Inventory", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    NavDestinationItem(VyapaarRoutes.CUSTOMERS, "Credit", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    NavDestinationItem(VyapaarRoutes.HISTORY, "History", Icons.Rounded.History, Icons.Outlined.History),
    NavDestinationItem(VyapaarRoutes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VyapaarApp(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val voiceEngine = remember(context) { VoiceEngine(context) }

    DisposableEffect(voiceEngine) {
        onDispose { voiceEngine.release() }
    }

    val viewModel: VyapaarViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                VyapaarViewModel(
                    repository = FirestoreBusinessRepository(db),
                    currentUserId = currentUserId,
                    onSpeak = { message, lang, enabled ->
                        voiceEngine.speak(message, lang, enabled)
                    }
                )
            }
        }
    )

    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val customersState by viewModel.customersState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val voiceUiState by viewModel.voiceState.collectAsStateWithLifecycle()
    val voiceEngineState by voiceEngine.state.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: VyapaarRoutes.DASHBOARD

    val navigateTo: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val pageTitle = when (currentRoute) {
        VyapaarRoutes.DASHBOARD -> "VyapaarVoice"
        VyapaarRoutes.VOICE -> "Voice Assistant"
        VyapaarRoutes.SALES_EXPENSES -> "Sales & Expenses"
        VyapaarRoutes.INVENTORY -> "Inventory Stock"
        VyapaarRoutes.CUSTOMERS -> "Customer Credit"
        VyapaarRoutes.HISTORY -> "Transaction History"
        VyapaarRoutes.SETTINGS -> "Settings"
        else -> "VyapaarVoice"
    }

    val shopName = (settingsState as? UiState.Success)?.data?.shopName ?: "Bharat Kirana Store"
    val hasSampleData = ((transactionsState as? UiState.Success)?.data?.any { it.sampleData } == true) ||
        ((productsState as? UiState.Success)?.data?.any { it.sampleData } == true) ||
        ((customersState as? UiState.Success)?.data?.any { it.sampleData } == true)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NavyVoid, NavyBase, Color(0xFF10132E))))
    ) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = pageTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = NavySurface.copy(alpha = 0.92f),
                        titleContentColor = TextPrimary
                    ),
                    actions = {
                        if (!useRail) {
                            IconButton(
                                onClick = { navigateTo(VyapaarRoutes.HISTORY) },
                                modifier = Modifier.testTag("nav_history_button")
                            ) {
                                Icon(
                                    imageVector = if (currentRoute == VyapaarRoutes.HISTORY) Icons.Rounded.History else Icons.Outlined.History,
                                    contentDescription = "Transaction History",
                                    tint = if (currentRoute == VyapaarRoutes.HISTORY) CyanGlow else TextSecondary
                                )
                            }
                            IconButton(
                                onClick = { navigateTo(VyapaarRoutes.SETTINGS) },
                                modifier = Modifier.testTag("nav_settings_button")
                            ) {
                                Icon(
                                    imageVector = if (currentRoute == VyapaarRoutes.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                    contentDescription = "Settings",
                                    tint = if (currentRoute == VyapaarRoutes.SETTINGS) CyanGlow else TextSecondary
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = NavySurface,
                        contentColor = TextPrimary
                    ) {
                        primaryBottomNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            val isVoice = item.route == VyapaarRoutes.VOICE
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    if (isVoice) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (selected) CyanGlow else DeepViolet
                                                ),
                                            contentAlignment = androidx.compose.ui.Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label,
                                                tint = if (selected) NavyVoid else TextPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CyanGlow,
                                    selectedTextColor = CyanGlow,
                                    indicatorColor = NavyElevated,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("bottom_nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = NavySurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        allRailNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CyanGlow,
                                    selectedTextColor = CyanGlow,
                                    indicatorColor = NavyElevated,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = VyapaarRoutes.DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(VyapaarRoutes.DASHBOARD) {
                        DashboardScreen(
                            shopName = shopName,
                            metrics = metrics,
                            transactionsState = transactionsState,
                            productsState = productsState,
                            customersState = customersState,
                            isBusy = isBusy,
                            onNavigateToVoice = { navigateTo(VyapaarRoutes.VOICE) },
                            onNavigateToSalesExpenses = { navigateTo(VyapaarRoutes.SALES_EXPENSES) },
                            onNavigateToInventory = { navigateTo(VyapaarRoutes.INVENTORY) },
                            onNavigateToCustomers = { navigateTo(VyapaarRoutes.CUSTOMERS) },
                            onNavigateToHistory = { navigateTo(VyapaarRoutes.HISTORY) },
                            onSpeakSummary = { viewModel.readDailySummaryAloud() },
                            onLoadSampleData = { viewModel.loadSampleData() }
                        )
                    }

                    composable(VyapaarRoutes.VOICE) {
                        VoiceAssistantScreen(
                            uiState = voiceUiState,
                            voiceEngineState = voiceEngineState,
                            onSelectLanguage = { viewModel.selectLanguage(it) },
                            onStartListening = { onFallback ->
                                voiceEngine.startListening(
                                    language = voiceUiState.selectedLanguage,
                                    onFinalResult = { transcript ->
                                        viewModel.processVoiceOrTextInput(transcript)
                                    },
                                    onError = { /* handled via voiceEngineState */ },
                                    onFallbackToSystemDialog = onFallback
                                )
                            },
                            onStopListening = { voiceEngine.stopListening() },
                            onSubmitTextCommand = { viewModel.processVoiceOrTextInput(it) },
                            onConfirmSave = { viewModel.confirmAndSavePendingDraft() },
                            onEditDraft = { viewModel.openDraftEditor() },
                            onCloseEditDraft = { viewModel.closeDraftEditor() },
                            onApplyDraftEdit = { viewModel.updatePendingDraft(it) },
                            onCancelDraft = { viewModel.cancelPendingDraft() }
                        )
                    }

                    composable(VyapaarRoutes.SALES_EXPENSES) {
                        SalesExpensesScreen(
                            transactionsState = transactionsState,
                            onSaveTransaction = { viewModel.saveManualTransaction(it) },
                            onDeleteTransaction = { viewModel.deleteTransaction(it) }
                        )
                    }

                    composable(VyapaarRoutes.INVENTORY) {
                        InventoryScreen(
                            productsState = productsState,
                            onUpsertProduct = { viewModel.upsertProduct(it) },
                            onDeleteProduct = { viewModel.deleteProduct(it) }
                        )
                    }

                    composable(VyapaarRoutes.CUSTOMERS) {
                        CustomersScreen(
                            customersState = customersState,
                            transactionsState = transactionsState,
                            onUpsertCustomer = { viewModel.upsertCustomer(it) },
                            onRecordCreditAction = { name, amount, isPay, desc ->
                                viewModel.recordCustomerCreditAction(name, amount, isPay, desc)
                            },
                            onDeleteCustomer = { viewModel.deleteCustomer(it) }
                        )
                    }

                    composable(VyapaarRoutes.HISTORY) {
                        TransactionHistoryScreen(
                            transactionsState = transactionsState,
                            onDeleteTransaction = { viewModel.deleteTransaction(it) }
                        )
                    }

                    composable(VyapaarRoutes.SETTINGS) {
                        SettingsScreen(
                            settingsState = settingsState,
                            userEmail = userEmail,
                            isBusy = isBusy,
                            hasSampleData = hasSampleData,
                            onSaveSettings = { name, lang, tts ->
                                viewModel.updateSettings(name, lang, tts)
                            },
                            onLoadSampleData = { viewModel.loadSampleData() },
                            onClearSampleData = { viewModel.clearSampleData() },
                            onSignOut = {
                                signOut(credentialManager = credentialManager, scope = scope)
                            }
                        )
                    }
                }
            }
        }
    }
}

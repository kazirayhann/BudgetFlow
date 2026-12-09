package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.BudgetCategory
import com.example.data.BudgetRepository
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.sheets.BudgetEditorSheet
import com.example.ui.sheets.TransactionEditorSheet
import com.example.ui.theme.BudgetFlowTheme
import com.example.viewmodel.BudgetProgressItem
import com.example.viewmodel.BudgetViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_OVERVIEW = "overview"
const val ROUTE_LEDGER = "ledger"
const val ROUTE_BUDGETS = "budgets"
const val ROUTE_INSIGHTS = "insights"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val BudgetDestinations = listOf(
    NavDestination(ROUTE_OVERVIEW, R.string.nav_overview, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    NavDestination(ROUTE_LEDGER, R.string.nav_transactions, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavDestination(ROUTE_BUDGETS, R.string.nav_budgets, Icons.Rounded.TrackChanges, Icons.Outlined.TrackChanges),
    NavDestination(ROUTE_INSIGHTS, R.string.nav_insights, Icons.Rounded.DonutLarge, Icons.Outlined.DonutLarge)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BudgetFlowTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    BudgetFlowRoot()
                }
            }
        }
    }
}

@Composable
private fun BudgetFlowRoot() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* authStateFlow emits updated FirebaseUser */ })
    } else {
        key(user.uid) {
            AuthenticatedBudgetShell(user = user)
        }
    }
}

@Composable
private fun AuthenticatedBudgetShell(user: FirebaseUser) {
    val uid = user.uid
    val displayName = user.displayName.orEmpty()
    val firstName = remember(displayName) {
        displayName.trim().substringBefore(" ").takeIf { it.isNotBlank() } ?: ""
    }

    val viewModel: BudgetViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                BudgetViewModel(
                    repository = BudgetRepository(db),
                    currentUserId = uid,
                    userDisplayName = displayName
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val ledgerFilter by viewModel.ledgerFilter.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_OVERVIEW

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Sheet state
    var showTransactionSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<TransactionRecord?>(null) }
    var initialTxType by remember { mutableStateOf(TransactionType.EXPENSE) }

    var showBudgetSheet by remember { mutableStateOf(false) }
    var editingBudgetItem by remember { mutableStateOf<BudgetProgressItem?>(null) }
    var initialBudgetCategory by remember { mutableStateOf<BudgetCategory?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    FloatingActionButton(
                        onClick = {
                            editingTransaction = null
                            initialTxType = TransactionType.EXPENSE
                            showTransactionSheet = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("fab_add_transaction")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.ledger_add_cd)
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    BudgetDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes)
                                )
                            },
                            label = { Text(stringResource(dest.labelRes)) },
                            modifier = Modifier.testTag("nav_${dest.route}")
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (!useNavigationRail && currentRoute != ROUTE_INSIGHTS) {
                        FloatingActionButton(
                            onClick = {
                                if (currentRoute == ROUTE_BUDGETS) {
                                    editingBudgetItem = null
                                    initialBudgetCategory = null
                                    showBudgetSheet = true
                                } else {
                                    editingTransaction = null
                                    initialTxType = TransactionType.EXPENSE
                                    showTransactionSheet = true
                                }
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.testTag("fab_add_transaction")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.ledger_add_cd)
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars,
                            tonalElevation = 2.dp
                        ) {
                            BudgetDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxSize()

                    when (val state = dashboardState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "Syncing your ledger…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = contentModifier.padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyStateCard(
                                    icon = Icons.Rounded.ErrorOutline,
                                    title = stringResource(R.string.error_generic_load),
                                    subtitle = state.message,
                                    actionLabel = stringResource(R.string.common_retry),
                                    onAction = { viewModel.retrySync() }
                                )
                            }
                        }

                        is UiState.Success -> {
                            val snapshot = state.data
                            NavHost(
                                navController = navController,
                                startDestination = ROUTE_OVERVIEW,
                                modifier = contentModifier
                            ) {
                                composable(ROUTE_OVERVIEW) {
                                    OverviewScreen(
                                        snapshot = snapshot,
                                        userFirstName = firstName,
                                        onPreviousMonth = { viewModel.shiftMonth(-1) },
                                        onNextMonth = { viewModel.shiftMonth(1) },
                                        onJumpToCurrentMonth = { viewModel.jumpToCurrentMonth() },
                                        onQuickAddExpense = {
                                            editingTransaction = null
                                            initialTxType = TransactionType.EXPENSE
                                            showTransactionSheet = true
                                        },
                                        onQuickAddIncome = {
                                            editingTransaction = null
                                            initialTxType = TransactionType.INCOME
                                            showTransactionSheet = true
                                        },
                                        onQuickSetBudget = {
                                            editingBudgetItem = null
                                            initialBudgetCategory = snapshot.unbudgetedCategories.firstOrNull()
                                            showBudgetSheet = true
                                        },
                                        onSeeAllTransactions = { navigateToTab(ROUTE_LEDGER) },
                                        onOpenBudgets = { navigateToTab(ROUTE_BUDGETS) },
                                        onTransactionClick = { tx ->
                                            editingTransaction = tx
                                            initialTxType = tx.resolvedType()
                                            showTransactionSheet = true
                                        }
                                    )
                                }

                                composable(ROUTE_LEDGER) {
                                    LedgerScreen(
                                        snapshot = snapshot,
                                        filter = ledgerFilter,
                                        onPreviousMonth = { viewModel.shiftMonth(-1) },
                                        onNextMonth = { viewModel.shiftMonth(1) },
                                        onJumpToCurrentMonth = { viewModel.jumpToCurrentMonth() },
                                        onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                        onTypeFilterChange = { viewModel.updateTypeFilter(it) },
                                        onCategoryFilterChange = { viewModel.updateCategoryFilter(it) },
                                        onClearFilters = { viewModel.clearFilters() },
                                        onAddTransactionClick = {
                                            editingTransaction = null
                                            initialTxType = TransactionType.EXPENSE
                                            showTransactionSheet = true
                                        },
                                        onTransactionClick = { tx ->
                                            editingTransaction = tx
                                            initialTxType = tx.resolvedType()
                                            showTransactionSheet = true
                                        }
                                    )
                                }

                                composable(ROUTE_BUDGETS) {
                                    BudgetsScreen(
                                        snapshot = snapshot,
                                        onPreviousMonth = { viewModel.shiftMonth(-1) },
                                        onNextMonth = { viewModel.shiftMonth(1) },
                                        onJumpToCurrentMonth = { viewModel.jumpToCurrentMonth() },
                                        onAddBudgetClick = { category ->
                                            editingBudgetItem = null
                                            initialBudgetCategory = category
                                            showBudgetSheet = true
                                        },
                                        onEditBudgetClick = { item ->
                                            editingBudgetItem = item
                                            initialBudgetCategory = item.category
                                            showBudgetSheet = true
                                        }
                                    )
                                }

                                composable(ROUTE_INSIGHTS) {
                                    InsightsScreen(
                                        snapshot = snapshot,
                                        userDisplayName = displayName,
                                        userEmail = user.email.orEmpty(),
                                        onPreviousMonth = { viewModel.shiftMonth(-1) },
                                        onNextMonth = { viewModel.shiftMonth(1) },
                                        onJumpToCurrentMonth = { viewModel.jumpToCurrentMonth() },
                                        onCurrencySelected = { viewModel.updateCurrency(it) },
                                        onSignOutClick = {
                                            signOut(credentialManager = credentialManager, scope = scope)
                                        }
                                    )
                                }
                            }

                            if (showTransactionSheet) {
                                TransactionEditorSheet(
                                    editingTransaction = editingTransaction,
                                    initialType = initialTxType,
                                    currency = snapshot.currency,
                                    isSaving = isSaving,
                                    onDismiss = { showTransactionSheet = false },
                                    onSave = { existingId, title, type, category, amountCents, dateMillis, note ->
                                        viewModel.saveTransaction(
                                            existingId = existingId,
                                            title = title,
                                            type = type,
                                            category = category,
                                            amountCents = amountCents,
                                            transactionDateMillis = dateMillis,
                                            note = note,
                                            onSaved = { showTransactionSheet = false }
                                        )
                                    },
                                    onDelete = { id ->
                                        viewModel.deleteTransaction(id) {
                                            showTransactionSheet = false
                                        }
                                    }
                                )
                            }

                            if (showBudgetSheet) {
                                val spentMap = remember(snapshot.categorySpending) {
                                    snapshot.categorySpending.associate { it.category to it.spentCents }
                                }
                                BudgetEditorSheet(
                                    editingItem = editingBudgetItem,
                                    initialCategory = initialBudgetCategory,
                                    monthKey = snapshot.monthKey,
                                    spentByCategory = spentMap,
                                    currency = snapshot.currency,
                                    isSaving = isSaving,
                                    onDismiss = { showBudgetSheet = false },
                                    onSave = { category, limitCents ->
                                        viewModel.saveBudget(
                                            category = category,
                                            limitCents = limitCents,
                                            onSaved = { showBudgetSheet = false }
                                        )
                                    },
                                    onDelete = { budgetId ->
                                        viewModel.deleteBudget(budgetId) {
                                            showBudgetSheet = false
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

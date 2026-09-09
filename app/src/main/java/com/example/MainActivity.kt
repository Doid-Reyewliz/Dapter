package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.domain.model.Transaction
import com.example.presentation.components.ExpressiveBottomNav
import com.example.presentation.dialogs.AddAccountDialog
import com.example.presentation.dialogs.AddBudgetDialog
import com.example.presentation.dialogs.AddRecurringRuleDialog
import com.example.presentation.dialogs.AddTransactionDialog
import com.example.presentation.dialogs.CategoryCustomizerDialog
import com.example.presentation.dialogs.EditProfileDialog
import com.example.presentation.dialogs.HeaderTypographyDialog
import com.example.presentation.dialogs.RapidTransactionBottomSheet
import com.example.presentation.screens.AnalyticsScreen
import com.example.presentation.screens.BankIntegrationScreen
import com.example.presentation.screens.BudgetsScreen
import com.example.presentation.screens.DashboardScreen
import com.example.presentation.screens.SettingsScreen
import com.example.presentation.screens.SummaryScreen
import com.example.presentation.screens.TransactionsScreen
import com.example.presentation.viewmodel.MainViewModel
import com.example.presentation.viewmodel.MainViewModelFactory
import com.example.presentation.viewmodel.NavTab
import com.example.ui.theme.FinOfflineTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as FinOfflineApp
        MainViewModelFactory(app.repository, app.userProfileManager)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsState()
            val isDark = when (state.userProfile.themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            FinOfflineTheme(
                darkTheme = isDark,
                dynamicColor = state.userProfile.useDynamicColor,
                headerConfig = state.userProfile.headerConfig
            ) {
                MainAppContent(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun MainAppContent(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = when (state.userProfile.themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }

    LaunchedEffect(state.userNotificationMessage) {
        state.userNotificationMessage?.let { msg ->
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
            viewModel.clearNotificationMessage()
        }
    }

    Scaffold(
        snackbarHost = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 96.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                SnackbarHost(hostState = snackbarHostState)
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            AnimatedContent(
                targetState = state.currentTab,
                transitionSpec = {
                    fadeIn(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) togetherWith
                            fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium))
                },
                label = "tab_transition"
            ) { targetTab ->
                when (targetTab) {
                    NavTab.DASHBOARD -> DashboardScreen(
                        state = state,
                        onAccountSelect = { viewModel.selectAccount(it) },
                        onAddAccountClick = { viewModel.toggleAddAccountDialog(true) },
                        onQuickAddClick = { viewModel.toggleQuickAddSheet(true) },
                        onNavigateTab = { viewModel.selectTab(it) },
                        onEditProfileClick = { viewModel.toggleEditProfileDialog(true) },
                        onEditHeaderTypographyClick = { viewModel.toggleHeaderTypographyDialog(true) },
                        onTransactionClick = { tx ->
                            viewModel.selectTab(NavTab.TRANSACTIONS)
                            viewModel.selectDetailTransaction(tx)
                        }
                    )

                    NavTab.TRANSACTIONS -> TransactionsScreen(
                        state = state,
                        onSearchChange = { viewModel.setSearchQuery(it) },
                        onSelectAccount = { viewModel.selectAccount(it) },
                        onSelectCategory = { viewModel.selectCategory(it) },
                        onSelectDateRange = { viewModel.setDateRangeFilter(it) },
                        onSetCustomDateRange = { start, end -> viewModel.setCustomDateRange(start, end) },
                        onDeleteTransaction = { viewModel.deleteTransaction(it) },
                        onAddTransactionClick = { viewModel.toggleAddTransactionDialog(true) },
                        onSelectTransaction = { viewModel.selectDetailTransaction(it) },
                        onOpenCategoryCustomizer = { cat -> viewModel.toggleCategoryCustomizerDialog(true, cat) }
                    )

                    NavTab.SUMMARY -> SummaryScreen(
                        state = state,
                        onAddCategoryClick = { viewModel.toggleAddCategoryDialog(true) },
                        onOpenCategoryCustomizer = { cat -> viewModel.toggleCategoryCustomizerDialog(true, cat) }
                    )

                    NavTab.BUDGETS -> BudgetsScreen(
                        state = state,
                        onAddBudgetClick = { viewModel.toggleAddBudgetDialog(true) },
                        onDeleteBudget = { viewModel.deleteBudget(it) },
                        onAddRecurringClick = { viewModel.toggleAddRecurringDialog(true) },
                        onExecuteRecurring = { viewModel.executeRecurringRule(it) },
                        onDeleteRecurring = { viewModel.deleteRecurringRule(it) }
                    )

                    NavTab.SETTINGS -> SettingsScreen(
                        state = state,
                        onDeleteAllData = { viewModel.deleteAllData() },
                        onRestoreDefaultData = { viewModel.restoreDefaultData() },
                        onToggleDynamicColor = { viewModel.setDynamicColor(it) },
                        onSetThemeMode = { viewModel.setThemeMode(it) },
                        onToggleDarkMode = { viewModel.toggleDarkMode(isDark) },
                        onEditProfileClick = { viewModel.toggleEditProfileDialog(true) },
                        onEditHeaderTypographyClick = { viewModel.toggleHeaderTypographyDialog(true) },
                        onNavigateTab = { viewModel.selectTab(it) }
                    )

                    NavTab.ANALYTICS -> AnalyticsScreen(
                        state = state,
                        onMonthSelected = { viewModel.selectAnalyticsMonth(it) },
                        onCategorySelected = { viewModel.selectAnalyticsCategory(it) },
                        onToggleDarkMode = { viewModel.toggleDarkMode(isDark) }
                    )

                    NavTab.BANKS -> BankIntegrationScreen(
                        state = state,
                        onSimulatePush = { brand, push -> viewModel.simulateBankNotification(brand, push) },
                        onParseStatement = { text, isKaspi -> viewModel.parseStatementText(text, isKaspi) },
                        onImportParsedTransactions = { accountId -> viewModel.importParsedTransactions(accountId) },
                        onClearParsedResults = { viewModel.clearParsedResults() }
                    )
                }
            }

            // Floating pill navigation without background (hides smoothly in full-screen detailed view)
            AnimatedVisibility(
                visible = state.selectedDetailTransaction == null,
                enter = fadeIn(tween(220)) + slideInVertically(initialOffsetY = { it / 2 }),
                exit = fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { it / 2 }),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                ExpressiveBottomNav(
                    currentTab = state.currentTab,
                    onTabSelect = { viewModel.selectTab(it) }
                )
            }
        }
    }

    // Dialogs & Sheets
    if (state.showQuickAddSheet) {
        RapidTransactionBottomSheet(
            accounts = state.accounts,
            categories = state.categories,
            initialAccountId = state.selectedAccountId,
            onDismiss = { viewModel.toggleQuickAddSheet(false) },
            onOpenFullDetails = {
                viewModel.toggleQuickAddSheet(false)
                viewModel.toggleAddTransactionDialog(true)
            },
            onConfirm = { accountId, amount, type, categoryId, merchant ->
                viewModel.quickAddTransaction(accountId, amount, type, categoryId, merchant)
            }
        )
    }

    if (state.showAddTransactionDialog) {
        AddTransactionDialog(
            accounts = state.accounts,
            categories = state.categories,
            onDismiss = { viewModel.toggleAddTransactionDialog(false) },
            onAddNewCategoryClick = { viewModel.toggleAddCategoryDialog(true) },
            onConfirm = { accId, toAccId, amount, type, catId, merchant, note, tags ->
                viewModel.addTransaction(accId, toAccId, amount, type, catId, merchant, note, tags)
            }
        )
    }

    if (state.showAddAccountDialog) {
        AddAccountDialog(
            onDismiss = { viewModel.toggleAddAccountDialog(false) },
            onConfirm = { name, type, balance, brand, lastFour ->
                viewModel.addAccount(name, type, balance, brand, lastFour)
            }
        )
    }

    if (state.showAddBudgetDialog) {
        AddBudgetDialog(
            categories = state.categories,
            onDismiss = { viewModel.toggleAddBudgetDialog(false) },
            onConfirm = { catId, limit, rollover ->
                viewModel.addBudget(catId, limit, rollover)
            }
        )
    }

    if (state.showAddRecurringDialog) {
        AddRecurringRuleDialog(
            accounts = state.accounts,
            categories = state.categories,
            onDismiss = { viewModel.toggleAddRecurringDialog(false) },
            onConfirm = { accId, title, amount, freq, catId ->
                viewModel.addRecurringRule(accId, title, amount, freq, catId)
            }
        )
    }

    if (state.showEditProfileDialog) {
        EditProfileDialog(
            currentProfile = state.userProfile,
            onDismiss = { viewModel.toggleEditProfileDialog(false) },
            onSaveName = { viewModel.updateUserName(it) },
            onSavePhotoUri = { viewModel.updateUserPhotoUri(it) },
            onSelectAvatarPreset = { viewModel.updateUserAvatarPreset(it) }
        )
    }

    if (state.showHeaderTypographyDialog) {
        HeaderTypographyDialog(
            currentConfig = state.userProfile.headerConfig,
            userName = state.userProfile.name,
            onDismiss = { viewModel.toggleHeaderTypographyDialog(false) },
            onSaveConfig = { viewModel.updateHeaderTypographyConfig(it) },
            onResetDefaults = { viewModel.resetHeaderTypographyConfig() }
        )
    }

    if (state.showCategoryCustomizerDialog) {
        CategoryCustomizerDialog(
            categories = state.categories,
            initialCategory = state.categoryToCustomize,
            onDismiss = { viewModel.toggleCategoryCustomizerDialog(false) },
            onSaveCategory = { viewModel.updateCategory(it) },
            onAddCategory = { name, icon, color, type ->
                viewModel.addCategory(name, icon, color, type)
            }
        )
    }

    if (state.showAddCategoryDialog) {
        com.example.presentation.dialogs.AddCategoryDialog(
            onDismiss = { viewModel.toggleAddCategoryDialog(false) },
            onConfirm = { name, icon, color, type ->
                viewModel.addCategory(name, icon, color, type)
            }
        )
    }
}

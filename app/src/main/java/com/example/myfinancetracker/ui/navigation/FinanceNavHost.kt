package com.example.myfinancetracker.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.NavType
import com.example.myfinancetracker.data.repository.FinanceRepository
import com.example.myfinancetracker.ui.accounts.AccountEditScreen
import com.example.myfinancetracker.ui.accounts.AccountsScreen
import com.example.myfinancetracker.ui.accounts.AccountsViewModel
import com.example.myfinancetracker.ui.dashboard.DashboardScreen
import com.example.myfinancetracker.ui.dashboard.DashboardViewModel
import com.example.myfinancetracker.ui.insights.InsightsScreen
import com.example.myfinancetracker.ui.insights.InsightsViewModel
import com.example.myfinancetracker.data.model.LoanType
import com.example.myfinancetracker.ui.lending.LendingScreen
import com.example.myfinancetracker.ui.lending.LendingViewModel
import com.example.myfinancetracker.ui.lending.LoanEntryScreen
import com.example.myfinancetracker.ui.settings.SettingsScreen
import com.example.myfinancetracker.ui.settings.SettingsViewModel
import com.example.myfinancetracker.ui.sms.SmsPasteScreen
import com.example.myfinancetracker.ui.sms.SmsReviewDetailScreen
import com.example.myfinancetracker.ui.sms.SmsReviewListScreen
import com.example.myfinancetracker.ui.sms.SmsReviewViewModel
import com.example.myfinancetracker.ui.transactions.ManualEntryScreen
import com.example.myfinancetracker.ui.transactions.TransactionDetailScreen
import com.example.myfinancetracker.ui.transactions.TransactionViewModel
import com.example.myfinancetracker.util.AppPreferences
import com.example.myfinancetracker.ui.tools.FinanceToolsScreen
import com.example.myfinancetracker.ui.tools.FinanceToolsViewModel
import com.example.myfinancetracker.ui.transfers.TransferScreen
import com.example.myfinancetracker.ui.transfers.TransferViewModel
import com.example.myfinancetracker.ui.transfers.ConvertTransferScreen

private val bottomDestinations = listOf(
    Destinations.DASHBOARD to ("Home" to Icons.Filled.Home),
    Destinations.ACCOUNTS to ("Accounts" to Icons.Filled.AccountBalance),
    Destinations.INSIGHTS to ("Insights" to Icons.Filled.PieChart),
    Destinations.LENDING to ("Lending" to Icons.Filled.People),
    Destinations.SETTINGS to ("Settings" to Icons.Filled.Settings)
)

@Composable
fun FinanceNavHost(
    repository: FinanceRepository,
    preferences: AppPreferences,
    startRoute: String? = null
) {
    val navController = rememberNavController()

    LaunchedEffect(startRoute) {
        if (startRoute != null) navController.navigate(startRoute)
    }

    Scaffold(
        bottomBar = {
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route
            if (bottomDestinations.any { it.first == currentRoute }) {
                NavigationBar {
                    bottomDestinations.forEach { (route, labelIcon) ->
                        val (label, icon) = labelIcon
                        NavigationBarItem(
                            selected = currentRoute == route,
                            onClick = {
                                navController.navigate(route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Destinations.DASHBOARD,
            modifier = Modifier.padding(padding)
        ) {
            composable(Destinations.DASHBOARD) {
                val vm: DashboardViewModel = viewModel(factory = viewModelFactory {
                    initializer { DashboardViewModel(repository) }
                })
                DashboardScreen(
                    viewModel = vm,
                    onAddManual = { navController.navigate(Destinations.manualEntry()) },
                    onAddIncome = { navController.navigate(Destinations.manualEntry(type = "INCOME")) },
                    onAddTransfer = { navController.navigate(Destinations.transferEntry()) },
                    onOpenTransfer = { id -> navController.navigate(Destinations.transferEntry(id)) },
                    onOpenTransaction = { id -> navController.navigate(Destinations.transactionDetail(id)) },
                    onOpenReviewQueue = { navController.navigate(Destinations.SMS_REVIEW_LIST) },
                    onOpenTools = { navController.navigate(Destinations.financeTools("Recurring")) }
                )
            }

            composable(Destinations.TRANSFER_ROUTE, arguments = listOf(navArgument(Destinations.TRANSFER_ID_ARG) {
                type = NavType.LongType; defaultValue = -1L
            })) { entry ->
                val vm: TransferViewModel = viewModel(factory = viewModelFactory { initializer { TransferViewModel(repository) } })
                TransferScreen(entry.arguments?.getLong(Destinations.TRANSFER_ID_ARG) ?: -1L, vm) { navController.popBackStack() }
            }

            composable(Destinations.ACCOUNTS) {
                val vm: AccountsViewModel = viewModel(factory = viewModelFactory {
                    initializer { AccountsViewModel(repository) }
                })
                AccountsScreen(
                    viewModel = vm,
                    onAddAccount = { navController.navigate(Destinations.accountEdit()) },
                    onEditAccount = { id -> navController.navigate(Destinations.accountEdit(id)) }
                )
            }

            composable(Destinations.INSIGHTS) {
                val vm: InsightsViewModel = viewModel(factory = viewModelFactory {
                    initializer { InsightsViewModel(repository) }
                })
                InsightsScreen(viewModel = vm)
            }

            composable(Destinations.LENDING) {
                val vm: LendingViewModel = viewModel(factory = viewModelFactory {
                    initializer { LendingViewModel(repository) }
                })
                LendingScreen(
                    viewModel = vm,
                    onAddLoan = { type -> navController.navigate(Destinations.loanEntry(type = type.name)) },
                    onOpenLoan = { id -> navController.navigate(Destinations.loanEntry(editId = id)) },
                    onOpenRepayments = { navController.navigate(Destinations.financeTools("Repayments")) }
                )
            }

            composable(Destinations.SETTINGS) {
                val vm: SettingsViewModel = viewModel(factory = viewModelFactory {
                    initializer { SettingsViewModel(repository, preferences) }
                })
                SettingsScreen(viewModel = vm, onOpenTools = { navController.navigate(Destinations.financeTools()) }, onDataWiped = {
                    navController.navigate(Destinations.DASHBOARD) {
                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                    }
                })
            }

            composable(Destinations.FINANCE_TOOLS_ROUTE, arguments = listOf(navArgument(Destinations.FINANCE_TOOLS_ARG) {
                type = NavType.StringType; defaultValue = "Transfers"
            })) { entry ->
                val vm: FinanceToolsViewModel = viewModel(factory = viewModelFactory {
                    initializer { FinanceToolsViewModel(repository) }
                })
                FinanceToolsScreen(vm, entry.arguments?.getString(Destinations.FINANCE_TOOLS_ARG) ?: "Transfers",
                    onBack = { navController.popBackStack() })
            }

            composable(
                route = Destinations.ACCOUNT_EDIT_ROUTE,
                arguments = listOf(navArgument(Destinations.ACCOUNT_EDIT_ARG) {
                    type = NavType.LongType
                    defaultValue = -1L
                })
            ) { backStackEntry ->
                val accountId = backStackEntry.arguments?.getLong(Destinations.ACCOUNT_EDIT_ARG) ?: -1L
                val vm: AccountsViewModel = viewModel(factory = viewModelFactory {
                    initializer { AccountsViewModel(repository) }
                })
                AccountEditScreen(
                    accountId = accountId,
                    viewModel = vm,
                    onDone = { navController.popBackStack() },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Destinations.TRANSACTION_DETAIL_ROUTE,
                arguments = listOf(navArgument(Destinations.TRANSACTION_DETAIL_ARG) { type = NavType.LongType })
            ) { backStackEntry ->
                val id = backStackEntry.arguments?.getLong(Destinations.TRANSACTION_DETAIL_ARG) ?: -1L
                val vm: TransactionViewModel = viewModel(factory = viewModelFactory {
                    initializer { TransactionViewModel(repository) }
                })
                TransactionDetailScreen(
                    transactionId = id,
                    viewModel = vm,
                    onEdit = { txId -> navController.navigate(Destinations.manualEntry(editId = txId)) },
                    onConvertToTransfer = { txId -> navController.navigate(Destinations.transferConvert(txId)) },
                    onDeleted = { navController.popBackStack() },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Destinations.TRANSFER_CONVERT_ROUTE, arguments = listOf(navArgument(Destinations.TRANSFER_CONVERT_ARG) { type = NavType.LongType })) { entry ->
                val vm: TransactionViewModel = viewModel(factory = viewModelFactory { initializer { TransactionViewModel(repository) } })
                ConvertTransferScreen(
                    transactionId = entry.arguments?.getLong(Destinations.TRANSFER_CONVERT_ARG) ?: -1L,
                    viewModel = vm,
                    onDone = { navController.popBackStack(Destinations.DASHBOARD, false) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Destinations.MANUAL_ENTRY_ROUTE,
                arguments = listOf(
                    navArgument(Destinations.MANUAL_ENTRY_EDIT_ARG) { type = NavType.LongType; defaultValue = -1L },
                    navArgument(Destinations.MANUAL_ENTRY_ACCOUNT_ARG) { type = NavType.LongType; defaultValue = -1L },
                    navArgument(Destinations.MANUAL_ENTRY_TYPE_ARG) { type = NavType.StringType; defaultValue = "EXPENSE" }
                )
            ) { backStackEntry ->
                val editId = backStackEntry.arguments?.getLong(Destinations.MANUAL_ENTRY_EDIT_ARG) ?: -1L
                val presetAccountId = backStackEntry.arguments?.getLong(Destinations.MANUAL_ENTRY_ACCOUNT_ARG) ?: -1L
                val vm: TransactionViewModel = viewModel(factory = viewModelFactory {
                    initializer { TransactionViewModel(repository) }
                })
                ManualEntryScreen(
                    editId = editId,
                    presetAccountId = presetAccountId,
                    presetType = if (backStackEntry.arguments?.getString(Destinations.MANUAL_ENTRY_TYPE_ARG) == "INCOME") com.example.myfinancetracker.data.model.TransactionType.INCOME else com.example.myfinancetracker.data.model.TransactionType.EXPENSE,
                    viewModel = vm,
                    onAddTransfer = { navController.navigate(Destinations.transferEntry()) },
                    onDone = { navController.popBackStack() },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Destinations.SMS_REVIEW_LIST) {
                val vm: SmsReviewViewModel = viewModel(factory = viewModelFactory {
                    initializer { SmsReviewViewModel(repository) }
                })
                SmsReviewListScreen(
                    viewModel = vm,
                    onOpenItem = { id -> navController.navigate(Destinations.smsReviewDetail(id)) },
                    onOpenPaste = { navController.navigate(Destinations.SMS_PASTE) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Destinations.SMS_REVIEW_DETAIL_ROUTE,
                arguments = listOf(navArgument(Destinations.SMS_REVIEW_DETAIL_ARG) { type = NavType.LongType })
            ) { backStackEntry ->
                val id = backStackEntry.arguments?.getLong(Destinations.SMS_REVIEW_DETAIL_ARG) ?: -1L
                val vm: SmsReviewViewModel = viewModel(factory = viewModelFactory {
                    initializer { SmsReviewViewModel(repository) }
                })
                SmsReviewDetailScreen(
                    pendingId = id,
                    viewModel = vm,
                    onDone = { navController.popBackStack() },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Destinations.LOAN_ENTRY_ROUTE,
                arguments = listOf(
                    navArgument(Destinations.LOAN_ENTRY_EDIT_ARG) { type = NavType.LongType; defaultValue = -1L },
                    navArgument(Destinations.LOAN_ENTRY_TYPE_ARG) { type = NavType.StringType; defaultValue = "LEND" }
                )
            ) { backStackEntry ->
                val editId = backStackEntry.arguments?.getLong(Destinations.LOAN_ENTRY_EDIT_ARG) ?: -1L
                val typeArg = backStackEntry.arguments?.getString(Destinations.LOAN_ENTRY_TYPE_ARG) ?: "LEND"
                val presetType = runCatching { LoanType.valueOf(typeArg) }.getOrDefault(LoanType.LEND)
                val vm: LendingViewModel = viewModel(factory = viewModelFactory {
                    initializer { LendingViewModel(repository) }
                })
                LoanEntryScreen(
                    editId = editId,
                    presetType = presetType,
                    viewModel = vm,
                    onDone = { navController.popBackStack() },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Destinations.SMS_PASTE) {
                val vm: SmsReviewViewModel = viewModel(factory = viewModelFactory {
                    initializer { SmsReviewViewModel(repository) }
                })
                SmsPasteScreen(
                    viewModel = vm,
                    onQueuedForReview = { id ->
                        navController.navigate(Destinations.smsReviewDetail(id)) {
                            popUpTo(Destinations.SMS_REVIEW_LIST)
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

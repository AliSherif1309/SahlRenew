package com.sahl.renew.ui.navigation

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sahl.renew.R
import com.sahl.renew.ui.screens.AddEditItemScreen
import com.sahl.renew.ui.screens.DashboardScreen
import com.sahl.renew.ui.screens.ItemDetailScreen
import com.sahl.renew.ui.screens.SettingsScreen
import com.sahl.renew.ui.viewmodel.RenewViewModel
import kotlinx.coroutines.launch

private object Routes {
    const val DASHBOARD = "dashboard"
    const val ADD = "add"
    const val EDIT = "edit/{itemId}"
    const val DETAIL = "detail/{itemId}"
    const val SETTINGS = "settings"

    fun edit(id: Long) = "edit/$id"
    fun detail(id: Long) = "detail/$id"
}

@Composable
fun SahlRenewNavHost(
    viewModel: RenewViewModel,
    deepLinkItemId: Long?,
    onDeepLinkConsumed: () -> Unit
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(deepLinkItemId) {
        if (deepLinkItemId != null && deepLinkItemId > 0L) {
            navController.navigate(Routes.detail(deepLinkItemId)) {
                launchSingleTop = true
            }
            onDeepLinkConsumed()
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.DASHBOARD
    ) {
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                state = uiState,
                snackbarHostState = snackbarHostState,
                onSearchChange = viewModel::setSearchQuery,
                onFilterChange = viewModel::setFilter,
                onAddClick = { navController.navigate(Routes.ADD) },
                onItemClick = { id -> navController.navigate(Routes.detail(id)) },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.ADD) {
            AddEditItemScreen(
                existingItem = null,
                defaultCurrency = settings.defaultCurrency,
                defaultReminderOffsets = settings.defaultReminderOffsets,
                onCopyAttachment = viewModel::copyAttachmentToPrivateStorage,
                onDeleteAttachment = viewModel::deleteAttachmentFile,
                onSave = { item ->
                    viewModel.saveItem(item) {
                        navController.popBackStack()
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.EDIT,
            arguments = listOf(navArgument("itemId") { type = NavType.LongType })
        ) { backStackEntry ->
            val itemId = backStackEntry.arguments?.getLong("itemId") ?: 0L
            val existing by viewModel.observeItem(itemId).collectAsState(initial = null)
            AddEditItemScreen(
                existingItem = existing,
                defaultCurrency = settings.defaultCurrency,
                defaultReminderOffsets = settings.defaultReminderOffsets,
                onCopyAttachment = viewModel::copyAttachmentToPrivateStorage,
                onDeleteAttachment = viewModel::deleteAttachmentFile,
                onSave = { item ->
                    viewModel.saveItem(item) {
                        navController.popBackStack()
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument("itemId") { type = NavType.LongType })
        ) { backStackEntry ->
            val itemId = backStackEntry.arguments?.getLong("itemId") ?: 0L
            val item by viewModel.observeItem(itemId).collectAsState(initial = null)
            val history by viewModel.observeHistory(itemId).collectAsState(initial = emptyList())

            ItemDetailScreen(
                item = item,
                history = history,
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate(Routes.edit(id)) },
                onMarkRenewed = { amountPaid, note ->
                    val currentName = item?.name.orEmpty()
                    viewModel.markRenewed(itemId, amountPaid, note) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.snackbar_renewed, currentName)
                            )
                        }
                    }
                },
                onTogglePause = { status -> viewModel.updateStatus(itemId, status) },
                onToggleArchive = { status -> viewModel.updateStatus(itemId, status) },
                onDuplicate = { copySuffix ->
                    val currentName = item?.name.orEmpty()
                    viewModel.duplicateItem(itemId, copySuffix) { newId ->
                        navController.navigate(Routes.detail(newId))
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.snackbar_duplicated, currentName)
                            )
                        }
                    }
                },
                onDelete = { toDelete ->
                    viewModel.deleteItem(toDelete) { historySnapshot ->
                        navController.popBackStack()
                        scope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = context.getString(R.string.snackbar_deleted, toDelete.name),
                                actionLabel = context.getString(R.string.action_undo),
                                duration = SnackbarDuration.Long
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.restoreDeletedItem(toDelete, historySnapshot)
                            }
                        }
                    }
                }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                settings = settings,
                onBack = { navController.popBackStack() },
                onThemeChange = viewModel::updateThemeMode,
                onCurrencyChange = viewModel::updateDefaultCurrency,
                onDefaultOffsetsChange = viewModel::updateDefaultReminderOffsets,
                onExportJson = viewModel::exportJsonToUri,
                onExportCsv = viewModel::exportCsvToUri,
                onParseBackup = viewModel::parseBackupFromUri,
                onApplyBackup = viewModel::applyBackup
            )
        }
    }
}

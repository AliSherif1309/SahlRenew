package com.sahl.renew.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sahl.renew.R
import com.sahl.renew.domain.model.DashboardFilter
import com.sahl.renew.ui.components.EmptyStateView
import com.sahl.renew.ui.components.RenewalItemCard
import com.sahl.renew.ui.components.SummaryDashboardCard
import com.sahl.renew.ui.viewmodel.DashboardUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    snackbarHostState: SnackbarHostState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (DashboardFilter) -> Unit,
    onAddClick: () -> Unit,
    onItemClick: (Long) -> Unit,
    onSettingsClick: () -> Unit
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.dashboard_title),
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.action_settings)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddClick,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_add)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "summary") {
                SummaryDashboardCard(
                    activeCount = state.activeCount,
                    dueSoonCount = state.dueSoonCount,
                    overdueCount = state.overdueCount,
                    spendByCurrency = state.spendByCurrency
                )
            }

            item(key = "search_and_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_placeholder),
                                maxLines = 1
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_cancel))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(DashboardFilter.entries) { filter ->
                            FilterChip(
                                selected = state.selectedFilter == filter,
                                onClick = { onFilterChange(filter) },
                                label = { Text(filterLabel(filter)) }
                            )
                        }
                    }
                }
            }

            if (state.filteredItems.isEmpty()) {
                item(key = "empty") {
                    if (state.allItems.isEmpty()) {
                        EmptyStateView(
                            title = stringResource(R.string.empty_title),
                            subtitle = stringResource(R.string.empty_subtitle)
                        )
                    } else {
                        EmptyStateView(
                            title = stringResource(R.string.empty_filtered_title),
                            subtitle = stringResource(R.string.empty_filtered_subtitle)
                        )
                    }
                }
            } else {
                items(state.filteredItems, key = { it.id }) { item ->
                    RenewalItemCard(
                        item = item,
                        onClick = { onItemClick(item.id) }
                    )
                }
            }

            item(key = "spacer") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun filterLabel(filter: DashboardFilter): String = when (filter) {
    DashboardFilter.ALL -> stringResource(R.string.filter_all)
    DashboardFilter.SUBSCRIPTIONS -> stringResource(R.string.type_subscriptions)
    DashboardFilter.WARRANTIES -> stringResource(R.string.type_warranties)
    DashboardFilter.DOCUMENTS -> stringResource(R.string.type_documents)
    DashboardFilter.DUE_SOON -> stringResource(R.string.filter_due_soon)
    DashboardFilter.OVERDUE -> stringResource(R.string.filter_overdue)
    DashboardFilter.ARCHIVED -> stringResource(R.string.filter_archived)
}

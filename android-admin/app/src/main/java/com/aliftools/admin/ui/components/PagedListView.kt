package com.aliftools.admin.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aliftools.admin.ui.viewmodel.ListUiState

/**
 * Shared paged list workspace: pull-to-refresh, IME-aware search bar with clear
 * button, filter chips, total count bar, skeleton loading, empty/error states,
 * and optional bottom bar / FAB slots.
 */
@Composable
fun <T : Any> PagedListView(
    title: String,
    state: ListUiState<T>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSearch: () -> Unit,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    busy: Boolean = false,
    snack: String? = null,
    onSnackShown: () -> Unit = {},
    onFilterChange: (String) -> Unit = {},
    filters: List<Pair<String, String>> = emptyList(),
    /** False for endpoints whose list route has no `q` parameter. */
    showSearch: Boolean = true,
    searchPlaceholder: String = "নাম, ফোন বা আইডি দিয়ে খুঁজুন…",
    showBack: Boolean = true,
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    itemKey: ((T) -> Any)? = null,
    itemContent: @Composable (T) -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val subtitle = if (!state.initialLoading && state.total > 0) "মোট ${state.total} টি" else null

    AdminScaffold(
        title = title,
        subtitle = subtitle,
        onBack = onBack,
        showBack = showBack,
        snack = snack,
        onSnackShown = onSnackShown,
        bottomBar = bottomBar,
        floatingActionButton = floatingActionButton,
        actions = {
            actions()
            IconButton(onClick = onRefresh, enabled = !state.initialLoading) {
                Icon(Icons.Default.Refresh, contentDescription = "রিফ্রেশ করুন")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (busy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (showSearch || filters.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(
                            top = if (showSearch) 10.dp else 6.dp,
                            bottom = 8.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (showSearch) {
                            OutlinedTextField(
                                value = state.query,
                                onValueChange = onQueryChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                placeholder = {
                                    Text(
                                        text = searchPlaceholder,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                trailingIcon = {
                                    if (state.query.isNotEmpty()) {
                                        IconButton(onClick = {
                                            onQueryChange("")
                                            onSearch()
                                        }) {
                                            Icon(Icons.Default.Close, contentDescription = "মুছুন")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        keyboard?.hide()
                                        onSearch()
                                    },
                                ),
                            )
                        }

                        if (filters.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                filters.forEach { (value, label) ->
                                    val selected = state.filter == value
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onFilterChange(value) },
                                        label = { Text(label) },
                                        shape = MaterialTheme.shapes.small,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.error != null && state.rows.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.error,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = state.refreshing && state.rows.isNotEmpty(),
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f),
            ) {
                when {
                    state.initialLoading -> ListSkeleton()

                    state.error != null && state.rows.isEmpty() -> ErrorStateView(
                        message = state.error,
                        onRetry = onRetry,
                    )

                    state.rows.isEmpty() -> EmptyStateView(
                        actionLabel = "রিফ্রেশ করুন",
                        onAction = onRefresh,
                    )

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.rows, key = itemKey) { row ->
                                itemContent(row)
                            }
                            if (state.hasMore) {
                                item(key = "load-more") {
                                    FilledTonalButton(
                                        onClick = onLoadMore,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        enabled = !state.refreshing,
                                        shape = MaterialTheme.shapes.small,
                                    ) {
                                        if (state.refreshing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text("লোড হচ্ছে...")
                                        } else {
                                            Text("আরও লোড করুন (${state.rows.size}/${state.total})")
                                        }
                                    }
                                }
                            } else {
                                item(key = "list-end") {
                                    Text(
                                        text = "সব দেখানো হয়েছে · মোট ${state.total} টি",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.example.ternakku.ui.screen.hewan.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ternakku.R
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.ui.components.HewanListSkeleton
import com.example.ternakku.ui.screen.hewan.components.HewanCard
import com.example.ternakku.ui.screen.hewan.components.HewanEmptyState
import com.example.ternakku.ui.screen.hewan.components.HewanErrorBanner
import com.example.ternakku.ui.screen.hewan.components.HewanSummaryBar
import com.example.ternakku.ui.screen.hewan.components.HewanTestTags
import com.example.ternakku.ui.theme.TernakKUTheme

@Composable
fun HewanListScreen(
    viewModelFactory: ViewModelProvider.Factory,
    onHewanClick: (Int) -> Unit,
    onAddHewanClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLogoutClick: (() -> Unit)? = null,
    onUnauthorized: () -> Unit = {}
) {
    val hewanListViewModel: HewanListViewModel = viewModel(factory = viewModelFactory)
    HewanListScreen(
        hewanListViewModel = hewanListViewModel,
        onHewanClick = onHewanClick,
        onAddHewanClick = onAddHewanClick,
        modifier = modifier,
        onLogoutClick = onLogoutClick,
        onUnauthorized = onUnauthorized
    )
}

@Composable
fun HewanListScreen(
    hewanListViewModel: HewanListViewModel,
    onHewanClick: (Int) -> Unit,
    onAddHewanClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLogoutClick: (() -> Unit)? = null,
    onUnauthorized: () -> Unit = {}
) {
    val uiState by hewanListViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (!uiState.hasLoaded && !uiState.isLoading) {
            hewanListViewModel.loadHewan()
        }
    }

    LaunchedEffect(uiState.isUnauthorized) {
        if (uiState.isUnauthorized) {
            onUnauthorized()
        }
    }

    HewanListContent(
        uiState = uiState,
        onSearchQueryChange = hewanListViewModel::onSearchQueryChange,
        onStatusFilterChange = hewanListViewModel::onStatusFilterChange,
        onClearFilters = hewanListViewModel::clearFilters,
        onRefresh = hewanListViewModel::refresh,
        onRetry = hewanListViewModel::loadHewan,
        onDismissError = hewanListViewModel::clearError,
        onHewanClick = onHewanClick,
        onAddHewanClick = onAddHewanClick,
        onLogoutClick = onLogoutClick,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HewanListContent(
    uiState: HewanListUiState,
    onSearchQueryChange: (String) -> Unit,
    onStatusFilterChange: (StatusHewan?) -> Unit,
    onClearFilters: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onDismissError: () -> Unit,
    onHewanClick: (Int) -> Unit,
    onAddHewanClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLogoutClick: (() -> Unit)? = null
) {
    val totalCount = uiState.allItems.size
    val tersediaCount = uiState.allItems.count { it.status == StatusHewan.TERSEDIA }
    val terjualCount = uiState.allItems.count { it.status == StatusHewan.TERJUAL }
    val hasActiveFilters = uiState.searchQuery.isNotBlank() || uiState.selectedStatus != null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Daftar Hewan",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !uiState.isLoading && !uiState.isRefreshing,
                        modifier = Modifier.testTag(HewanTestTags.LIST_REFRESH_BUTTON)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_refresh),
                            contentDescription = "Muat ulang daftar hewan",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (onLogoutClick != null) {
                        IconButton(
                            onClick = onLogoutClick,
                            modifier = Modifier.testTag(HewanTestTags.LIST_LOGOUT_BUTTON)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_logout),
                                contentDescription = "Keluar akun",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddHewanClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier.testTag(HewanTestTags.LIST_ADD_FAB)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_add),
                    contentDescription = "Tambah hewan"
                )
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 6.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "search_bar") {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(HewanTestTags.LIST_SEARCH_FIELD),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = {
                            Text(text = "Cari hewan...")
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_search),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = if (uiState.searchQuery.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag(HewanTestTags.LIST_CLEAR_SEARCH_BUTTON)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_clear),
                                        contentDescription = "Hapus pencarian"
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                }

                item(key = "filter_chips") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusFilterChip(
                            label = "Semua",
                            selected = uiState.selectedStatus == null,
                            onClick = { onStatusFilterChange(null) },
                            testTag = HewanTestTags.LIST_FILTER_ALL
                        )
                        StatusFilterChip(
                            label = StatusHewan.TERSEDIA.displayLabel,
                            selected = uiState.selectedStatus == StatusHewan.TERSEDIA,
                            onClick = { onStatusFilterChange(StatusHewan.TERSEDIA) },
                            testTag = HewanTestTags.LIST_FILTER_TERSEDIA
                        )
                        StatusFilterChip(
                            label = StatusHewan.TERJUAL.displayLabel,
                            selected = uiState.selectedStatus == StatusHewan.TERJUAL,
                            onClick = { onStatusFilterChange(StatusHewan.TERJUAL) },
                            testTag = HewanTestTags.LIST_FILTER_TERJUAL
                        )
                    }
                }

                item(key = "summary_bar") {
                    HewanSummaryBar(
                        totalCount = totalCount,
                        tersediaCount = tersediaCount,
                        terjualCount = terjualCount
                    )
                }

                uiState.errorMessage?.let { message ->
                    item(key = "error_banner") {
                        HewanErrorBanner(
                            message = message,
                            bannerTestTag = HewanTestTags.LIST_ERROR_BANNER,
                            retryTestTag = HewanTestTags.LIST_RETRY_BUTTON,
                            onRetry = onRetry,
                            onDismiss = onDismissError
                        )
                    }
                }

                when {
                    uiState.isLoading && uiState.allItems.isEmpty() && uiState.errorMessage == null -> {
                        item(key = "loading_skeleton") {
                            HewanListSkeleton(itemCount = 4)
                        }
                    }

                    uiState.filteredItems.isEmpty() && uiState.errorMessage == null -> {
                        item(key = "empty_state") {
                            Spacer(modifier = Modifier.height(8.dp))
                            if (hasActiveFilters) {
                                HewanEmptyState(
                                    title = "Tidak ada hewan yang cocok",
                                    subtitle = "Coba ubah kata kunci pencarian atau pilih filter status lainnya.",
                                    actionLabel = "Reset Filter",
                                    onActionClick = onClearFilters,
                                    modifier = Modifier.testTag(HewanTestTags.LIST_EMPTY_STATE)
                                )
                            } else {
                                HewanEmptyState(
                                    title = "Daftar hewan masih kosong",
                                    subtitle = "Mulai tambahkan data hewan ternak pertama Anda ke dalam katalog.",
                                    actionLabel = "Tambah Hewan",
                                    onActionClick = onAddHewanClick,
                                    modifier = Modifier.testTag(HewanTestTags.LIST_EMPTY_STATE)
                                )
                            }
                        }
                    }

                    else -> {
                        items(
                            items = uiState.filteredItems,
                            key = { hewan -> hewan.id }
                        ) { hewan ->
                            HewanCard(
                                hewan = hewan,
                                onClick = { onHewanClick(hewan.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge
            )
        },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            selectedBorderColor = MaterialTheme.colorScheme.primary
        ),
        modifier = Modifier.testTag(testTag)
    )
}

@Preview(showBackground = true)
@Composable
private fun HewanListContentPreview() {
    val sampleItems = listOf(
        Hewan(
            id = 1,
            nama = "Sapi Limousin",
            jenis = "Sapi",
            tanggalLahir = "2023-05-15",
            harga = 15_000_000,
            status = StatusHewan.TERSEDIA
        ),
        Hewan(
            id = 2,
            nama = "Kambing Etawa",
            jenis = "Kambing",
            tanggalLahir = "2024-01-10",
            harga = 4_500_000,
            status = StatusHewan.TERJUAL
        ),
        Hewan(
            id = 3,
            nama = "Domba Garut",
            jenis = "Domba",
            tanggalLahir = "2024-04-20",
            harga = 3_250_000,
            status = StatusHewan.TERSEDIA
        )
    )
    TernakKUTheme {
        HewanListContent(
            uiState = HewanListUiState(
                hasLoaded = true,
                allItems = sampleItems,
                filteredItems = sampleItems
            ),
            onSearchQueryChange = {},
            onStatusFilterChange = {},
            onClearFilters = {},
            onRefresh = {},
            onRetry = {},
            onDismissError = {},
            onHewanClick = {},
            onAddHewanClick = {},
            onLogoutClick = {}
        )
    }
}

package com.example.ternakku.ui.screen.hewan.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ternakku.R
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.ui.components.HewanDetailSkeleton
import com.example.ternakku.ui.screen.hewan.components.DeleteHewanConfirmationDialog
import com.example.ternakku.ui.screen.hewan.components.HewanEmptyState
import com.example.ternakku.ui.screen.hewan.components.HewanErrorBanner
import com.example.ternakku.ui.screen.hewan.components.HewanFormatters
import com.example.ternakku.ui.screen.hewan.components.HewanSuccessBanner
import com.example.ternakku.ui.screen.hewan.components.HewanTestTags
import com.example.ternakku.ui.screen.hewan.components.StatusBadge
import com.example.ternakku.ui.theme.TernakKUTheme

@Composable
fun HewanDetailScreen(
    hewanId: Int,
    viewModelFactory: ViewModelProvider.Factory,
    onNavigateBack: () -> Unit,
    onEditClick: (Int) -> Unit,
    onDeleteSuccess: (String?) -> Unit,
    modifier: Modifier = Modifier,
    onUnauthorized: () -> Unit = {}
) {
    val detailViewModel: HewanDetailViewModel = viewModel(factory = viewModelFactory)
    HewanDetailScreen(
        hewanId = hewanId,
        hewanDetailViewModel = detailViewModel,
        onNavigateBack = onNavigateBack,
        onEditClick = onEditClick,
        onDeleteSuccess = onDeleteSuccess,
        modifier = modifier,
        onUnauthorized = onUnauthorized
    )
}

@Composable
fun HewanDetailScreen(
    hewanId: Int,
    hewanDetailViewModel: HewanDetailViewModel,
    onNavigateBack: () -> Unit,
    onEditClick: (Int) -> Unit,
    onDeleteSuccess: (String?) -> Unit,
    modifier: Modifier = Modifier,
    onUnauthorized: () -> Unit = {}
) {
    val uiState by hewanDetailViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(hewanId) {
        hewanDetailViewModel.loadDetail(hewanId)
    }

    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) {
            onDeleteSuccess(uiState.successMessage)
        }
    }

    LaunchedEffect(uiState.isUnauthorized) {
        if (uiState.isUnauthorized) {
            onUnauthorized()
        }
    }

    HewanDetailContent(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onRefresh = hewanDetailViewModel::refresh,
        onRetry = { hewanDetailViewModel.loadDetail(hewanId) },
        onDismissError = hewanDetailViewModel::clearError,
        onEditClick = { uiState.hewan?.let { onEditClick(it.id) } },
        onDeleteConfirm = hewanDetailViewModel::deleteHewan,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HewanDetailContent(
    uiState: HewanDetailUiState,
    onNavigateBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onDismissError: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteAttemptedInDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) {
            showDeleteDialog = false
            deleteAttemptedInDialog = false
        }
    }

    LaunchedEffect(uiState.isDeleting, uiState.errorMessage) {
        if (deleteAttemptedInDialog && !uiState.isDeleting && uiState.errorMessage != null) {
            showDeleteDialog = false
            deleteAttemptedInDialog = false
        }
    }

    val loadedHewan = uiState.hewan
    val canMutate = loadedHewan != null &&
        !uiState.isLoading &&
        !uiState.isDeleting &&
        !uiState.isNotFound &&
        !uiState.isDeleted

    if (showDeleteDialog && loadedHewan != null) {
        DeleteHewanConfirmationDialog(
            hewanNama = loadedHewan.nama,
            isDeleting = uiState.isDeleting,
            onConfirm = {
                deleteAttemptedInDialog = true
                onDeleteConfirm()
            },
            onDismiss = {
                if (!uiState.isDeleting) {
                    showDeleteDialog = false
                    deleteAttemptedInDialog = false
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Detail Hewan",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag(HewanTestTags.DETAIL_BACK_BUTTON)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_back),
                            contentDescription = "Kembali"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !uiState.isLoading && !uiState.isRefreshing && !uiState.isDeleting,
                        modifier = Modifier.testTag(HewanTestTags.DETAIL_REFRESH_BUTTON)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_refresh),
                            contentDescription = "Muat ulang detail",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            uiState.successMessage?.let { message ->
                HewanSuccessBanner(message = message)
            }

            uiState.errorMessage?.let { message ->
                if (!uiState.isNotFound) {
                    HewanErrorBanner(
                        message = message,
                        bannerTestTag = HewanTestTags.DETAIL_ERROR_BANNER,
                        retryTestTag = HewanTestTags.DETAIL_RETRY_BUTTON,
                        onRetry = onRetry,
                        onDismiss = onDismissError
                    )
                }
            }

            when {
                uiState.isLoading && loadedHewan == null && uiState.errorMessage == null && !uiState.isNotFound -> {
                    HewanDetailSkeleton()
                }

                uiState.isNotFound -> {
                    HewanEmptyState(
                        title = "Data hewan tidak ditemukan",
                        subtitle = uiState.errorMessage
                            ?: "Hewan yang Anda cari mungkin sudah dihapus dari katalog.",
                        actionLabel = "Kembali ke Daftar",
                        onActionClick = onNavigateBack,
                        modifier = Modifier.testTag(HewanTestTags.DETAIL_NOT_FOUND_STATE)
                    )
                }

                loadedHewan != null -> {
                    HewanDetailHeroVisual(hewan = loadedHewan)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = loadedHewan.nama,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = HewanFormatters.formatRupiah(loadedHewan.harga),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            StatusBadge(status = loadedHewan.status)
                        }
                    }

                    HewanDetailInfoGrid(hewan = loadedHewan)

                    Spacer(modifier = Modifier.height(6.dp))

                    // Side-by-side semantic action buttons: Forest Green Edit + Red Destructive Hapus
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onEditClick,
                            enabled = canMutate,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag(HewanTestTags.DETAIL_EDIT_BUTTON)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_edit),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        Button(
                            onClick = { showDeleteDialog = true },
                            enabled = canMutate,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag(HewanTestTags.DETAIL_DELETE_BUTTON)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_delete),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Hapus",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Placeholder visual hero bernuansa peternakan alami karena kontrak API belum menyertakan foto hewan.
 */
@Composable
private fun HewanDetailHeroVisual(hewan: Hewan) {
    val sageColor = MaterialTheme.colorScheme.primaryContainer
    val secondaryGreen = MaterialTheme.colorScheme.secondary
    val primaryGreen = MaterialTheme.colorScheme.primary

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.secondaryContainer,
                            sageColor
                        )
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                val backHill = Path().apply {
                    moveTo(0f, h * 0.65f)
                    quadraticTo(w * 0.32f, h * 0.34f, w * 0.66f, h * 0.62f)
                    quadraticTo(w * 0.86f, h * 0.78f, w, h * 0.48f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path = backHill, color = secondaryGreen.copy(alpha = 0.35f))

                val frontHill = Path().apply {
                    moveTo(0f, h * 0.78f)
                    quadraticTo(w * 0.50f, h * 0.56f, w, h * 0.80f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path = frontHill, color = primaryGreen.copy(alpha = 0.75f))
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_ternakku_logo),
                    contentDescription = null,
                    modifier = Modifier.size(56.dp)
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ) {
                    Text(
                        text = hewan.jenis,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HewanDetailInfoGrid(hewan: Hewan) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DetailGridCell(
                    label = "Jenis",
                    value = hewan.jenis,
                    modifier = Modifier.weight(1f)
                )
                DetailGridCell(
                    label = "Tanggal Lahir",
                    value = HewanFormatters.formatDisplayDate(hewan.tanggalLahir),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DetailGridCell(
                    label = "ID Katalog",
                    value = "#${hewan.id}",
                    modifier = Modifier.weight(1f)
                )
                DetailGridCell(
                    label = "Status",
                    value = hewan.status.displayLabel,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DetailGridCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clip(RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HewanDetailContentPreview() {
    TernakKUTheme {
        HewanDetailContent(
            uiState = HewanDetailUiState(
                hewanId = 1,
                hewan = Hewan(
                    id = 1,
                    nama = "Sapi Limousin",
                    jenis = "Sapi",
                    tanggalLahir = "2023-05-15",
                    harga = 15_000_000,
                    status = StatusHewan.TERSEDIA
                )
            ),
            onNavigateBack = {},
            onRefresh = {},
            onRetry = {},
            onDismissError = {},
            onEditClick = {},
            onDeleteConfirm = {}
        )
    }
}

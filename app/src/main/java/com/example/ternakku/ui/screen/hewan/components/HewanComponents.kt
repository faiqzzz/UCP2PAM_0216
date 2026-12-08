package com.example.ternakku.ui.screen.hewan.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ternakku.R
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.ui.theme.WarningAmber
import com.example.ternakku.ui.theme.WarningAmberContainer
import com.example.ternakku.ui.theme.WarningAmberOnContainer

object HewanTestTags {
    // Hewan List Screen
    const val LIST_SEARCH_FIELD = "hewan_list_search_field"
    const val LIST_CLEAR_SEARCH_BUTTON = "hewan_list_clear_search_button"
    const val LIST_FILTER_ALL = "hewan_list_filter_all"
    const val LIST_FILTER_TERSEDIA = "hewan_list_filter_tersedia"
    const val LIST_FILTER_TERJUAL = "hewan_list_filter_terjual"
    const val LIST_ADD_FAB = "hewan_list_add_fab"
    const val LIST_REFRESH_BUTTON = "hewan_list_refresh_button"
    const val LIST_LOGOUT_BUTTON = "hewan_list_logout_button"
    const val LIST_LOADING_INDICATOR = "hewan_list_loading_indicator"
    const val LIST_EMPTY_STATE = "hewan_list_empty_state"
    const val LIST_ERROR_BANNER = "hewan_list_error_banner"
    const val LIST_RETRY_BUTTON = "hewan_list_retry_button"
    const val LIST_SUMMARY_BAR = "hewan_list_summary_bar"
    fun listItemCard(id: Int): String = "hewan_list_item_$id"

    // Hewan Detail Screen
    const val DETAIL_BACK_BUTTON = "hewan_detail_back_button"
    const val DETAIL_REFRESH_BUTTON = "hewan_detail_refresh_button"
    const val DETAIL_LOADING_INDICATOR = "hewan_detail_loading_indicator"
    const val DETAIL_ERROR_BANNER = "hewan_detail_error_banner"
    const val DETAIL_NOT_FOUND_STATE = "hewan_detail_not_found_state"
    const val DETAIL_EDIT_BUTTON = "hewan_detail_edit_button"
    const val DETAIL_DELETE_BUTTON = "hewan_detail_delete_button"
    const val DETAIL_RETRY_BUTTON = "hewan_detail_retry_button"

    // Delete Confirmation Dialog
    const val DELETE_DIALOG = "hewan_delete_dialog"
    const val DELETE_DIALOG_CONFIRM_BUTTON = "hewan_delete_dialog_confirm_button"
    const val DELETE_DIALOG_CANCEL_BUTTON = "hewan_delete_dialog_cancel_button"

    // Hewan Form (Create & Edit)
    const val FORM_BACK_BUTTON = "hewan_form_back_button"
    const val FORM_NAMA_FIELD = "hewan_form_nama_field"
    const val FORM_JENIS_FIELD = "hewan_form_jenis_field"
    const val FORM_HARGA_FIELD = "hewan_form_harga_field"
    const val FORM_TANGGAL_LAHIR_FIELD = "hewan_form_tanggal_lahir_field"
    const val FORM_DATE_PICKER_BUTTON = "hewan_form_date_picker_button"
    const val FORM_CLEAR_DATE_BUTTON = "hewan_form_clear_date_button"
    const val FORM_STATUS_TERSEDIA = "hewan_form_status_tersedia"
    const val FORM_STATUS_TERJUAL = "hewan_form_status_terjual"
    const val FORM_SUBMIT_BUTTON = "hewan_form_submit_button"
    const val FORM_LOADING_INDICATOR = "hewan_form_loading_indicator"
    const val FORM_INITIAL_LOAD_RETRY_BUTTON = "hewan_form_initial_load_retry_button"
    const val FORM_ERROR_BANNER = "hewan_form_error_banner"
}

@Composable
fun StatusBadge(
    status: StatusHewan,
    modifier: Modifier = Modifier
) {
    val containerColor = when (status) {
        StatusHewan.TERSEDIA -> MaterialTheme.colorScheme.primaryContainer
        StatusHewan.TERJUAL -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = when (status) {
        StatusHewan.TERSEDIA -> MaterialTheme.colorScheme.onPrimaryContainer
        StatusHewan.TERJUAL -> MaterialTheme.colorScheme.onTertiaryContainer
    }
    val dotColor = when (status) {
        StatusHewan.TERSEDIA -> MaterialTheme.colorScheme.primary
        StatusHewan.TERJUAL -> MaterialTheme.colorScheme.tertiary
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = status.displayLabel,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor
            )
        }
    }
}

@Composable
fun HewanSummaryBar(
    totalCount: Int,
    tersediaCount: Int,
    terjualCount: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag(HewanTestTags.LIST_SUMMARY_BAR),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SummaryMetricTile(
            label = "Total Hewan",
            value = totalCount.toString(),
            accentColor = MaterialTheme.colorScheme.primary,
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.weight(1f)
        )
        SummaryMetricTile(
            label = "Tersedia",
            value = tersediaCount.toString(),
            accentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.weight(1f)
        )
        SummaryMetricTile(
            label = "Terjual",
            value = terjualCount.toString(),
            accentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Placeholder visual pastoral bernuansa alami untuk kartu hewan ketika backend
 * belum menyediakan URL foto hewan.
 */
@Composable
fun HewanThumbnailPlaceholder(
    jenis: String,
    status: StatusHewan,
    modifier: Modifier = Modifier
) {
    val topColor = when (status) {
        StatusHewan.TERSEDIA -> MaterialTheme.colorScheme.secondaryContainer
        StatusHewan.TERJUAL -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val hillColor = when (status) {
        StatusHewan.TERSEDIA -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        StatusHewan.TERJUAL -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
    }
    val accentColor = when (status) {
        StatusHewan.TERSEDIA -> MaterialTheme.colorScheme.primary
        StatusHewan.TERJUAL -> MaterialTheme.colorScheme.tertiary
    }
    val emblemText = jenis
        .trim()
        .take(2)
        .uppercase()
        .ifEmpty { "TK" }

    Box(
        modifier = modifier
            .size(width = 76.dp, height = 72.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(topColor, MaterialTheme.colorScheme.surfaceVariant)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val hillPath = Path().apply {
                moveTo(0f, h * 0.68f)
                quadraticTo(w * 0.45f, h * 0.44f, w, h * 0.72f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(path = hillPath, color = hillColor)
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
        ) {
            Text(
                text = emblemText,
                style = MaterialTheme.typography.titleSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
fun HewanCard(
    hewan: Hewan,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val subtitleText = if (!hewan.tanggalLahir.isNullOrBlank()) {
        "${hewan.jenis} · ${HewanFormatters.formatDisplayDate(hewan.tanggalLahir)}"
    } else {
        hewan.jenis
    }

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag(HewanTestTags.listItemCard(hewan.id)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HewanThumbnailPlaceholder(
                jenis = hewan.jenis,
                status = hewan.status
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = hewan.nama,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = HewanFormatters.formatRupiah(hewan.harga),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    StatusBadge(status = hewan.status)
                }
            }
        }
    }
}

@Composable
fun HewanErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
    bannerTestTag: String? = null,
    retryTestTag: String? = null,
    onRetry: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    val resolvedModifier = if (bannerTestTag != null) {
        modifier
            .fillMaxWidth()
            .testTag(bannerTestTag)
    } else {
        modifier.fillMaxWidth()
    }

    Surface(
        modifier = resolvedModifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_warning),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            if (onRetry != null || onDismiss != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (onDismiss != null) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = "Tutup",
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                    if (onRetry != null) {
                        val btnModifier = if (retryTestTag != null) {
                            Modifier.testTag(retryTestTag)
                        } else {
                            Modifier
                        }
                        TextButton(
                            onClick = onRetry,
                            modifier = btnModifier
                        ) {
                            Text(
                                text = "Coba Lagi",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HewanSuccessBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_check),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
fun HewanWarningBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = WarningAmberContainer,
        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_warning),
                contentDescription = null,
                tint = WarningAmberOnContainer,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = WarningAmberOnContainer
            )
        }
    }
}

@Composable
fun HewanEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}

/**
 * Dialog konfirmasi penghapusan hewan dengan warna semantik:
 * - Ikon peringatan merah.
 * - Menyebutkan nama hewan secara eksplisit.
 * - Tombol "Batal" bernuansa netral.
 * - Tombol "Ya, Hapus" berwarna merah destruktif dengan loading state anti double-submit.
 */
@Composable
fun DeleteHewanConfirmationDialog(
    hewanNama: String,
    isDeleting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {
            if (!isDeleting) {
                onDismiss()
            }
        },
        modifier = Modifier.testTag(HewanTestTags.DELETE_DIALOG),
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                painter = painterResource(id = R.drawable.ic_warning),
                contentDescription = "Peringatan hapus data",
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = "Hapus Data Hewan?",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "Apakah Anda yakin ingin menghapus \"$hewanNama\" dari katalog TernakKU? Tindakan ini tidak dapat dibatalkan.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isDeleting,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag(HewanTestTags.DELETE_DIALOG_CONFIRM_BUTTON)
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Menghapus...")
                } else {
                    Text(text = "Ya, Hapus")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag(HewanTestTags.DELETE_DIALOG_CANCEL_BUTTON)
            ) {
                Text(text = "Batal")
            }
        }
    )
}

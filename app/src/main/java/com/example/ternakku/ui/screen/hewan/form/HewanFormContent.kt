package com.example.ternakku.ui.screen.hewan.form

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ternakku.R
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.domain.util.DateUtils
import com.example.ternakku.ui.components.HewanFormSkeleton
import com.example.ternakku.ui.screen.hewan.components.HewanEmptyState
import com.example.ternakku.ui.screen.hewan.components.HewanErrorBanner
import com.example.ternakku.ui.screen.hewan.components.HewanTestTags
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HewanFormContent(
    uiState: HewanFormUiState,
    title: String,
    submitButtonText: String,
    onNavigateBack: () -> Unit,
    onNamaChange: (String) -> Unit,
    onJenisChange: (String) -> Unit,
    onHargaChange: (String) -> Unit,
    onTanggalLahirChange: (String) -> Unit,
    onClearTanggalLahir: () -> Unit,
    onStatusChange: (StatusHewan) -> Unit,
    onSubmit: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
    onRetryInitialLoad: (() -> Unit)? = null
) {
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    var showDatePicker by remember { mutableStateOf(false) }

    val isEditMissingInitialData = uiState.mode == HewanFormMode.EDIT &&
        !uiState.isLoadingInitialData &&
        !uiState.isInitialDataLoaded

    val isFormEditable = !uiState.isSubmitting &&
        !uiState.isLoadingInitialData &&
        !isEditMissingInitialData

    if (showDatePicker) {
        val today = remember { LocalDate.now() }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.isoDateToUtcMillis(uiState.tanggalLahirInput),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val selectedDate = Instant.ofEpochMilli(utcTimeMillis)
                        .atZone(ZoneOffset.UTC)
                        .toLocalDate()
                    return !selectedDate.isAfter(today)
                }

                override fun isSelectableYear(year: Int): Boolean {
                    return year <= today.year
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val formatted = DateUtils.utcMillisToIsoDate(
                            datePickerState.selectedDateMillis
                        )
                        if (formatted != null) {
                            onTanggalLahirChange(formatted)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(text = "Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(
                        text = "Batal",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        enabled = !uiState.isSubmitting,
                        modifier = Modifier.testTag(HewanTestTags.FORM_BACK_BUTTON)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_back),
                            contentDescription = "Kembali"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when {
                uiState.isLoadingInitialData && uiState.errorMessage == null -> {
                    HewanFormSkeleton()
                }

                isEditMissingInitialData -> {
                    uiState.errorMessage?.let { message ->
                        HewanErrorBanner(
                            message = message,
                            bannerTestTag = HewanTestTags.FORM_ERROR_BANNER,
                            retryTestTag = HewanTestTags.FORM_INITIAL_LOAD_RETRY_BUTTON,
                            onRetry = onRetryInitialLoad,
                            onDismiss = onDismissError
                        )
                    }
                    HewanEmptyState(
                        title = "Data awal belum tersedia",
                        subtitle = "Muat ulang data hewan terlebih dahulu sebelum menyimpan perubahan.",
                        actionLabel = if (onRetryInitialLoad != null) "Muat Ulang" else null,
                        onActionClick = onRetryInitialLoad
                    )
                }

                else -> {
                    uiState.errorMessage?.let { message ->
                        HewanErrorBanner(
                            message = message,
                            bannerTestTag = HewanTestTags.FORM_ERROR_BANNER,
                            onDismiss = onDismissError
                        )
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            FormLabeledField(label = "Nama Hewan") {
                                OutlinedTextField(
                                    value = uiState.nama,
                                    onValueChange = onNamaChange,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag(HewanTestTags.FORM_NAMA_FIELD),
                                    enabled = isFormEditable,
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = formTextFieldColors(),
                                    placeholder = { Text(text = "Contoh: Sapi Limousin") },
                                    isError = uiState.namaError != null,
                                    supportingText = uiState.namaError?.let { error ->
                                        { Text(text = error, color = MaterialTheme.colorScheme.error) }
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Text,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                    )
                                )
                            }

                            FormLabeledField(label = "Jenis Hewan") {
                                OutlinedTextField(
                                    value = uiState.jenis,
                                    onValueChange = onJenisChange,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag(HewanTestTags.FORM_JENIS_FIELD),
                                    enabled = isFormEditable,
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = formTextFieldColors(),
                                    placeholder = { Text(text = "Contoh: Sapi, Kambing, Domba") },
                                    isError = uiState.jenisError != null,
                                    supportingText = uiState.jenisError?.let { error ->
                                        { Text(text = error, color = MaterialTheme.colorScheme.error) }
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Text,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                    )
                                )
                            }

                            FormLabeledField(label = "Harga (Rupiah)") {
                                OutlinedTextField(
                                    value = uiState.hargaInput,
                                    onValueChange = onHargaChange,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag(HewanTestTags.FORM_HARGA_FIELD),
                                    enabled = isFormEditable,
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = formTextFieldColors(),
                                    placeholder = { Text(text = "Contoh: 15000000") },
                                    prefix = { Text(text = "Rp ") },
                                    isError = uiState.hargaError != null,
                                    supportingText = uiState.hargaError?.let { error ->
                                        { Text(text = error, color = MaterialTheme.colorScheme.error) }
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                    )
                                )
                            }

                            FormLabeledField(label = "Tanggal Lahir (Opsional)") {
                                OutlinedTextField(
                                    value = uiState.tanggalLahirInput,
                                    onValueChange = onTanggalLahirChange,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag(HewanTestTags.FORM_TANGGAL_LAHIR_FIELD),
                                    enabled = isFormEditable,
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = formTextFieldColors(),
                                    placeholder = { Text(text = "YYYY-MM-DD") },
                                    isError = uiState.tanggalLahirError != null,
                                    supportingText = when {
                                        uiState.tanggalLahirError != null -> {
                                            {
                                                Text(
                                                    text = uiState.tanggalLahirError,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                        else -> {
                                            {
                                                Text(
                                                    text = "Format YYYY-MM-DD atau pilih lewat kalender",
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    },
                                    trailingIcon = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (uiState.tanggalLahirInput.isNotEmpty() && isFormEditable) {
                                                IconButton(
                                                    onClick = onClearTanggalLahir,
                                                    modifier = Modifier.testTag(
                                                        HewanTestTags.FORM_CLEAR_DATE_BUTTON
                                                    )
                                                ) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.ic_clear),
                                                        contentDescription = "Kosongkan tanggal lahir"
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { showDatePicker = true },
                                                enabled = isFormEditable,
                                                modifier = Modifier.testTag(
                                                    HewanTestTags.FORM_DATE_PICKER_BUTTON
                                                )
                                            ) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.ic_calendar),
                                                    contentDescription = "Pilih tanggal lahir",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Ascii,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { focusManager.clearFocus() }
                                    )
                                )
                            }

                            FormLabeledField(label = "Status") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    StatusOptionChip(
                                        status = StatusHewan.TERSEDIA,
                                        selected = uiState.status == StatusHewan.TERSEDIA,
                                        enabled = isFormEditable,
                                        onClick = { onStatusChange(StatusHewan.TERSEDIA) },
                                        testTag = HewanTestTags.FORM_STATUS_TERSEDIA,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusOptionChip(
                                        status = StatusHewan.TERJUAL,
                                        selected = uiState.status == StatusHewan.TERJUAL,
                                        enabled = isFormEditable,
                                        onClick = { onStatusChange(StatusHewan.TERJUAL) },
                                        testTag = HewanTestTags.FORM_STATUS_TERJUAL,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                uiState.statusError?.let { error ->
                                    Text(
                                        text = error,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            onSubmit()
                        },
                        enabled = isFormEditable,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag(HewanTestTags.FORM_SUBMIT_BUTTON)
                    ) {
                        if (uiState.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(20.dp)
                                    .testTag(HewanTestTags.FORM_LOADING_INDICATOR),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Menyimpan...",
                                style = MaterialTheme.typography.labelLarge
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_save),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = submitButtonText,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormLabeledField(
    label: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
        content()
    }
}

@Composable
private fun formTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
)

@Composable
private fun StatusOptionChip(
    status: StatusHewan,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val selectedContainer = when (status) {
        StatusHewan.TERSEDIA -> MaterialTheme.colorScheme.primary
        StatusHewan.TERJUAL -> MaterialTheme.colorScheme.tertiary
    }
    val selectedContent = when (status) {
        StatusHewan.TERSEDIA -> MaterialTheme.colorScheme.onPrimary
        StatusHewan.TERJUAL -> MaterialTheme.colorScheme.onTertiary
    }

    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        leadingIcon = if (selected) {
            {
                Icon(
                    painter = painterResource(id = R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            null
        },
        label = {
            Text(
                text = status.displayLabel,
                style = MaterialTheme.typography.labelLarge
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = selectedContainer,
            selectedLabelColor = selectedContent,
            selectedLeadingIconColor = selectedContent,
            containerColor = MaterialTheme.colorScheme.background,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}

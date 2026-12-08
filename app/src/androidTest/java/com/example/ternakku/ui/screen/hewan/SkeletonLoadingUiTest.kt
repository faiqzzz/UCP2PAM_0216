package com.example.ternakku.ui.screen.hewan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.ui.components.SkeletonTestTags
import com.example.ternakku.ui.screen.hewan.components.HewanTestTags
import com.example.ternakku.ui.screen.hewan.detail.HewanDetailContent
import com.example.ternakku.ui.screen.hewan.detail.HewanDetailUiState
import com.example.ternakku.ui.screen.hewan.form.HewanFormContent
import com.example.ternakku.ui.screen.hewan.form.HewanFormMode
import com.example.ternakku.ui.screen.hewan.form.HewanFormUiState
import com.example.ternakku.ui.screen.hewan.list.HewanListContent
import com.example.ternakku.ui.screen.hewan.list.HewanListUiState
import com.example.ternakku.ui.theme.TernakKUTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SkeletonLoadingUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun hewanListContent_showsSkeletonOnInitialLoadKeepsDataOnRefreshAndHidesOnError() {
        val sample = listOf(
            Hewan(
                id = 1,
                nama = "Sapi Limosin",
                jenis = "Sapi",
                tanggalLahir = "2023-05-15",
                harga = 25_000_000,
                status = StatusHewan.TERSEDIA
            )
        )
        var uiState by mutableStateOf(
            HewanListUiState(isLoading = true, allItems = emptyList(), filteredItems = emptyList())
        )

        composeRule.setContent {
            TernakKUTheme {
                HewanListContent(
                    uiState = uiState,
                    onSearchQueryChange = {},
                    onStatusFilterChange = {},
                    onClearFilters = {},
                    onRefresh = {},
                    onRetry = {},
                    onDismissError = {},
                    onHewanClick = {},
                    onAddHewanClick = {}
                )
            }
        }

        // Initial loading -> skeleton tampil
        composeRule.onNodeWithTag(SkeletonTestTags.HEWAN_LIST_SKELETON).assertIsDisplayed()

        // Refresh dengan data lama -> data lama tetap tampil, skeleton tidak muncul
        uiState = HewanListUiState(
            isLoading = false,
            isRefreshing = true,
            hasLoaded = true,
            allItems = sample,
            filteredItems = sample
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(SkeletonTestTags.HEWAN_LIST_SKELETON).assertDoesNotExist()
        composeRule.onNodeWithText("Sapi Limosin").assertIsDisplayed()

        // Error state -> error banner tampil, skeleton tidak muncul bersamaan
        uiState = HewanListUiState(
            isLoading = true,
            allItems = emptyList(),
            filteredItems = emptyList(),
            errorMessage = "Koneksi gagal."
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(HewanTestTags.LIST_ERROR_BANNER).assertIsDisplayed()
        composeRule.onNodeWithTag(SkeletonTestTags.HEWAN_LIST_SKELETON).assertDoesNotExist()
    }

    @Test
    fun hewanDetailContent_showsSkeletonOnInitialLoadAndHidesWhenErrorPresent() {
        var uiState by mutableStateOf(
            HewanDetailUiState(hewanId = 1, isLoading = true, hewan = null)
        )

        composeRule.setContent {
            TernakKUTheme {
                HewanDetailContent(
                    uiState = uiState,
                    onNavigateBack = {},
                    onRefresh = {},
                    onRetry = {},
                    onDismissError = {},
                    onEditClick = {},
                    onDeleteConfirm = {}
                )
            }
        }

        composeRule.onNodeWithTag(SkeletonTestTags.HEWAN_DETAIL_SKELETON).assertIsDisplayed()

        uiState = HewanDetailUiState(
            hewanId = 1,
            isLoading = true,
            hewan = null,
            errorMessage = "Gagal mengambil detail."
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(HewanTestTags.DETAIL_ERROR_BANNER).assertIsDisplayed()
        composeRule.onNodeWithTag(SkeletonTestTags.HEWAN_DETAIL_SKELETON).assertDoesNotExist()
    }

    @Test
    fun editHewanFormContent_showsSkeletonWhileInitialDataLoadingAndHidesSubmitButton() {
        composeRule.setContent {
            TernakKUTheme {
                HewanFormContent(
                    uiState = HewanFormUiState(
                        mode = HewanFormMode.EDIT,
                        editingId = 5,
                        isLoadingInitialData = true,
                        isInitialDataLoaded = false
                    ),
                    title = "Edit Hewan",
                    submitButtonText = "Simpan Perubahan",
                    onNavigateBack = {},
                    onNamaChange = {},
                    onJenisChange = {},
                    onHargaChange = {},
                    onTanggalLahirChange = {},
                    onClearTanggalLahir = {},
                    onStatusChange = {},
                    onSubmit = {},
                    onDismissError = {}
                )
            }
        }

        composeRule.onNodeWithTag(SkeletonTestTags.HEWAN_FORM_SKELETON).assertIsDisplayed()
        composeRule.onNodeWithTag(HewanTestTags.FORM_SUBMIT_BUTTON).assertDoesNotExist()
    }
}

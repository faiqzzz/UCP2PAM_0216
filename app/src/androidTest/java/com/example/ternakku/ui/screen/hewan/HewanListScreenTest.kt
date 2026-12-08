package com.example.ternakku.ui.screen.hewan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.ui.screen.hewan.components.HewanTestTags
import com.example.ternakku.ui.screen.hewan.list.HewanListScreen
import com.example.ternakku.ui.screen.hewan.list.HewanListViewModel
import com.example.ternakku.ui.theme.TernakKUTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HewanListScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleHewan = listOf(
        Hewan(
            id = 10,
            nama = "Sapi Limosin Unggul",
            jenis = "Sapi",
            tanggalLahir = "2023-05-15",
            harga = 25_000_000,
            status = StatusHewan.TERSEDIA
        ),
        Hewan(
            id = 11,
            nama = "Domba Garut Super",
            jenis = "Domba",
            tanggalLahir = "2024-01-10",
            harga = 4_500_000,
            status = StatusHewan.TERJUAL
        )
    )

    @Test
    fun hewanListScreen_displaysItemsFiltersBySearchAndStatusAndTriggersCallbacks() {
        val repository = FakeHewanUiRepository(initialItems = sampleHewan)
        val viewModel = HewanListViewModel(hewanRepository = repository)
        var clickedHewanId: Int? = null
        var addClicked = false

        composeRule.setContent {
            TernakKUTheme {
                HewanListScreen(
                    hewanListViewModel = viewModel,
                    onHewanClick = { clickedHewanId = it },
                    onAddHewanClick = { addClicked = true }
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.listItemCard(10))
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(HewanTestTags.LIST_SUMMARY_BAR).assertIsDisplayed()
        composeRule.onNodeWithText("Sapi Limosin Unggul").assertIsDisplayed()
        composeRule.onNodeWithText("Domba Garut Super").assertIsDisplayed()

        // Filter status Terjual -> hanya Domba Garut Super yang tampil
        composeRule.onNodeWithTag(HewanTestTags.LIST_FILTER_TERJUAL).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(HewanTestTags.listItemCard(11)).assertIsDisplayed()
        composeRule.onNodeWithTag(HewanTestTags.listItemCard(10)).assertDoesNotExist()

        // Kembali ke Semua lalu cari "Limosin"
        composeRule.onNodeWithTag(HewanTestTags.LIST_FILTER_ALL).performClick()
        composeRule.onNodeWithTag(HewanTestTags.LIST_SEARCH_FIELD).performTextInput("Limosin")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(HewanTestTags.listItemCard(10)).assertIsDisplayed()
        composeRule.onNodeWithTag(HewanTestTags.listItemCard(11)).assertDoesNotExist()

        // Klik item & FAB
        composeRule.onNodeWithTag(HewanTestTags.listItemCard(10)).performClick()
        composeRule.onNodeWithTag(HewanTestTags.LIST_ADD_FAB).performClick()

        assertEquals(10, clickedHewanId)
        assertTrue(addClicked)
    }

    @Test
    fun hewanListScreen_displaysErrorBannerAndRetriesSuccessfully() {
        val repository = FakeHewanUiRepository(initialItems = sampleHewan).apply {
            getAllError = ApiResult.Error(message = "Gagal memuat katalog ternak.")
        }
        val viewModel = HewanListViewModel(hewanRepository = repository)

        composeRule.setContent {
            TernakKUTheme {
                HewanListScreen(
                    hewanListViewModel = viewModel,
                    onHewanClick = {},
                    onAddHewanClick = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.LIST_ERROR_BANNER)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Gagal memuat katalog ternak.").assertIsDisplayed()

        // Pulihkan repository lalu klik Coba Lagi
        repository.getAllError = null
        composeRule.onNodeWithTag(HewanTestTags.LIST_RETRY_BUTTON).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.listItemCard(10))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Sapi Limosin Unggul").assertIsDisplayed()
    }
}

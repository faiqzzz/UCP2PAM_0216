package com.example.ternakku.ui.screen.hewan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.ui.screen.hewan.components.HewanTestTags
import com.example.ternakku.ui.screen.hewan.detail.HewanDetailScreen
import com.example.ternakku.ui.screen.hewan.detail.HewanDetailViewModel
import com.example.ternakku.ui.theme.TernakKUTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HewanDetailScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val targetHewan = Hewan(
        id = 21,
        nama = "Kambing Etawa Perah",
        jenis = "Kambing",
        tanggalLahir = "2023-08-20",
        harga = 6_250_000,
        status = StatusHewan.TERSEDIA
    )

    @Test
    fun hewanDetailScreen_displaysDetailHandlesEditAndDeleteConfirmationDialog() {
        val repository = FakeHewanUiRepository(initialItems = listOf(targetHewan))
        val viewModel = HewanDetailViewModel(hewanRepository = repository)
        var editClickedId: Int? = null
        var deleteSuccessCalled = false

        composeRule.setContent {
            TernakKUTheme {
                HewanDetailScreen(
                    hewanId = 21,
                    hewanDetailViewModel = viewModel,
                    onNavigateBack = {},
                    onEditClick = { editClickedId = it },
                    onDeleteSuccess = { deleteSuccessCalled = true }
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.DETAIL_EDIT_BUTTON)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Rp 6.250.000").assertIsDisplayed()
        composeRule.onNodeWithText("20 Agu 2023").assertIsDisplayed()

        // Klik Edit
        composeRule.onNodeWithTag(HewanTestTags.DETAIL_EDIT_BUTTON)
            .performScrollTo()
            .performClick()
        assertEquals(21, editClickedId)

        // Buka dialog hapus lalu batalkan
        composeRule.onNodeWithTag(HewanTestTags.DETAIL_DELETE_BUTTON)
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(HewanTestTags.DELETE_DIALOG).assertIsDisplayed()
        composeRule.onNodeWithText("Ya, Hapus").assertIsDisplayed()
        composeRule.onNodeWithText("Batal").assertIsDisplayed()
        composeRule.onNodeWithTag(HewanTestTags.DELETE_DIALOG_CANCEL_BUTTON).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(HewanTestTags.DELETE_DIALOG).assertDoesNotExist()
        assertTrue(repository.deletedIds.isEmpty())

        // Buka dialog hapus lagi lalu konfirmasi
        composeRule.onNodeWithTag(HewanTestTags.DETAIL_DELETE_BUTTON)
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(HewanTestTags.DELETE_DIALOG_CONFIRM_BUTTON).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) { deleteSuccessCalled }
        assertEquals(listOf(21), repository.deletedIds)
    }

    @Test
    fun hewanDetailScreen_displaysNotFoundStateWhenRecordMissing() {
        val repository = FakeHewanUiRepository(initialItems = emptyList())
        val viewModel = HewanDetailViewModel(hewanRepository = repository)

        composeRule.setContent {
            TernakKUTheme {
                HewanDetailScreen(
                    hewanId = 999,
                    hewanDetailViewModel = viewModel,
                    onNavigateBack = {},
                    onEditClick = {},
                    onDeleteSuccess = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.DETAIL_NOT_FOUND_STATE)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Data hewan tidak ditemukan").assertIsDisplayed()
        composeRule.onNodeWithTag(HewanTestTags.DETAIL_DELETE_BUTTON).assertDoesNotExist()
    }
}

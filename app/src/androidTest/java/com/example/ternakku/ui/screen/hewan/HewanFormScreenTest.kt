package com.example.ternakku.ui.screen.hewan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.ui.screen.hewan.components.HewanTestTags
import com.example.ternakku.ui.screen.hewan.form.CreateHewanScreen
import com.example.ternakku.ui.screen.hewan.form.EditHewanScreen
import com.example.ternakku.ui.screen.hewan.form.HewanFormViewModel
import com.example.ternakku.ui.theme.TernakKUTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HewanFormScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun createHewanScreen_validatesEmptyInputAndSubmitsValidRecord() {
        val repository = FakeHewanUiRepository()
        val viewModel = HewanFormViewModel(hewanRepository = repository)
        var createdHewan: Hewan? = null

        composeRule.setContent {
            TernakKUTheme {
                CreateHewanScreen(
                    hewanFormViewModel = viewModel,
                    onNavigateBack = {},
                    onCreateSuccess = { createdHewan = it }
                )
            }
        }

        // Submit kosong -> memicu validasi lokal dan tidak memanggil repository
        composeRule.onNodeWithTag(HewanTestTags.FORM_SUBMIT_BUTTON)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(repository.createdInputs.isEmpty())

        // Isi seluruh field dengan data valid
        composeRule.onNodeWithTag(HewanTestTags.FORM_NAMA_FIELD)
            .performScrollTo()
            .performTextInput("Sapi Brahman")
        composeRule.onNodeWithTag(HewanTestTags.FORM_JENIS_FIELD)
            .performScrollTo()
            .performTextInput("Sapi")
        composeRule.onNodeWithTag(HewanTestTags.FORM_HARGA_FIELD)
            .performScrollTo()
            .performTextInput("19500000")
        composeRule.onNodeWithTag(HewanTestTags.FORM_TANGGAL_LAHIR_FIELD)
            .performScrollTo()
            .performTextInput("2023-11-05")
        composeRule.onNodeWithTag(HewanTestTags.FORM_STATUS_TERJUAL)
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag(HewanTestTags.FORM_SUBMIT_BUTTON)
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) { createdHewan != null }

        assertNotNull(createdHewan)
        assertEquals("Sapi Brahman", createdHewan?.nama)
        assertEquals(StatusHewan.TERJUAL, createdHewan?.status)
        assertEquals(1, repository.createdInputs.size)
    }

    @Test
    fun editHewanScreen_loadsExistingDataAndSubmitsUpdate() {
        val existing = Hewan(
            id = 30,
            nama = "Domba Texel",
            jenis = "Domba",
            tanggalLahir = "2024-02-14",
            harga = 3_800_000,
            status = StatusHewan.TERSEDIA
        )
        val repository = FakeHewanUiRepository(initialItems = listOf(existing))
        val viewModel = HewanFormViewModel(hewanRepository = repository)
        var updatedHewan: Hewan? = null

        composeRule.setContent {
            TernakKUTheme {
                EditHewanScreen(
                    hewanId = 30,
                    hewanFormViewModel = viewModel,
                    onNavigateBack = {},
                    onEditSuccess = { updatedHewan = it }
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.FORM_NAMA_FIELD)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(HewanTestTags.FORM_NAMA_FIELD)
            .assertTextContains("Domba Texel")

        // Ubah nama & status lalu simpan perubahan
        composeRule.onNodeWithTag(HewanTestTags.FORM_NAMA_FIELD)
            .performScrollTo()
            .performTextClearance()
        composeRule.onNodeWithTag(HewanTestTags.FORM_NAMA_FIELD)
            .performTextInput("Domba Texel Jumbo")
        composeRule.onNodeWithTag(HewanTestTags.FORM_STATUS_TERJUAL)
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag(HewanTestTags.FORM_SUBMIT_BUTTON)
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) { updatedHewan != null }

        assertEquals(30, updatedHewan?.id)
        assertEquals("Domba Texel Jumbo", updatedHewan?.nama)
        assertEquals(StatusHewan.TERJUAL, updatedHewan?.status)
        assertEquals(1, repository.updatedPairs.size)
    }

    @Test
    fun editHewanScreen_blocksFormWhenInitialLoadFailsAndAllowsRetry() {
        val existing = Hewan(
            id = 31,
            nama = "Kambing Boer",
            jenis = "Kambing",
            tanggalLahir = null,
            harga = 5_000_000,
            status = StatusHewan.TERSEDIA
        )
        val repository = FakeHewanUiRepository(initialItems = listOf(existing)).apply {
            getByIdError = ApiResult.Error(message = "Gagal memuat data awal hewan.")
        }
        val viewModel = HewanFormViewModel(hewanRepository = repository)

        composeRule.setContent {
            TernakKUTheme {
                EditHewanScreen(
                    hewanId = 31,
                    hewanFormViewModel = viewModel,
                    onNavigateBack = {},
                    onEditSuccess = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.FORM_ERROR_BANNER)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Gagal memuat data awal hewan.").assertIsDisplayed()
        composeRule.onNodeWithTag(HewanTestTags.FORM_SUBMIT_BUTTON).assertDoesNotExist()

        // Pulihkan repository lalu klik Coba Lagi
        repository.getByIdError = null
        composeRule.onNodeWithTag(HewanTestTags.FORM_INITIAL_LOAD_RETRY_BUTTON).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.FORM_NAMA_FIELD)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(HewanTestTags.FORM_NAMA_FIELD)
            .assertTextContains("Kambing Boer")
    }
}

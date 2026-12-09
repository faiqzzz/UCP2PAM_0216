package com.example.ternakku.ui.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Account
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.domain.repository.AuthRepository
import com.example.ternakku.domain.repository.HewanRepository
import com.example.ternakku.domain.validation.ValidatedHewanData
import com.example.ternakku.ui.screen.auth.AuthViewModel
import com.example.ternakku.ui.screen.auth.components.AuthTestTags
import com.example.ternakku.ui.screen.hewan.components.HewanTestTags
import com.example.ternakku.ui.screen.hewan.detail.HewanDetailViewModel
import com.example.ternakku.ui.screen.hewan.form.HewanFormViewModel
import com.example.ternakku.ui.screen.hewan.list.HewanListViewModel
import com.example.ternakku.ui.theme.TernakKUTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class TernakKUNavHostTest {

    @get:Rule
    val composeRule = createComposeRule()

    // =========================================================================
    // 1. Session Gate Tests
    // =========================================================================

    @Test
    fun sessionGate_showsCheckingScreenThenNavigatesToLoginWhenUnauthenticated() {
        val checkingGate = CompletableDeferred<Boolean>()
        val authRepo = FakeNavAuthRepository(initialSessionDeferred = checkingGate)
        val hewanRepo = FakeNavHewanRepository()
        lateinit var navController: NavHostController

        composeRule.setContent {
            navController = rememberNavController()
            TernakKUTheme {
                TernakKUNavHost(
                    viewModelFactory = createTestFactory(authRepo, hewanRepo),
                    navController = navController
                )
            }
        }

        // Saat CHECKING, SessionCheckingScreen tampil dan Login belum dirender
        composeRule.onNodeWithTag(NavigationTestTags.SESSION_CHECKING_SCREEN).assertIsDisplayed()
        composeRule.onNodeWithTag(AuthTestTags.LOGIN_EMAIL_FIELD).assertDoesNotExist()

        // Selesaikan pemeriksaan sesi sebagai UNAUTHENTICATED
        checkingGate.complete(false)

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(AuthTestTags.LOGIN_EMAIL_FIELD)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(NavigationTestTags.SESSION_CHECKING_SCREEN).assertDoesNotExist()
        assertEquals(TernakKURoutes.LOGIN, currentRouteOf(navController))
    }

    @Test
    fun sessionGate_navigatesDirectlyToHewanListWhenAuthenticated() {
        val authRepo = FakeNavAuthRepository(
            initialToken = "valid-session-token",
            initialAccount = Account(id = "acc-1", username = "peternak", email = "p@ternakku.local")
        )
        val hewanRepo = FakeNavHewanRepository(
            initialItems = listOf(sampleHewan(id = 1, nama = "Sapi Limosin"))
        )
        lateinit var navController: NavHostController

        composeRule.setContent {
            navController = rememberNavController()
            TernakKUTheme {
                TernakKUNavHost(
                    viewModelFactory = createTestFactory(authRepo, hewanRepo),
                    navController = navController
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.listItemCard(1))
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(AuthTestTags.LOGIN_EMAIL_FIELD).assertDoesNotExist()
        assertEquals(TernakKURoutes.HEWAN_LIST, currentRouteOf(navController))
    }

    @Test
    fun loginFailure_staysOnLoginAndOnlyNavigatesToHewanListAfterValidLogin() {
        val authRepo = FakeNavAuthRepository(
            loginHandler = { _, _ -> ApiResult.Error(message = "Email atau password salah.", httpCode = 401) }
        )
        val hewanRepo = FakeNavHewanRepository(
            initialItems = listOf(sampleHewan(id = 2, nama = "Domba Garut"))
        )
        lateinit var navController: NavHostController

        composeRule.setContent {
            navController = rememberNavController()
            TernakKUTheme {
                TernakKUNavHost(
                    viewModelFactory = createTestFactory(authRepo, hewanRepo),
                    navController = navController
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(AuthTestTags.LOGIN_EMAIL_FIELD)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(AuthTestTags.LOGIN_EMAIL_FIELD)
            .performScrollTo()
            .performTextInput("peternak@ternakku.local")
        composeRule.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD_FIELD)
            .performScrollTo()
            .performTextInput("WrongPass123")
        composeRule.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT_BUTTON)
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(AuthTestTags.AUTH_ERROR_BANNER)
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Login gagal -> tetap di LOGIN
        composeRule.onNodeWithText("Email atau password salah.").assertIsDisplayed()
        assertEquals(TernakKURoutes.LOGIN, currentRouteOf(navController))

        // Login berhasil -> pindah ke HEWAN_LIST dan bersihkan back stack Login
        authRepo.loginHandler = { email, _ ->
            val account = Account(id = "acc-ok", username = "peternak", email = email)
            authRepo.setAuthenticated(token = "jwt-valid", account = account)
            ApiResult.Success(data = account, message = "Login berhasil")
        }
        composeRule.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT_BUTTON)
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.listItemCard(2))
                .fetchSemanticsNodes().isNotEmpty()
        }

        assertEquals(TernakKURoutes.HEWAN_LIST, currentRouteOf(navController))
        assertNull(previousRouteOf(navController))
    }

    // =========================================================================
    // 2. Authentication Navigation Tests
    // =========================================================================

    @Test
    fun authNavigation_loginToRegisterToLoginPrefillsEmailAndCleansBackStack() {
        val authRepo = FakeNavAuthRepository(
            registerHandler = { username, email, _ ->
                ApiResult.Success(
                    data = Account(id = "acc-new", username = username, email = email),
                    message = "Registrasi Berhasil"
                )
            }
        )
        val hewanRepo = FakeNavHewanRepository()
        lateinit var navController: NavHostController

        composeRule.setContent {
            navController = rememberNavController()
            TernakKUTheme {
                TernakKUNavHost(
                    viewModelFactory = createTestFactory(authRepo, hewanRepo),
                    navController = navController
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(AuthTestTags.LOGIN_NAVIGATE_REGISTER)
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Login -> Register
        composeRule.onNodeWithTag(AuthTestTags.LOGIN_NAVIGATE_REGISTER)
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(AuthTestTags.REGISTER_USERNAME_FIELD)
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(TernakKURoutes.REGISTER, currentRouteOf(navController))

        // Isi Register & submit
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_USERNAME_FIELD)
            .performScrollTo()
            .performTextInput("peternak_baru")
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_EMAIL_FIELD)
            .performScrollTo()
            .performTextInput("baru@ternakku.local")
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_PASSWORD_FIELD)
            .performScrollTo()
            .performTextInput("PasswordAman123")
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_SUBMIT_BUTTON)
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(AuthTestTags.AUTH_SUCCESS_BANNER)
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Register -> Login membawa prefilled email dan membersihkan Register dari back stack
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_NAVIGATE_LOGIN)
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(AuthTestTags.LOGIN_EMAIL_FIELD)
                .fetchSemanticsNodes().isNotEmpty()
        }

        assertEquals(TernakKURoutes.LOGIN, currentRouteOf(navController))
        composeRule.onNodeWithTag(AuthTestTags.LOGIN_EMAIL_FIELD)
            .assertTextContains("baru@ternakku.local")
        assertNull(previousRouteOf(navController))

        // Back dari Login tidak mengembalikan ke Register (back stack kosong -> keluar aplikasi)
        val popped = popBackStackOnUiThread(navController)
        assertFalse(popped)
        assertNull(currentRouteOf(navController))
    }

    @Test
    fun logout_navigatesToLoginAndPreventsBackToHewan() {
        val authRepo = FakeNavAuthRepository(
            initialToken = "active-token",
            initialAccount = Account(id = "acc-1", username = "peternak", email = "p@ternakku.local")
        )
        val hewanRepo = FakeNavHewanRepository(
            initialItems = listOf(sampleHewan(id = 5, nama = "Kambing Etawa"))
        )
        lateinit var navController: NavHostController

        composeRule.setContent {
            navController = rememberNavController()
            TernakKUTheme {
                TernakKUNavHost(
                    viewModelFactory = createTestFactory(authRepo, hewanRepo),
                    navController = navController
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.LIST_LOGOUT_BUTTON)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(HewanTestTags.LIST_LOGOUT_BUTTON).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(AuthTestTags.LOGIN_EMAIL_FIELD)
                .fetchSemanticsNodes().isNotEmpty()
        }

        assertEquals(1, authRepo.logoutCallCount.get())
        assertEquals(TernakKURoutes.LOGIN, currentRouteOf(navController))
        assertNull(previousRouteOf(navController))

        // Back setelah logout tidak membuka kembali halaman Hewan (back stack kosong -> keluar aplikasi)
        val popped = popBackStackOnUiThread(navController)
        assertFalse(popped)
        assertNull(currentRouteOf(navController))
    }

    // =========================================================================
    // 3. Hewan Navigation Tests (plus no unnecessary refresh without mutation)
    // =========================================================================

    @Test
    fun hewanNavigation_listDetailEditCreateAndBackStackWithoutUnnecessaryRefresh() {
        val authRepo = FakeNavAuthRepository(
            initialToken = "active-token",
            initialAccount = Account(id = "acc-1", username = "peternak", email = "p@ternakku.local")
        )
        val hewanRepo = FakeNavHewanRepository(
            initialItems = listOf(sampleHewan(id = 10, nama = "Sapi Brahman"))
        )
        lateinit var navController: NavHostController

        composeRule.setContent {
            navController = rememberNavController()
            TernakKUTheme {
                TernakKUNavHost(
                    viewModelFactory = createTestFactory(authRepo, hewanRepo),
                    navController = navController
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.listItemCard(10))
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, hewanRepo.getAllCallCount.get())

        // List -> Detail
        composeRule.onNodeWithTag(HewanTestTags.listItemCard(10)).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.DETAIL_EDIT_BUTTON)
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(TernakKURoutes.HEWAN_DETAIL_PATTERN, currentRouteOf(navController))

        // Detail -> Edit
        composeRule.onNodeWithTag(HewanTestTags.DETAIL_EDIT_BUTTON)
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.FORM_NAMA_FIELD)
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(TernakKURoutes.HEWAN_EDIT_PATTERN, currentRouteOf(navController))

        // Back dari Edit -> Detail
        composeRule.onNodeWithTag(HewanTestTags.FORM_BACK_BUTTON).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.DETAIL_EDIT_BUTTON)
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(TernakKURoutes.HEWAN_DETAIL_PATTERN, currentRouteOf(navController))

        // Back dari Detail -> List
        composeRule.onNodeWithTag(HewanTestTags.DETAIL_BACK_BUTTON).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.LIST_ADD_FAB)
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(TernakKURoutes.HEWAN_LIST, currentRouteOf(navController))

        // List -> Create -> Back ke List
        composeRule.onNodeWithTag(HewanTestTags.LIST_ADD_FAB).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.FORM_NAMA_FIELD)
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(TernakKURoutes.HEWAN_CREATE, currentRouteOf(navController))

        composeRule.onNodeWithTag(HewanTestTags.FORM_BACK_BUTTON).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.LIST_ADD_FAB)
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(TernakKURoutes.HEWAN_LIST, currentRouteOf(navController))

        // Navigasi biasa tanpa mutasi tidak boleh memicu refresh tambahan
        assertEquals(1, hewanRepo.getAllCallCount.get())
    }

    // =========================================================================
    // 4. Refresh Integration Tests (Create, Edit, Delete)
    // =========================================================================

    @Test
    fun createHewan_returnsToListAndTriggersSingleRefresh() {
        val authRepo = FakeNavAuthRepository(
            initialToken = "active-token",
            initialAccount = Account(id = "acc-1", username = "peternak", email = "p@ternakku.local")
        )
        val hewanRepo = FakeNavHewanRepository(
            initialItems = listOf(sampleHewan(id = 1, nama = "Sapi Awal"))
        )
        lateinit var navController: NavHostController

        composeRule.setContent {
            navController = rememberNavController()
            TernakKUTheme {
                TernakKUNavHost(
                    viewModelFactory = createTestFactory(authRepo, hewanRepo),
                    navController = navController
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.listItemCard(1))
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, hewanRepo.getAllCallCount.get())

        composeRule.onNodeWithTag(HewanTestTags.LIST_ADD_FAB).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.FORM_NAMA_FIELD)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(HewanTestTags.FORM_NAMA_FIELD)
            .performScrollTo()
            .performTextInput("Sapi Brahman Baru")
        composeRule.onNodeWithTag(HewanTestTags.FORM_JENIS_FIELD)
            .performScrollTo()
            .performTextInput("Sapi")
        composeRule.onNodeWithTag(HewanTestTags.FORM_HARGA_FIELD)
            .performScrollTo()
            .performTextInput("22000000")
        composeRule.onNodeWithTag(HewanTestTags.FORM_SUBMIT_BUTTON)
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Sapi Brahman Baru")
                .fetchSemanticsNodes().isNotEmpty()
        }

        assertEquals(TernakKURoutes.HEWAN_LIST, currentRouteOf(navController))
        assertEquals(2, hewanRepo.getAllCallCount.get())
    }

    @Test
    fun editHewan_updatesDetailAndRefreshesListOnceWhenReturningToList() {
        val authRepo = FakeNavAuthRepository(
            initialToken = "active-token",
            initialAccount = Account(id = "acc-1", username = "peternak", email = "p@ternakku.local")
        )
        val hewanRepo = FakeNavHewanRepository(
            initialItems = listOf(sampleHewan(id = 10, nama = "Sapi Lama"))
        )
        lateinit var navController: NavHostController

        composeRule.setContent {
            navController = rememberNavController()
            TernakKUTheme {
                TernakKUNavHost(
                    viewModelFactory = createTestFactory(authRepo, hewanRepo),
                    navController = navController
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.listItemCard(10))
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, hewanRepo.getAllCallCount.get())

        // List -> Detail -> Edit
        composeRule.onNodeWithTag(HewanTestTags.listItemCard(10)).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.DETAIL_EDIT_BUTTON)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(HewanTestTags.DETAIL_EDIT_BUTTON)
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.FORM_NAMA_FIELD)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(HewanTestTags.FORM_NAMA_FIELD)
            .performScrollTo()
            .performTextClearance()
        composeRule.onNodeWithTag(HewanTestTags.FORM_NAMA_FIELD)
            .performTextInput("Sapi Diperbarui")
        composeRule.onNodeWithTag(HewanTestTags.FORM_SUBMIT_BUTTON)
            .performScrollTo()
            .performClick()

        // Kembali ke Detail dan data Detail langsung menampilkan nama baru
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.DETAIL_EDIT_BUTTON)
                .fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithText("Sapi Diperbarui")
                    .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(TernakKURoutes.HEWAN_DETAIL_PATTERN, currentRouteOf(navController))

        // Kembali ke List -> refresh dipicu tepat 1 kali dan List menampilkan nama baru
        composeRule.onNodeWithTag(HewanTestTags.DETAIL_BACK_BUTTON).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.listItemCard(10))
                .fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithText("Sapi Diperbarui")
                    .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(TernakKURoutes.HEWAN_LIST, currentRouteOf(navController))
        assertEquals(2, hewanRepo.getAllCallCount.get())
    }

    @Test
    fun deleteHewan_returnsToListAndTriggersSingleRefresh() {
        val authRepo = FakeNavAuthRepository(
            initialToken = "active-token",
            initialAccount = Account(id = "acc-1", username = "peternak", email = "p@ternakku.local")
        )
        val hewanRepo = FakeNavHewanRepository(
            initialItems = listOf(sampleHewan(id = 20, nama = "Domba Uji Hapus"))
        )
        lateinit var navController: NavHostController

        composeRule.setContent {
            navController = rememberNavController()
            TernakKUTheme {
                TernakKUNavHost(
                    viewModelFactory = createTestFactory(authRepo, hewanRepo),
                    navController = navController
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.listItemCard(20))
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, hewanRepo.getAllCallCount.get())

        // List -> Detail -> Hapus -> Konfirmasi
        composeRule.onNodeWithTag(HewanTestTags.listItemCard(20)).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.DETAIL_DELETE_BUTTON)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(HewanTestTags.DETAIL_DELETE_BUTTON)
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag(HewanTestTags.DELETE_DIALOG_CONFIRM_BUTTON).performClick()

        // Kembali ke List, item terhapus, refresh dipicu tepat 1 kali
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(HewanTestTags.LIST_EMPTY_STATE)
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(TernakKURoutes.HEWAN_LIST, currentRouteOf(navController))
        composeRule.onNodeWithTag(HewanTestTags.listItemCard(20)).assertDoesNotExist()
        assertEquals(2, hewanRepo.getAllCallCount.get())
    }

    // =========================================================================
    // 5. Session Expiration Integration Tests
    // =========================================================================

    @Test
    fun sessionExpiration_clearsTokenAndRedirectsToLoginWithoutDoubleNavigation() {
        val authRepo = FakeNavAuthRepository(
            initialToken = "expired-jwt-token",
            initialAccount = Account(id = "acc-1", username = "peternak", email = "p@ternakku.local")
        )
        val hewanRepo = FakeNavHewanRepository(
            onGetAllExpired = {
                // Simulasikan HewanRepositoryImpl membersihkan token saat backend mengonfirmasi 401/403 expired
                authRepo.clearSessionDirectly()
                ApiResult.Error(
                    message = "Sesi Anda telah berakhir. Silakan login kembali.",
                    httpCode = 401,
                    isUnauthorized = true
                )
            }
        )
        val loginNavigations = AtomicInteger(0)
        lateinit var navController: NavHostController

        composeRule.setContent {
            navController = rememberNavController()
            val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
                if (destination.route == TernakKURoutes.LOGIN) {
                    loginNavigations.incrementAndGet()
                }
            }
            androidx.compose.runtime.DisposableEffect(navController) {
                navController.addOnDestinationChangedListener(listener)
                onDispose { navController.removeOnDestinationChangedListener(listener) }
            }
            TernakKUTheme {
                TernakKUNavHost(
                    viewModelFactory = createTestFactory(authRepo, hewanRepo),
                    navController = navController
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(AuthTestTags.LOGIN_EMAIL_FIELD)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        assertNull(authRepo.currentToken)
        assertEquals(TernakKURoutes.LOGIN, currentRouteOf(navController))
        assertNull(previousRouteOf(navController))
        // Pastikan tidak terjadi double navigation / redirect berulang ke Login
        assertEquals(1, loginNavigations.get())
    }

    // =========================================================================
    // Helpers & Deterministic Test Doubles
    // =========================================================================

    private fun currentRouteOf(navController: NavHostController): String? {
        var route: String? = null
        composeRule.runOnUiThread {
            route = navController.currentBackStackEntry?.destination?.route
        }
        return route
    }

    private fun previousRouteOf(navController: NavHostController): String? {
        var route: String? = null
        composeRule.runOnUiThread {
            route = navController.previousBackStackEntry?.destination?.route
        }
        return route
    }

    private fun popBackStackOnUiThread(navController: NavHostController): Boolean {
        var result = false
        composeRule.runOnUiThread {
            result = navController.popBackStack()
        }
        composeRule.waitForIdle()
        return result
    }

    private fun createTestFactory(
        authRepository: AuthRepository,
        hewanRepository: HewanRepository
    ): ViewModelProvider.Factory = viewModelFactory {
        initializer { AuthViewModel(authRepository = authRepository) }
        initializer { HewanListViewModel(hewanRepository = hewanRepository) }
        initializer { HewanDetailViewModel(hewanRepository = hewanRepository) }
        initializer { HewanFormViewModel(hewanRepository = hewanRepository) }
    }

    private fun sampleHewan(
        id: Int,
        nama: String,
        jenis: String = "Sapi",
        harga: Int = 15_000_000,
        status: StatusHewan = StatusHewan.TERSEDIA
    ): Hewan = Hewan(
        id = id,
        nama = nama,
        jenis = jenis,
        tanggalLahir = "2023-05-15",
        harga = harga,
        status = status
    )

    private class FakeNavAuthRepository(
        initialToken: String? = null,
        initialAccount: Account? = null,
        private val initialSessionDeferred: CompletableDeferred<Boolean>? = null,
        var loginHandler: suspend (String, String) -> ApiResult<Account> = { email, _ ->
            ApiResult.Success(Account(id = "acc-default", username = "peternak", email = email))
        },
        var registerHandler: suspend (String, String, String) -> ApiResult<Account> = { username, email, _ ->
            ApiResult.Success(Account(id = "acc-reg", username = username, email = email))
        }
    ) : AuthRepository {

        private val _tokenFlow = MutableStateFlow(initialToken)
        private val _accountFlow = MutableStateFlow(initialAccount)

        val logoutCallCount = AtomicInteger(0)
        val currentToken: String?
            get() = _tokenFlow.value

        override val tokenFlow: Flow<String?> = _tokenFlow
        override val currentAccountFlow: Flow<Account?> = _accountFlow

        fun setAuthenticated(token: String, account: Account) {
            _tokenFlow.value = token
            _accountFlow.value = account
        }

        fun clearSessionDirectly() {
            _tokenFlow.value = null
            _accountFlow.value = null
        }

        override suspend fun register(
            username: String,
            email: String,
            password: String
        ): ApiResult<Account> = registerHandler(username, email, password)

        override suspend fun login(email: String, password: String): ApiResult<Account> =
            loginHandler(email, password)

        override suspend fun logout(): ApiResult<Unit> {
            logoutCallCount.incrementAndGet()
            clearSessionDirectly()
            return ApiResult.Success(data = Unit, message = "Logout berhasil")
        }

        override suspend fun hasActiveSession(): Boolean {
            if (initialSessionDeferred != null) {
                return initialSessionDeferred.await()
            }
            return !_tokenFlow.value.isNullOrBlank()
        }
    }

    private class FakeNavHewanRepository(
        initialItems: List<Hewan> = emptyList(),
        private val onGetAllExpired: (suspend () -> ApiResult<List<Hewan>>)? = null
    ) : HewanRepository {

        private val lock = Any()
        private val items = initialItems.toMutableList()
        private var nextId = (initialItems.maxOfOrNull { it.id } ?: 0) + 1

        val getAllCallCount = AtomicInteger(0)

        override suspend fun getAllHewan(): ApiResult<List<Hewan>> {
            getAllCallCount.incrementAndGet()
            onGetAllExpired?.let { return it() }
            return synchronized(lock) {
                ApiResult.Success(data = items.toList())
            }
        }

        override suspend fun getHewanById(id: Int): ApiResult<Hewan> {
            val found = synchronized(lock) { items.firstOrNull { it.id == id } }
            return if (found != null) {
                ApiResult.Success(data = found)
            } else {
                ApiResult.Error(message = "Data hewan tidak ditemukan.", httpCode = 404)
            }
        }

        override suspend fun createHewan(input: ValidatedHewanData): ApiResult<Hewan> {
            val created = synchronized(lock) {
                val item = Hewan(
                    id = nextId++,
                    nama = input.nama,
                    jenis = input.jenis,
                    tanggalLahir = input.tanggalLahir,
                    harga = input.harga,
                    status = input.status
                )
                items.add(item)
                item
            }
            return ApiResult.Success(data = created, message = "Data hewan berhasil ditambahkan")
        }

        override suspend fun updateHewan(id: Int, input: ValidatedHewanData): ApiResult<Hewan> {
            val updated = synchronized(lock) {
                val idx = items.indexOfFirst { it.id == id }
                if (idx == -1) return ApiResult.Error(message = "Data hewan tidak ditemukan.", httpCode = 400)
                val next = items[idx].copy(
                    nama = input.nama,
                    jenis = input.jenis,
                    tanggalLahir = input.tanggalLahir,
                    harga = input.harga,
                    status = input.status
                )
                items[idx] = next
                next
            }
            return ApiResult.Success(data = updated, message = "Data hewan berhasil diperbarui")
        }

        override suspend fun deleteHewan(id: Int): ApiResult<Unit> {
            synchronized(lock) {
                items.removeAll { it.id == id }
            }
            return ApiResult.Success(data = Unit, message = "Data hewan berhasil dihapus")
        }

        override fun observeAllHewan(): Flow<ApiResult<List<Hewan>>> =
            flowOf(ApiResult.Success(data = synchronized(lock) { items.toList() }))

        override fun observeHewanById(id: Int): Flow<ApiResult<Hewan>> {
            val found = synchronized(lock) { items.firstOrNull { it.id == id } }
            return flowOf(
                if (found != null) ApiResult.Success(data = found)
                else ApiResult.Error(message = "Data hewan tidak ditemukan.", httpCode = 404)
            )
        }
    }
}

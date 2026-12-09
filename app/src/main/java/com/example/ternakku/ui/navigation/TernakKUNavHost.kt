package com.example.ternakku.ui.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ternakku.R
import com.example.ternakku.TernakKUApplication
import com.example.ternakku.di.AppViewModelProvider
import com.example.ternakku.ui.screen.auth.AuthViewModel
import com.example.ternakku.ui.screen.auth.LoginScreen
import com.example.ternakku.ui.screen.auth.RegisterScreen
import com.example.ternakku.ui.screen.auth.SessionStatus
import com.example.ternakku.ui.screen.hewan.detail.HewanDetailScreen
import com.example.ternakku.ui.screen.hewan.form.CreateHewanScreen
import com.example.ternakku.ui.screen.hewan.form.EditHewanScreen
import com.example.ternakku.ui.screen.hewan.list.HewanListScreen
import com.example.ternakku.ui.screen.hewan.list.HewanListViewModel

object NavigationTestTags {
    const val SESSION_CHECKING_SCREEN = "session_checking_screen"
}

/**
 * Entry point Navigation Host produksi yang mengambil singleton [com.example.ternakku.di.AppContainer]
 * dari [TernakKUApplication] melalui [AppViewModelProvider].
 */
@Composable
fun TernakKUNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val application = LocalContext.current.applicationContext as TernakKUApplication
    val viewModelFactory = remember(application) {
        AppViewModelProvider.createFactory(application.container)
    }

    TernakKUNavHost(
        viewModelFactory = viewModelFactory,
        modifier = modifier,
        navController = navController
    )
}

/**
 * Navigation Host utama TernakKU yang menerima [ViewModelProvider.Factory] agar
 * konsisten dengan Manual DI dan mudah diuji secara terisolasi.
 */
@Composable
fun TernakKUNavHost(
    viewModelFactory: ViewModelProvider.Factory,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    // Satu instance AuthViewModel bersama untuk session gate, Login, Register, dan Logout.
    val authViewModel: AuthViewModel = viewModel(factory = viewModelFactory)
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()

    if (authState.sessionStatus == SessionStatus.CHECKING) {
        SessionCheckingScreen(modifier = modifier)
        return
    }

    val initialDestination = remember {
        if (authState.sessionStatus == SessionStatus.AUTHENTICATED) {
            TernakKURoutes.HEWAN_LIST
        } else {
            TernakKURoutes.LOGIN
        }
    }

    LaunchedEffect(authState.sessionStatus) {
        val currentRoute = navController.currentBackStackEntry?.destination?.route
        when (authState.sessionStatus) {
            SessionStatus.AUTHENTICATED -> {
                if (currentRoute == TernakKURoutes.LOGIN || currentRoute == TernakKURoutes.REGISTER) {
                    navController.navigate(TernakKURoutes.HEWAN_LIST) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }

            SessionStatus.UNAUTHENTICATED -> {
                if (currentRoute != null &&
                    currentRoute != TernakKURoutes.LOGIN &&
                    currentRoute != TernakKURoutes.REGISTER
                ) {
                    navController.navigate(TernakKURoutes.LOGIN) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }

            SessionStatus.CHECKING -> Unit
        }
    }

    val handleUnauthorized: () -> Unit = {
        if (authState.sessionStatus == SessionStatus.AUTHENTICATED) {
            authViewModel.logout()
        } else {
            val currentRoute = navController.currentBackStackEntry?.destination?.route
            if (currentRoute != TernakKURoutes.LOGIN && currentRoute != TernakKURoutes.REGISTER) {
                navController.navigate(TernakKURoutes.LOGIN) {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = initialDestination,
        modifier = modifier.fillMaxSize()
    ) {
        composable(route = TernakKURoutes.LOGIN) { backStackEntry ->
            val prefilledEmail by backStackEntry.savedStateHandle
                .getStateFlow(TernakKURoutes.KEY_PREFILLED_EMAIL, "")
                .collectAsStateWithLifecycle()

            LoginScreen(
                authViewModel = authViewModel,
                initialEmail = prefilledEmail,
                onNavigateToRegister = {
                    navController.navigate(TernakKURoutes.REGISTER) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(route = TernakKURoutes.REGISTER) {
            RegisterScreen(
                authViewModel = authViewModel,
                onNavigateToLogin = { prefilledEmail ->
                    val previousEntry = navController.previousBackStackEntry
                    if (previousEntry?.destination?.route == TernakKURoutes.LOGIN) {
                        if (prefilledEmail.isNotBlank()) {
                            previousEntry.savedStateHandle[TernakKURoutes.KEY_PREFILLED_EMAIL] =
                                prefilledEmail
                        }
                        navController.popBackStack()
                    } else {
                        navController.navigate(TernakKURoutes.LOGIN) {
                            popUpTo(TernakKURoutes.REGISTER) { inclusive = true }
                            launchSingleTop = true
                        }
                        if (prefilledEmail.isNotBlank()) {
                            navController.currentBackStackEntry
                                ?.savedStateHandle
                                ?.set(TernakKURoutes.KEY_PREFILLED_EMAIL, prefilledEmail)
                        }
                    }
                }
            )
        }

        composable(route = TernakKURoutes.HEWAN_LIST) { backStackEntry ->
            val hewanListViewModel: HewanListViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = viewModelFactory
            )
            val needsRefresh by backStackEntry.savedStateHandle
                .getStateFlow(TernakKURoutes.KEY_HEWAN_LIST_NEEDS_REFRESH, false)
                .collectAsStateWithLifecycle()

            LaunchedEffect(needsRefresh) {
                if (needsRefresh) {
                    backStackEntry.savedStateHandle[TernakKURoutes.KEY_HEWAN_LIST_NEEDS_REFRESH] =
                        false
                    hewanListViewModel.refresh()
                }
            }

            HewanListScreen(
                hewanListViewModel = hewanListViewModel,
                onHewanClick = { hewanId ->
                    if (hewanId > 0) {
                        navController.navigate(TernakKURoutes.hewanDetail(hewanId)) {
                            launchSingleTop = true
                        }
                    }
                },
                onAddHewanClick = {
                    navController.navigate(TernakKURoutes.HEWAN_CREATE) {
                        launchSingleTop = true
                    }
                },
                onLogoutClick = authViewModel::logout,
                onUnauthorized = handleUnauthorized
            )
        }

        composable(
            route = TernakKURoutes.HEWAN_DETAIL_PATTERN,
            arguments = listOf(
                navArgument(TernakKURoutes.ARG_HEWAN_ID) {
                    type = NavType.IntType
                    defaultValue = TernakKURoutes.INVALID_HEWAN_ID
                }
            )
        ) { backStackEntry ->
            val hewanId = backStackEntry.arguments?.getInt(TernakKURoutes.ARG_HEWAN_ID)
                ?: TernakKURoutes.INVALID_HEWAN_ID

            HewanDetailScreen(
                hewanId = hewanId,
                viewModelFactory = viewModelFactory,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onEditClick = { targetId ->
                    if (targetId > 0) {
                        navController.navigate(TernakKURoutes.hewanEdit(targetId)) {
                            launchSingleTop = true
                        }
                    }
                },
                onDeleteSuccess = {
                    markHewanListForRefresh(navController)
                    navController.popBackStack()
                },
                onUnauthorized = handleUnauthorized
            )
        }

        composable(route = TernakKURoutes.HEWAN_CREATE) {
            CreateHewanScreen(
                viewModelFactory = viewModelFactory,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onCreateSuccess = {
                    markHewanListForRefresh(navController)
                    navController.popBackStack()
                },
                onUnauthorized = handleUnauthorized
            )
        }

        composable(
            route = TernakKURoutes.HEWAN_EDIT_PATTERN,
            arguments = listOf(
                navArgument(TernakKURoutes.ARG_HEWAN_ID) {
                    type = NavType.IntType
                    defaultValue = TernakKURoutes.INVALID_HEWAN_ID
                }
            )
        ) { backStackEntry ->
            val hewanId = backStackEntry.arguments?.getInt(TernakKURoutes.ARG_HEWAN_ID)
                ?: TernakKURoutes.INVALID_HEWAN_ID

            EditHewanScreen(
                hewanId = hewanId,
                viewModelFactory = viewModelFactory,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onEditSuccess = {
                    markHewanListForRefresh(navController)
                    navController.popBackStack()
                },
                onUnauthorized = handleUnauthorized
            )
        }
    }
}

private fun markHewanListForRefresh(navController: NavHostController) {
    runCatching {
        navController.getBackStackEntry(TernakKURoutes.HEWAN_LIST)
            .savedStateHandle[TernakKURoutes.KEY_HEWAN_LIST_NEEDS_REFRESH] = true
    }
}

@Composable
private fun SessionCheckingScreen(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag(NavigationTestTags.SESSION_CHECKING_SCREEN),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_ternakku_logo),
                    contentDescription = "Logo TernakKU",
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "TernakKU",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(20.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 3.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

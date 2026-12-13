package es.ulpgc.pamn.atalaya.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import es.ulpgc.pamn.atalaya.ui.screens.auth.AuthScreen
import es.ulpgc.pamn.atalaya.ui.screens.boot.BootScreen
import es.ulpgc.pamn.atalaya.ui.screens.generator.GeneratorScreen
import es.ulpgc.pamn.atalaya.ui.screens.settings.SettingsScreen
import es.ulpgc.pamn.atalaya.ui.screens.vault.CredentialDetailScreen
import es.ulpgc.pamn.atalaya.ui.screens.vault.CredentialFormScreen
import es.ulpgc.pamn.atalaya.ui.screens.vault.CredentialFormViewModel
import es.ulpgc.pamn.atalaya.ui.screens.vault.VaultListScreen
import kotlinx.coroutines.flow.StateFlow

/** Grafo principal de navegación de Atalaya. */
@Composable
fun AtalayaNavGraph(
    isVaultUnlocked: StateFlow<Boolean>,
    modifier: Modifier = Modifier,
    onPrepareExternalPicker: () -> Unit = {},
    navController: NavHostController = rememberNavController()
) {
    val unlocked by isVaultUnlocked.collectAsState()
    val currentEntry by navController.currentBackStackEntryAsState()
    val navigateToUnlock: () -> Unit = {
        navController.navigate(AtalayaDestination.Unlock.route) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }
    val currentRoute = currentEntry?.destination?.route
    LaunchedEffect(unlocked, currentRoute) {
        if (!unlocked && currentRoute != null &&
            currentRoute != AtalayaDestination.Boot.route && currentRoute != AtalayaDestination.Unlock.route
        ) {
            navigateToUnlock()
        }
    }

    NavHost(
        navController = navController,
        startDestination = AtalayaDestination.Boot.route,
        modifier = modifier
    ) {
        composable(route = AtalayaDestination.Boot.route) {
            BootScreen(
                onBootFinished = {
                    navController.navigate(AtalayaDestination.Unlock.route) {
                        popUpTo(AtalayaDestination.Boot.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(route = AtalayaDestination.Unlock.route) {
            AuthScreen(
                onUnlockSuccess = {
                    if (isVaultUnlocked.value) {
                        navController.navigate(AtalayaDestination.VaultList.route) {
                            popUpTo(AtalayaDestination.Unlock.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    } else {
                        navigateToUnlock()
                    }
                }
            )
        }

        composable(route = AtalayaDestination.VaultList.route) {
            if (!unlocked) return@composable
            VaultListScreen(
                onCreateCredential = {
                    navController.navigate(AtalayaDestination.credentialFormRoute())
                },
                onOpenCredential = { credentialId ->
                    navController.navigate(AtalayaDestination.credentialDetailRoute(credentialId))
                },
                onOpenGenerator = {
                    navController.navigate(AtalayaDestination.Generator.route)
                },
                onOpenSettings = {
                    navController.navigate(AtalayaDestination.Settings.route)
                }
            )
        }

        composable(
            route = AtalayaDestination.CredentialDetail.route,
            arguments = listOf(
                navArgument(AtalayaDestination.ARG_CREDENTIAL_ID) {
                    type = NavType.LongType
                }
            )
        ) {
            if (!unlocked) return@composable
            CredentialDetailScreen(
                onNavigateBack = { navController.popBackStack() },
                onEditCredential = { credentialId ->
                    navController.navigate(AtalayaDestination.credentialFormRoute(credentialId))
                },
                onVaultLocked = navigateToUnlock
            )
        }

        composable(
            route = AtalayaDestination.CredentialForm.route,
            arguments = listOf(
                navArgument(AtalayaDestination.ARG_CREDENTIAL_ID) {
                    type = NavType.LongType
                    defaultValue = AtalayaDestination.NO_CREDENTIAL_ID
                }
            )
        ) {
            if (!unlocked) return@composable
            CredentialFormScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenGenerator = {
                    navController.navigate(AtalayaDestination.Generator.route) {
                        launchSingleTop = true
                    }
                },
                onSaved = { navController.popBackStack() },
                onVaultLocked = navigateToUnlock
            )
        }

        composable(route = AtalayaDestination.Generator.route) { entry ->
            if (!unlocked) return@composable
            val formEntry = remember(entry) {
                navController.previousBackStackEntry?.takeIf {
                    it.destination.route == AtalayaDestination.CredentialForm.route
                }
            }
            val formViewModel = formEntry?.let { hiltViewModel<CredentialFormViewModel>(it) }
            val onApplyPassword: ((String) -> Unit)? = formViewModel?.let { viewModel ->
                { password ->
                    viewModel.onUseGeneratedPassword(password)
                    navController.popBackStack()
                }
            }
            GeneratorScreen(
                onNavigateBack = { navController.popBackStack() },
                onApplyPassword = onApplyPassword
            )
        }

        composable(route = AtalayaDestination.Settings.route) {
            if (!unlocked) return@composable
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onPrepareExternalPicker = onPrepareExternalPicker
            )
        }
    }
}

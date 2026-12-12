package es.ulpgc.pamn.atalaya.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import es.ulpgc.pamn.atalaya.ui.screens.auth.AuthScreen
import es.ulpgc.pamn.atalaya.ui.screens.boot.BootScreen
import es.ulpgc.pamn.atalaya.ui.screens.generator.GeneratorPlaceholderScreen
import es.ulpgc.pamn.atalaya.ui.screens.settings.SettingsPlaceholderScreen
import es.ulpgc.pamn.atalaya.ui.screens.vault.CredentialDetailScreen
import es.ulpgc.pamn.atalaya.ui.screens.vault.CredentialFormScreen
import es.ulpgc.pamn.atalaya.ui.screens.vault.VaultListScreen

/** Grafo principal de navegación de Atalaya. */
@Composable
fun AtalayaNavGraph(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val navigateToUnlock: () -> Unit = {
        navController.navigate(AtalayaDestination.Unlock.route) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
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
                    navController.navigate(AtalayaDestination.VaultList.route) {
                        popUpTo(AtalayaDestination.Unlock.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(route = AtalayaDestination.VaultList.route) {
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
                },
                onLockVault = navigateToUnlock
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
            CredentialFormScreen(
                onNavigateBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
                onVaultLocked = navigateToUnlock
            )
        }

        composable(route = AtalayaDestination.Generator.route) {
            GeneratorPlaceholderScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(route = AtalayaDestination.Settings.route) {
            SettingsPlaceholderScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}

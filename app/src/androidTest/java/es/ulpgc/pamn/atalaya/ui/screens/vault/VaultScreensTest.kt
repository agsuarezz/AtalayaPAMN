package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.ui.state.UiState
import es.ulpgc.pamn.atalaya.ui.theme.AtalayaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class VaultScreensTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleCredential = Credential(
        id = 1L,
        title = "GitHub ULPGC",
        username = "agsuarezz",
        password = "ClaveSecreta#2026",
        url = "https://github.com",
        notes = "Notas cifradas",
        category = CredentialCategory.WORK,
        createdAtEpochMillis = 1_700_000_000_000L,
        updatedAtEpochMillis = 1_700_000_000_000L
    )

    @Test
    fun vaultList_displaysCredentials_andDispatchesOpenAndCopyActions() {
        var openedId = -1L
        var copiedCredential: Credential? = null

        composeRule.setContent {
            AtalayaTheme {
                VaultListScreenContent(
                    uiState = UiState.Success(
                        VaultListContent(
                            credentials = listOf(sampleCredential),
                            totalCount = 1
                        )
                    ),
                    onQueryChange = {},
                    onCategorySelected = {},
                    onClearFilters = {},
                    onCopyPassword = { copiedCredential = it },
                    onDismissStatusBanner = {},
                    onCreateCredential = {},
                    onOpenCredential = { openedId = it },
                    onOpenGenerator = {},
                    onOpenSettings = {},
                    onLockVault = {}
                )
            }
        }

        composeRule.onNodeWithText("GitHub ULPGC").assertIsDisplayed().performClick()
        assertEquals(1L, openedId)

        composeRule.onNodeWithContentDescription("Copiar contraseña de GitHub ULPGC").performClick()
        assertEquals(sampleCredential, copiedCredential)
    }

    @Test
    fun credentialDetail_masksPasswordAndShowsDeleteDialog() {
        var deleteRequested = false
        var deleteConfirmed = false

        composeRule.setContent {
            AtalayaTheme {
                CredentialDetailScreenContent(
                    uiState = UiState.Success(
                        CredentialDetailContent(
                            credential = sampleCredential,
                            isPasswordVisible = false,
                            showDeleteConfirmation = true
                        )
                    ),
                    onNavigateBack = {},
                    onEditCredential = {},
                    onTogglePasswordVisibility = {},
                    onCopyUsername = {},
                    onCopyPassword = {},
                    onCopyUrl = {},
                    onDismissStatus = {},
                    onRequestDelete = { deleteRequested = true },
                    onDismissDelete = {},
                    onConfirmDelete = { deleteConfirmed = true }
                )
            }
        }

        composeRule.onNodeWithText("••••••••••••").assertIsDisplayed()
        composeRule.onNodeWithText("Confirmar eliminación").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Eliminar").performClick()
        assertTrue(deleteConfirmed)
        assertTrue(!deleteRequested)
    }

    @Test
    fun credentialForm_displaysCreateModeAndTriggersSave() {
        var saveClicked = false
        var generatorOpened = false

        composeRule.setContent {
            AtalayaTheme {
                CredentialFormScreenContent(
                    uiState = UiState.Success(
                        CredentialFormContent(
                            isEditMode = false,
                            title = "Correo",
                            username = "marcos@ulpgc.es",
                            password = "PasswordSegura#99"
                        )
                    ),
                    onNavigateBack = {},
                    onOpenGenerator = { generatorOpened = true },
                    onTitleChange = {},
                    onUsernameChange = {},
                    onPasswordChange = {},
                    onTogglePasswordVisibility = {},
                    onUrlChange = {},
                    onNotesChange = {},
                    onCategorySelected = {},
                    onSave = { saveClicked = true }
                )
            }
        }

        composeRule.onNodeWithText("Nueva credencial").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Abrir generador").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Guardar credencial").performScrollTo().performClick()
        assertTrue(generatorOpened)
        assertTrue(saveClicked)
    }

    @Test
    fun credentialDetail_displaysHibpCompromisedWarningAndTriggersCheck() {
        var hibpClicked = false

        composeRule.setContent {
            AtalayaTheme {
                CredentialDetailScreenContent(
                    uiState = UiState.Success(
                        CredentialDetailContent(
                            credential = sampleCredential,
                            hibpState = HibpUiState.Compromised(7)
                        )
                    ),
                    onNavigateBack = {},
                    onEditCredential = {},
                    onTogglePasswordVisibility = {},
                    onCopyUsername = {},
                    onCopyPassword = {},
                    onCopyUrl = {},
                    onDismissStatus = {},
                    onRequestDelete = {},
                    onDismissDelete = {},
                    onConfirmDelete = {},
                    onCheckPasswordBreach = { hibpClicked = true }
                )
            }
        }

        composeRule.onNodeWithText(
            "[AVISO] Contraseña comprometida: aparece en 7 filtraciones públicas. Cámbiala cuanto antes."
        ).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Comprobar filtraciones (HIBP)").performScrollTo().performClick()
        assertTrue(hibpClicked)
    }
}

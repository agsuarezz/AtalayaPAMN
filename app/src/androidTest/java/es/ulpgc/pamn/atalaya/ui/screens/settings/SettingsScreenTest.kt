package es.ulpgc.pamn.atalaya.ui.screens.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import es.ulpgc.pamn.atalaya.core.security.BiometricAvailability
import es.ulpgc.pamn.atalaya.domain.model.AutoLockSettings
import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import es.ulpgc.pamn.atalaya.domain.model.InactivityTimeout
import es.ulpgc.pamn.atalaya.ui.state.UiState
import es.ulpgc.pamn.atalaya.ui.theme.AtalayaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun muestraSensorAusenteYPermiteCambiarLosAjustesDisponibles() {
        var changedTrigger: Pair<AutoLockTrigger, Boolean>? = null
        var changedTimeout: InactivityTimeout? = null
        composeRule.setContent {
            AtalayaTheme {
                SettingsScreenContent(
                    uiState = UiState.Success(SettingsContent(
                        settings = AutoLockSettings(),
                        availableTriggers = setOf(AutoLockTrigger.SHAKE, AutoLockTrigger.FACE_DOWN)
                    )),
                    onNavigateBack = {},
                    onTriggerChange = { trigger, enabled -> changedTrigger = trigger to enabled },
                    onInactivityTimeoutChange = { changedTimeout = it }
                )
            }
        }

        composeRule.onNodeWithText("Al cubrir el sensor de proximidad").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("Sensor no disponible en este dispositivo.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Al agitar el dispositivo").performScrollTo().performClick()
        composeRule.onNodeWithText("30 segundos").performScrollTo().performClick()

        composeRule.runOnIdle {
            assertEquals(AutoLockTrigger.SHAKE to true, changedTrigger)
            assertEquals(InactivityTimeout.THIRTY_SECONDS, changedTimeout)
        }
    }

    @Test
    fun muestraBiometriaCambioMaestraYCopiaCifrada() {
        var biometricToggled: Boolean? = null
        var scanlinesToggled: Boolean? = null
        var changeMasterClicked = false
        var exportClicked = false
        var importClicked = false

        composeRule.setContent {
            AtalayaTheme {
                SettingsScreenContent(
                    uiState = UiState.Success(
                        SettingsContent(
                            settings = AutoLockSettings(),
                            availableTriggers = setOf(AutoLockTrigger.SHAKE),
                            biometricEnabled = true,
                            biometricAvailability = BiometricAvailability.AVAILABLE
                        )
                    ),
                    onNavigateBack = {},
                    onTriggerChange = { _, _ -> },
                    onInactivityTimeoutChange = {},
                    onScanlinesChange = { scanlinesToggled = it },
                    onBiometricToggle = { biometricToggled = it },
                    onOpenChangeMasterPassword = { changeMasterClicked = true },
                    onOpenExportBackup = { exportClicked = true },
                    onStartImportBackup = { importClicked = true }
                )
            }
        }

        composeRule.onNodeWithText("Usar huella del sistema").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Cambiar contraseña maestra").performScrollTo().performClick()
        composeRule.onNodeWithText("Efecto CRT (líneas de escaneo)").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Exportar copia cifrada").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Importar copia cifrada").performScrollTo().performClick()

        composeRule.runOnIdle {
            assertEquals(false, biometricToggled)
            assertEquals(true, scanlinesToggled)
            assertEquals(true, changeMasterClicked)
            assertEquals(true, exportClicked)
            assertEquals(true, importClicked)
        }
    }
}

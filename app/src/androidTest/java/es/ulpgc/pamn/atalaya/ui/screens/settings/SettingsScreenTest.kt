package es.ulpgc.pamn.atalaya.ui.screens.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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

        composeRule.onNodeWithText("Al cubrir el sensor de proximidad").assertIsNotEnabled()
        composeRule.onNodeWithText("Sensor no disponible en este dispositivo.").assertIsDisplayed()
        composeRule.onNodeWithText("Al agitar el dispositivo").performClick()
        composeRule.onNodeWithText("30 segundos").performScrollTo().performClick()

        composeRule.runOnIdle {
            assertEquals(AutoLockTrigger.SHAKE to true, changedTrigger)
            assertEquals(InactivityTimeout.THIRTY_SECONDS, changedTimeout)
        }
    }
}

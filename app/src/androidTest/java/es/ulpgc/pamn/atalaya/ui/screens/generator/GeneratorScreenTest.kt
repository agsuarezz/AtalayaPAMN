package es.ulpgc.pamn.atalaya.ui.screens.generator

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import es.ulpgc.pamn.atalaya.domain.model.GeneratedPassword
import es.ulpgc.pamn.atalaya.domain.model.PasswordGeneratorOptions
import es.ulpgc.pamn.atalaya.domain.usecase.EvaluatePasswordStrengthUseCase
import es.ulpgc.pamn.atalaya.ui.state.UiState
import es.ulpgc.pamn.atalaya.ui.theme.AtalayaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GeneratorScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun generador_muestraResultadoYPermiteCopiarOAplicar() {
        val password = "ClaveDePrueba!ABC123"
        val generated = GeneratedPassword(password, EvaluatePasswordStrengthUseCase()(password))
        var state by mutableStateOf(GeneratorUiState())
        var copied = false
        var applied: String? = null

        composeRule.setContent {
            AtalayaTheme {
                GeneratorScreenContent(
                    uiState = state,
                    onNavigateBack = {},
                    onLengthChange = {},
                    onGroupChange = { _, _ -> },
                    onGenerate = { state = state.copy(result = UiState.Success(generated)) },
                    onCopy = { copied = true },
                    onApplyPassword = { applied = it }
                )
            }
        }

        composeRule.onNodeWithContentDescription("Generar contraseña").performScrollTo().performClick()
        composeRule.onNodeWithText(password).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Copiar contraseña").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Usar contraseña").performScrollTo().performClick()

        composeRule.runOnIdle {
            assertTrue(copied)
            assertEquals(password, applied)
        }
    }

    @Test
    fun generador_solicitaUnConjuntoAntesDeGenerar() {
        composeRule.setContent {
            AtalayaTheme {
                GeneratorScreenContent(
                    uiState = GeneratorUiState(options = PasswordGeneratorOptions(groups = emptySet())),
                    onNavigateBack = {},
                    onLengthChange = {},
                    onGroupChange = { _, _ -> },
                    onGenerate = {},
                    onCopy = {},
                    onApplyPassword = null
                )
            }
        }

        composeRule.onNodeWithText("Selecciona al menos un conjunto de caracteres.")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Generar contraseña")
            .performScrollTo()
            .assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Usar contraseña").assertDoesNotExist()
    }
}

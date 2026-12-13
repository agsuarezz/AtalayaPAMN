package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.model.PasswordStrength
import es.ulpgc.pamn.atalaya.domain.usecase.EvaluatePasswordStrengthUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.GetCredentialByIdUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.GetCredentialResult
import es.ulpgc.pamn.atalaya.domain.usecase.SaveCredentialResult
import es.ulpgc.pamn.atalaya.domain.usecase.SaveCredentialUseCase
import es.ulpgc.pamn.atalaya.ui.navigation.AtalayaDestination
import es.ulpgc.pamn.atalaya.ui.state.UiState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CredentialFormViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `modo creacion valida campos evalua fortaleza y emite Saved al guardar`() = runTest {
        val saveUseCase = mockk<SaveCredentialUseCase>()
        coEvery {
            saveUseCase(
                id = 0L,
                title = "",
                username = "",
                password = "",
                url = "",
                notes = "",
                category = CredentialCategory.GENERAL,
                existingCreatedAtEpochMillis = null,
                nowEpochMillis = any()
            )
        } returns SaveCredentialResult.ValidationError(
            titleBlank = true,
            usernameBlank = true,
            passwordEmpty = true
        )

        coEvery {
            saveUseCase(
                id = 0L,
                title = "GitHub",
                username = "dev@ulpgc.es",
                password = "ClaveFuerte#2026!XYZ",
                url = "https://github.com",
                notes = "",
                category = CredentialCategory.WORK,
                existingCreatedAtEpochMillis = null,
                nowEpochMillis = any()
            )
        } returns SaveCredentialResult.Success(25L)

        val viewModel = CredentialFormViewModel(
            savedStateHandle = SavedStateHandle(),
            getCredentialByIdUseCase = mockk(),
            saveCredentialUseCase = saveUseCase,
            evaluatePasswordStrengthUseCase = EvaluatePasswordStrengthUseCase()
        )

        val initial = (viewModel.uiState.value as UiState.Success).data
        assertFalse(initial.isEditMode)

        viewModel.onSave()
        advanceUntilIdle()
        val withErrors = (viewModel.uiState.value as UiState.Success).data
        assertEquals(R.string.form_error_title_required, withErrors.titleErrorRes)
        assertEquals(R.string.form_error_username_required, withErrors.usernameErrorRes)
        assertEquals(R.string.form_error_password_required, withErrors.passwordErrorRes)

        viewModel.onTitleChange("GitHub")
        viewModel.onUsernameChange("dev@ulpgc.es")
        viewModel.onPasswordChange("ClaveFuerte#2026!XYZ")
        viewModel.onUrlChange("https://github.com")
        viewModel.onCategorySelected(CredentialCategory.WORK)

        val updated = (viewModel.uiState.value as UiState.Success).data
        assertTrue(updated.strengthResult.strength >= PasswordStrength.STRONG)

        viewModel.events.test {
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(CredentialFormEvent.Saved(25L), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `modo edicion precarga datos y conserva createdAt al guardar cambios`() = runTest {
        val existing = Credential(
            id = 8L,
            title = "Banco",
            username = "marcos",
            password = "ClaveBanco!2026",
            url = "https://banco.es",
            notes = "Cuenta ahorro",
            category = CredentialCategory.BANKING,
            createdAtEpochMillis = 123_456L,
            updatedAtEpochMillis = 200_000L
        )
        val getUseCase = mockk<GetCredentialByIdUseCase>()
        val saveUseCase = mockk<SaveCredentialUseCase>()
        coEvery { getUseCase(8L) } returns GetCredentialResult.Success(existing)
        coEvery {
            saveUseCase(
                id = 8L,
                title = "Banco Actualizado",
                username = "marcos",
                password = "ClaveBanco!2026",
                url = "https://banco.es",
                notes = "Cuenta ahorro",
                category = CredentialCategory.BANKING,
                existingCreatedAtEpochMillis = 123_456L,
                nowEpochMillis = any()
            )
        } returns SaveCredentialResult.Success(8L)

        val viewModel = CredentialFormViewModel(
            savedStateHandle = SavedStateHandle(mapOf(AtalayaDestination.ARG_CREDENTIAL_ID to 8L)),
            getCredentialByIdUseCase = getUseCase,
            saveCredentialUseCase = saveUseCase,
            evaluatePasswordStrengthUseCase = EvaluatePasswordStrengthUseCase()
        )
        advanceUntilIdle()

        val loaded = (viewModel.uiState.value as UiState.Success).data
        assertTrue(loaded.isEditMode)
        assertEquals("Banco", loaded.title)
        assertEquals(CredentialCategory.BANKING, loaded.category)

        viewModel.onTitleChange("Banco Actualizado")
        viewModel.onSave()
        advanceUntilIdle()

        coVerify(exactly = 1) {
            saveUseCase(
                id = 8L,
                title = "Banco Actualizado",
                username = "marcos",
                password = "ClaveBanco!2026",
                url = "https://banco.es",
                notes = "Cuenta ahorro",
                category = CredentialCategory.BANKING,
                existingCreatedAtEpochMillis = 123_456L,
                nowEpochMillis = any()
            )
        }
    }

    @Test
    fun `aplicar la contrasena generada conserva el borrador y oculta la contrasena`() {
        val saveUseCase = mockk<SaveCredentialUseCase>()
        val evaluateStrength = EvaluatePasswordStrengthUseCase()
        val viewModel = CredentialFormViewModel(
            savedStateHandle = SavedStateHandle(),
            getCredentialByIdUseCase = mockk(),
            saveCredentialUseCase = saveUseCase,
            evaluatePasswordStrengthUseCase = evaluateStrength
        )
        viewModel.onTitleChange("Correo")
        viewModel.onUsernameChange("usuario")
        viewModel.onPasswordChange("Vieja")
        viewModel.onTogglePasswordVisibility()
        val draft = (viewModel.uiState.value as UiState.Success).data
        val generated = "Generada!ABC123"

        viewModel.onUseGeneratedPassword(generated)

        assertEquals(
            draft.copy(
                password = generated,
                isPasswordVisible = false,
                strengthResult = evaluateStrength(generated)
            ),
            (viewModel.uiState.value as UiState.Success).data
        )
    }
}

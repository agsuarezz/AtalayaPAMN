package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.core.security.SecureClipboardManager
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.repository.HibpCheckResult
import es.ulpgc.pamn.atalaya.domain.usecase.CheckPasswordBreachUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.DeleteCredentialResult
import es.ulpgc.pamn.atalaya.domain.usecase.DeleteCredentialUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.GetCredentialByIdUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.GetCredentialResult
import es.ulpgc.pamn.atalaya.ui.navigation.AtalayaDestination
import es.ulpgc.pamn.atalaya.ui.state.UiState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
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
class CredentialDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val credential = Credential(
        id = 10L,
        title = "Campus Virtual",
        username = "alvaro@ulpgc.es",
        password = "CampusPassword#2026",
        url = "https://cv.ulpgc.es",
        notes = "Acceso alumnos",
        category = CredentialCategory.EMAIL,
        createdAtEpochMillis = 100L,
        updatedAtEpochMillis = 200L
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `carga credencial alterna visibilidad copia sensible y elimina tras confirmacion`() = runTest {
        val getUseCase = mockk<GetCredentialByIdUseCase>()
        val deleteUseCase = mockk<DeleteCredentialUseCase>()
        val clipboard = mockk<SecureClipboardManager>(relaxed = true)

        coEvery { getUseCase(10L) } returns GetCredentialResult.Success(credential)
        coEvery { deleteUseCase(10L) } returns DeleteCredentialResult.Success

        val viewModel = CredentialDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(AtalayaDestination.ARG_CREDENTIAL_ID to 10L)),
            getCredentialByIdUseCase = getUseCase,
            deleteCredentialUseCase = deleteUseCase,
            checkPasswordBreachUseCase = mockk(),
            secureClipboardManager = clipboard
        )
        advanceUntilIdle()

        val initial = viewModel.uiState.value as UiState.Success
        assertEquals(credential, initial.data.credential)
        assertFalse(initial.data.isPasswordVisible)

        viewModel.onTogglePasswordVisibility()
        assertTrue((viewModel.uiState.value as UiState.Success).data.isPasswordVisible)

        viewModel.onCopyPassword("Contraseña")
        verify(exactly = 1) { clipboard.copySensitive("Contraseña", "CampusPassword#2026", any()) }
        assertEquals(
            R.string.vault_status_password_copied,
            (viewModel.uiState.value as UiState.Success).data.statusMessageRes
        )

        viewModel.onRequestDelete()
        assertTrue((viewModel.uiState.value as UiState.Success).data.showDeleteConfirmation)

        viewModel.events.test {
            viewModel.onConfirmDelete()
            advanceUntilIdle()
            assertEquals(CredentialDetailEvent.Deleted, awaitItem())
            coVerify(exactly = 1) { deleteUseCase(10L) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `credencial inexistente expone UiState Error`() = runTest {
        val getUseCase = mockk<GetCredentialByIdUseCase>()
        coEvery { getUseCase(999L) } returns GetCredentialResult.NotFound

        val viewModel = CredentialDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(AtalayaDestination.ARG_CREDENTIAL_ID to 999L)),
            getCredentialByIdUseCase = getUseCase,
            deleteCredentialUseCase = mockk(),
            checkPasswordBreachUseCase = mockk(),
            secureClipboardManager = mockk(relaxed = true)
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is UiState.Error)
        assertEquals(CredentialDetailViewModel.ERROR_NOT_FOUND, (state as UiState.Error).message)
    }

    @Test
    fun `comprobacion HIBP actualiza estado Safe Compromised y NetworkUnavailable`() = runTest {
        val getUseCase = mockk<GetCredentialByIdUseCase>()
        val breachUseCase = mockk<CheckPasswordBreachUseCase>()
        coEvery { getUseCase(10L) } returns GetCredentialResult.Success(credential)
        coEvery { breachUseCase("CampusPassword#2026") } returnsMany listOf(
            HibpCheckResult.Compromised(42),
            HibpCheckResult.Safe,
            HibpCheckResult.NetworkUnavailable
        )

        val viewModel = CredentialDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(AtalayaDestination.ARG_CREDENTIAL_ID to 10L)),
            getCredentialByIdUseCase = getUseCase,
            deleteCredentialUseCase = mockk(),
            checkPasswordBreachUseCase = breachUseCase,
            secureClipboardManager = mockk(relaxed = true)
        )
        advanceUntilIdle()

        viewModel.onCheckPasswordBreach()
        advanceUntilIdle()
        assertEquals(
            HibpUiState.Compromised(42),
            (viewModel.uiState.value as UiState.Success).data.hibpState
        )

        viewModel.onCheckPasswordBreach()
        advanceUntilIdle()
        assertEquals(
            HibpUiState.Safe,
            (viewModel.uiState.value as UiState.Success).data.hibpState
        )

        viewModel.onCheckPasswordBreach()
        advanceUntilIdle()
        assertEquals(
            HibpUiState.NetworkUnavailable,
            (viewModel.uiState.value as UiState.Success).data.hibpState
        )
    }
}

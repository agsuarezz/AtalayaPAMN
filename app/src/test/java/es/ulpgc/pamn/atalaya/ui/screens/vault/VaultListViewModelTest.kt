package es.ulpgc.pamn.atalaya.ui.screens.vault

import app.cash.turbine.test
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.core.security.SecureClipboardManager
import es.ulpgc.pamn.atalaya.core.security.VaultSessionManager
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.repository.VaultRepository
import es.ulpgc.pamn.atalaya.domain.usecase.LockVaultUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.ObserveFilteredCredentialsUseCase
import es.ulpgc.pamn.atalaya.ui.state.UiState
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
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
class VaultListViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val sampleCredentials = listOf(
        Credential(
            id = 1L,
            title = "GitHub",
            username = "agsuarezz",
            password = "GitPassword#1",
            category = CredentialCategory.WORK,
            createdAtEpochMillis = 10L,
            updatedAtEpochMillis = 20L
        ),
        Credential(
            id = 2L,
            title = "Banco",
            username = "marcos",
            password = "BankPassword#2",
            category = CredentialCategory.BANKING,
            createdAtEpochMillis = 30L,
            updatedAtEpochMillis = 40L
        )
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
    fun `emite credenciales filtradas por busqueda y categoria y muestra aviso al copiar`() = runTest {
        val credentialsFlow = MutableStateFlow(sampleCredentials)
        val repository = mockk<VaultRepository>()
        every { repository.observeCredentials() } returns credentialsFlow
        val clipboard = mockk<SecureClipboardManager>(relaxed = true)
        val sessionManager = VaultSessionManager().apply { unlock(ByteArray(32) { 1 }) }

        val viewModel = VaultListViewModel(
            vaultRepository = repository,
            observeFilteredCredentialsUseCase = ObserveFilteredCredentialsUseCase(repository),
            lockVaultUseCase = LockVaultUseCase(sessionManager),
            secureClipboardManager = clipboard,
            sessionManager = sessionManager
        )

        viewModel.uiState.test {
            assertEquals(UiState.Loading, awaitItem())

            val loaded = awaitItem() as UiState.Success
            assertEquals(2, loaded.data.totalCount)
            assertEquals(2, loaded.data.credentials.size)

            viewModel.onCategorySelected(CredentialCategory.BANKING)
            val byCategory = awaitItem() as UiState.Success
            assertEquals(listOf(sampleCredentials[1]), byCategory.data.credentials)

            viewModel.onClearFilters()
            val cleared = awaitItem() as UiState.Success
            assertEquals(2, cleared.data.credentials.size)

            viewModel.onQueryChange("github")
            val byQuery = awaitItem() as UiState.Success
            assertEquals(listOf(sampleCredentials[0]), byQuery.data.credentials)

            viewModel.onCopyPassword(sampleCredentials[0], "Contraseña")
            val afterCopy = awaitItem() as UiState.Success
            assertEquals(R.string.vault_status_password_copied, afterCopy.data.statusBanner?.messageRes)
            verify(exactly = 1) {
                clipboard.copySensitive("Contraseña", "GitPassword#1", any())
            }

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onLockVault limpia portapapeles bloquea sesion y emite evento NavigateToUnlock`() = runTest {
        val repository = mockk<VaultRepository>()
        every { repository.observeCredentials() } returns MutableStateFlow(emptyList())
        val clipboard = mockk<SecureClipboardManager>(relaxed = true)
        val sessionManager = VaultSessionManager().apply { unlock(ByteArray(32) { 2 }) }

        val viewModel = VaultListViewModel(
            vaultRepository = repository,
            observeFilteredCredentialsUseCase = ObserveFilteredCredentialsUseCase(repository),
            lockVaultUseCase = LockVaultUseCase(sessionManager),
            secureClipboardManager = clipboard,
            sessionManager = sessionManager
        )

        viewModel.events.test {
            viewModel.onLockVault()
            advanceUntilIdle()

            assertEquals(VaultListEvent.NavigateToUnlock, awaitItem())
            assertFalse(sessionManager.isUnlocked.value)
            verify(exactly = 1) { clipboard.clearClipboard() }

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `error al leer base de datos expone UiState Error`() = runTest {
        val repository = mockk<VaultRepository>()
        every { repository.observeCredentials() } returns flow {
            throw IllegalStateException("BD corrupta")
        }
        val clipboard = mockk<SecureClipboardManager>(relaxed = true)
        val sessionManager = VaultSessionManager().apply { unlock(ByteArray(32) { 3 }) }

        val viewModel = VaultListViewModel(
            vaultRepository = repository,
            observeFilteredCredentialsUseCase = ObserveFilteredCredentialsUseCase(repository),
            lockVaultUseCase = LockVaultUseCase(sessionManager),
            secureClipboardManager = clipboard,
            sessionManager = sessionManager
        )

        viewModel.uiState.test {
            assertEquals(UiState.Loading, awaitItem())
            val errorState = awaitItem()
            assertTrue(errorState is UiState.Error)
            cancelAndIgnoreRemainingEvents()
        }
    }
}

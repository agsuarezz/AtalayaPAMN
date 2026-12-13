package es.ulpgc.pamn.atalaya.ui.screens.generator

import app.cash.turbine.test
import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.SecureClipboardManager
import es.ulpgc.pamn.atalaya.domain.model.GeneratedPassword
import es.ulpgc.pamn.atalaya.domain.model.PasswordCharacterGroup
import es.ulpgc.pamn.atalaya.domain.model.PasswordGeneratorOptions
import es.ulpgc.pamn.atalaya.domain.usecase.EvaluatePasswordStrengthUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.GeneratePasswordUseCase
import es.ulpgc.pamn.atalaya.ui.state.UiState
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.security.ProviderException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GeneratorViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val dispatchers = object : DispatcherProvider {
        override val main = testDispatcher
        override val io = testDispatcher
        override val default = testDispatcher
    }
    private val generatePassword = mockk<GeneratePasswordUseCase>()
    private val clipboard = mockk<SecureClipboardManager>(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `genera copia como sensible e invalida el resultado al cambiar opciones`() = runTest {
        val options = PasswordGeneratorOptions(length = 24)
        val password = "ClaveDePrueba!2026_$%ABC"
        val generated = GeneratedPassword(password, EvaluatePasswordStrengthUseCase()(password))
        every { generatePassword(options) } returns generated
        val viewModel = GeneratorViewModel(generatePassword, clipboard, dispatchers)

        viewModel.uiState.test {
            assertNull(awaitItem().result)
            viewModel.onLengthChange(24)
            assertEquals(options, awaitItem().options)

            viewModel.onGenerate()
            viewModel.onGenerate()
            assertEquals(UiState.Loading, awaitItem().result)
            assertEquals(UiState.Success(generated), awaitItem().result)

            viewModel.onCopy("Contraseña")
            assertTrue(awaitItem().isCopied)
            verify(exactly = 1) {
                clipboard.copySensitive("Contraseña", password, 30_000L)
            }

            viewModel.onGroupChange(PasswordCharacterGroup.SYMBOLS, false)
            assertNull(awaitItem().result)
            viewModel.onCopy("Contraseña")
            verify(exactly = 1) { clipboard.copySensitive(any(), any(), any()) }
            verify(exactly = 1) { generatePassword(options) }
        }
    }

    @Test
    fun `ignora la generacion cuando no hay conjuntos seleccionados`() = runTest {
        val viewModel = GeneratorViewModel(generatePassword, clipboard, dispatchers)
        PasswordCharacterGroup.entries.forEach { viewModel.onGroupChange(it, false) }

        viewModel.onGenerate()

        assertNull(viewModel.uiState.value.result)
        verify(exactly = 0) { generatePassword(any()) }
    }

    @Test
    fun `expone un error de generacion y permite reintentar`() = runTest {
        val password = "ClaveDePrueba123!ABC"
        val generated = GeneratedPassword(password, EvaluatePasswordStrengthUseCase()(password))
        every { generatePassword(any()) } throws ProviderException() andThen generated
        val viewModel = GeneratorViewModel(generatePassword, clipboard, dispatchers)

        viewModel.uiState.test {
            awaitItem()
            viewModel.onGenerate()
            assertEquals(UiState.Loading, awaitItem().result)
            assertTrue(awaitItem().result is UiState.Error)
            viewModel.onGenerate()
            assertEquals(UiState.Loading, awaitItem().result)
            assertEquals(UiState.Success(generated), awaitItem().result)
        }
    }
}

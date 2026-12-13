package es.ulpgc.pamn.atalaya.ui.navigation

import androidx.lifecycle.viewModelScope
import es.ulpgc.pamn.atalaya.core.security.CryptoException
import es.ulpgc.pamn.atalaya.core.security.SecureClipboardManager
import es.ulpgc.pamn.atalaya.core.security.VaultSessionManager
import es.ulpgc.pamn.atalaya.domain.model.AutoLockSettings
import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import es.ulpgc.pamn.atalaya.domain.model.InactivityTimeout
import es.ulpgc.pamn.atalaya.domain.repository.AutoLockSettingsRepository
import es.ulpgc.pamn.atalaya.domain.sensor.VaultSensors
import es.ulpgc.pamn.atalaya.domain.usecase.LockVaultUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.ObserveSensorAutoLockUseCase
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VaultAutoLockViewModelTest {
    private val session = VaultSessionManager()
    private val clipboard = mockk<SecureClipboardManager>(relaxed = true)
    private val settings = MutableStateFlow(AutoLockSettings())
    private val proximity = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)
    private lateinit var viewModel: VaultAutoLockViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        val repository = mockk<AutoLockSettingsRepository>()
        every { repository.settings } returns settings
        val sensors = mockk<VaultSensors>()
        every { sensors.availableTriggers } returns setOf(AutoLockTrigger.POCKET)
        every { sensors.proximity } returns proximity
        viewModel = VaultAutoLockViewModel(
            session, repository, ObserveSensorAutoLockUseCase(sensors),
            LockVaultUseCase(session, clipboard), clipboard
        )
    }

    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun `al salir bloquea inmediatamente e invalida la autenticacion en curso`() = runTest {
        viewModel.onForeground()
        session.unlock(ByteArray(32))
        val attempt = session.beginUnlock()

        viewModel.onBackground()

        assertFalse(viewModel.isUnlocked.value)
        assertThrows(CryptoException.VaultLockedException::class.java) { session.withDek { Unit } }
        verify(exactly = 1) { clipboard.clearClipboard() }
        viewModel.onForeground()
        assertThrows(CryptoException.VaultLockedException::class.java) {
            session.unlock(ByteArray(32), attempt)
        }
    }

    @Test
    fun `la interaccion reinicia el temporizador configurado`() = runTest {
        settings.value = AutoLockSettings(inactivityTimeout = InactivityTimeout.THIRTY_SECONDS)
        viewModel.onForeground()
        session.unlock(ByteArray(32))
        runCurrent()

        advanceTimeBy(29_000)
        viewModel.onUserInteraction()
        runCurrent()
        advanceTimeBy(29_999)
        assertTrue(viewModel.isUnlocked.value)
        advanceTimeBy(1)
        runCurrent()

        assertFalse(viewModel.isUnlocked.value)
        verify(exactly = 1) { clipboard.clearClipboard() }
    }

    @Test
    fun `registra proximidad al habilitarla y libera el sensor al bloquear`() = runTest {
        viewModel.onForeground()
        session.unlock(ByteArray(32))
        runCurrent()
        assertEquals(0, proximity.subscriptionCount.value)

        settings.value = AutoLockSettings(enabledTriggers = setOf(AutoLockTrigger.POCKET))
        runCurrent()
        assertEquals(1, proximity.subscriptionCount.value)
        proximity.emit(false)
        runCurrent()
        assertTrue(viewModel.isUnlocked.value)
        proximity.emit(true)
        runCurrent()

        assertFalse(viewModel.isUnlocked.value)
        assertEquals(0, proximity.subscriptionCount.value)
        verify(exactly = 1) { clipboard.clearClipboard() }
    }

    @Test
    fun `suspendLockForSystemPicker omite solo un onBackground para el selector SAF`() = runTest {
        viewModel.onForeground()
        session.unlock(ByteArray(32))
        runCurrent()

        viewModel.suspendLockForSystemPicker()
        viewModel.onBackground()
        assertTrue(viewModel.isUnlocked.value)

        viewModel.onForeground()
        viewModel.onBackground()
        assertFalse(viewModel.isUnlocked.value)
        verify(exactly = 1) { clipboard.clearClipboard() }
    }
}

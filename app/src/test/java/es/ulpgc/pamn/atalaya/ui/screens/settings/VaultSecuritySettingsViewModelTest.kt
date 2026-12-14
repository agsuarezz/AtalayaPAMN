package es.ulpgc.pamn.atalaya.ui.screens.settings

import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.BiometricAvailability
import es.ulpgc.pamn.atalaya.domain.usecase.AuthInitialInfo
import es.ulpgc.pamn.atalaya.domain.usecase.CompleteBiometricEnrollmentUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.DisableBiometricsUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.GetAuthInitialStateUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.PrepareBiometricEnrollmentUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import javax.crypto.Cipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VaultSecuritySettingsViewModelTest {
    @Test
    fun `cancelar el dialogo no registra la biometria y conserva desactivado el control`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val getState = mockk<GetAuthInitialStateUseCase>()
        coEvery { getState() } returns AuthInitialInfo(true, BiometricAvailability.AVAILABLE, false, false)
        val prepare = mockk<PrepareBiometricEnrollmentUseCase>()
        val upload = mockk<CompleteBiometricEnrollmentUseCase>()
        val disable = mockk<DisableBiometricsUseCase>(relaxed = true)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        coEvery { prepare() } returns cipher
        val viewModel = VaultSecuritySettingsViewModel(
            getState, prepare, upload, disable, mockk(), object : DispatcherProvider {
                override val main = dispatcher
                override val io = dispatcher
                override val default = dispatcher
            }
        )
        try {
            runCurrent()
            viewModel.biometricPrompts.test {
                viewModel.onBiometricChanged(true)
                assertEquals(cipher, awaitItem())
                viewModel.onBiometricCancelled()
                runCurrent()
                assertEquals(R.string.auth_warning_biometric_enroll_cancelled, viewModel.state.value.biometricMessage)
                assertFalse(viewModel.state.value.biometricsEnabled)
                assertFalse(viewModel.state.value.biometricBusy)
            }
            coVerify(exactly = 0) { upload(any(), any()) }
        } finally {
            viewModel.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }
}

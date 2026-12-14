package es.ulpgc.pamn.atalaya.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.BiometricAvailability
import es.ulpgc.pamn.atalaya.domain.usecase.ChangeMasterPasswordResult
import es.ulpgc.pamn.atalaya.domain.usecase.ChangeMasterPasswordUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.CompleteBiometricEnrollmentUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.DisableBiometricsUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.GetAuthInitialStateUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.PrepareBiometricEnrollmentUseCase
import javax.crypto.Cipher
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class VaultSecurityContent(
    val biometricsAvailable: Boolean = false,
    val biometricsEnabled: Boolean = false,
    val loadingBiometrics: Boolean = true,
    val biometricBusy: Boolean = false,
    val biometricMessage: Int? = null,
    val changingMaster: Boolean = false,
    val masterResult: ChangeMasterPasswordResult? = null
)

@HiltViewModel
class VaultSecuritySettingsViewModel @Inject constructor(
    private val getAuthInitialState: GetAuthInitialStateUseCase,
    private val prepareEnrollment: PrepareBiometricEnrollmentUseCase,
    private val completeEnrollment: CompleteBiometricEnrollmentUseCase,
    private val disableBiometrics: DisableBiometricsUseCase,
    private val changeMaster: ChangeMasterPasswordUseCase,
    private val dispatchers: DispatcherProvider
) : ViewModel() {
    private val _state = MutableStateFlow(VaultSecurityContent())
    val state = _state.asStateFlow()
    private val prompts = Channel<Cipher>(Channel.BUFFERED)
    val biometricPrompts = prompts.receiveAsFlow()

    init {
        viewModelScope.launch { refreshBiometrics() }
    }

    fun onBiometricChanged(enabled: Boolean) {
        val state = _state.value
        if (state.biometricBusy || state.loadingBiometrics || state.biometricsEnabled == enabled) return
        if (enabled && !state.biometricsAvailable) return
        _state.update { it.copy(biometricBusy = true, biometricMessage = null) }
        viewModelScope.launch {
            try {
                if (enabled) {
                    prompts.send(prepareEnrollment())
                } else {
                    disableBiometrics()
                    refreshBiometrics()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                refreshBiometrics(R.string.settings_biometric_error)
            }
        }
    }

    fun onBiometricAuthenticated(cipher: Cipher) {
        if (!_state.value.biometricBusy) return
        viewModelScope.launch {
            try {
                completeEnrollment(cipher)
                refreshBiometrics()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                finishFailedEnrollment(R.string.settings_biometric_error)
            }
        }
    }

    fun onBiometricCancelled() = onBiometricFailed(R.string.auth_warning_biometric_enroll_cancelled)

    fun onBiometricFailed(message: Int = R.string.settings_biometric_error) {
        if (_state.value.biometricBusy) viewModelScope.launch { finishFailedEnrollment(message) }
    }

    fun onChangeMaster(current: CharArray, replacement: CharArray) {
        if (_state.value.changingMaster) {
            current.fill('\u0000')
            replacement.fill('\u0000')
            return
        }
        _state.update { it.copy(changingMaster = true, masterResult = null) }
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = changeMaster(current, replacement)
            _state.update { it.copy(changingMaster = false, masterResult = result) }
        }
    }

    fun onDismissMasterResult() {
        _state.update { it.copy(masterResult = null) }
    }

    private suspend fun refreshBiometrics(message: Int? = null) {
        try {
            val info = withContext(dispatchers.default) { getAuthInitialState() }
            _state.update {
                it.copy(
                    biometricsAvailable = info.biometricAvailability == BiometricAvailability.AVAILABLE,
                    biometricsEnabled = info.isBiometricEnrolledInVault,
                    loadingBiometrics = false,
                    biometricBusy = false,
                    biometricMessage = message
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _state.update {
                it.copy(loadingBiometrics = false, biometricBusy = false, biometricMessage = R.string.settings_biometric_error)
            }
        }
    }

    private suspend fun finishFailedEnrollment(message: Int) {
        try {
            disableBiometrics()
            refreshBiometrics(message)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            refreshBiometrics(R.string.settings_biometric_error)
        }
    }
}

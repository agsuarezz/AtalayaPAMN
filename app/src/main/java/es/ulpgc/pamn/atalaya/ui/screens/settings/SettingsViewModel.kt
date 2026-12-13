package es.ulpgc.pamn.atalaya.ui.screens.settings

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.BiometricAvailability
import es.ulpgc.pamn.atalaya.core.security.BiometricAvailabilityChecker
import es.ulpgc.pamn.atalaya.core.security.KeystoreManager
import es.ulpgc.pamn.atalaya.domain.model.AutoLockSettings
import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import es.ulpgc.pamn.atalaya.domain.model.InactivityTimeout
import es.ulpgc.pamn.atalaya.domain.model.MIN_MASTER_PASSWORD_LENGTH
import es.ulpgc.pamn.atalaya.domain.model.PasswordStrengthResult
import es.ulpgc.pamn.atalaya.domain.repository.AutoLockSettingsRepository
import es.ulpgc.pamn.atalaya.domain.repository.VaultMetaRepository
import es.ulpgc.pamn.atalaya.domain.sensor.VaultSensors
import es.ulpgc.pamn.atalaya.domain.usecase.ChangeMasterPasswordResult
import es.ulpgc.pamn.atalaya.domain.usecase.ChangeMasterPasswordUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.CompleteBiometricEnrollmentUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.DisableBiometricsUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.EvaluatePasswordStrengthUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.ExportBackupResult
import es.ulpgc.pamn.atalaya.domain.usecase.ExportVaultBackupUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.ImportBackupResult
import es.ulpgc.pamn.atalaya.domain.usecase.ImportVaultBackupUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.PrepareBiometricEnrollmentUseCase
import es.ulpgc.pamn.atalaya.ui.state.UiState
import java.io.IOException
import javax.crypto.Cipher
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Mensaje de resultado mostrado en la pantalla de ajustes en formato terminal. */
sealed interface SettingsFeedback {
    val isError: Boolean

    data class Resource(
        @param:StringRes val messageRes: Int,
        override val isError: Boolean = false
    ) : SettingsFeedback

    data class ExportSuccess(val credentialCount: Int) : SettingsFeedback {
        override val isError: Boolean = false
    }

    data class ImportSuccess(val importedCount: Int, val skippedCount: Int) : SettingsFeedback {
        override val isError: Boolean = false
    }
}

/** Diálogo modal activo en la pantalla de ajustes. */
sealed interface SettingsDialog {
    data class ChangeMasterPassword(
        @param:StringRes val errorRes: Int? = null,
        val isProcessing: Boolean = false
    ) : SettingsDialog

    data class ExportBackup(
        @param:StringRes val errorRes: Int? = null,
        val isProcessing: Boolean = false
    ) : SettingsDialog

    data class ImportBackup(
        @param:StringRes val errorRes: Int? = null,
        val isProcessing: Boolean = false
    ) : SettingsDialog
}

/** Estado de la pantalla de ajustes de seguridad. */
data class SettingsContent(
    val settings: AutoLockSettings,
    val availableTriggers: Set<AutoLockTrigger>,
    val saveFailed: Boolean = false,
    val biometricEnabled: Boolean = false,
    val biometricAvailability: BiometricAvailability = BiometricAvailability.UNAVAILABLE,
    val biometricBusy: Boolean = false,
    val backupBusy: Boolean = false,
    val feedback: SettingsFeedback? = null,
    val activeDialog: SettingsDialog? = null
)

/** Eventos efímeros hacia la UI (diálogo biométrico hardware y selector SAF). */
sealed interface SettingsEvent {
    data class LaunchBiometricEnrollment(val cipher: Cipher) : SettingsEvent
    data class LaunchCreateBackupDocument(val suggestedFileName: String) : SettingsEvent
}

private data class SecurityPanelState(
    val saveFailed: Boolean = false,
    val biometricEnabled: Boolean = false,
    val biometricAvailability: BiometricAvailability = BiometricAvailability.UNAVAILABLE,
    val biometricBusy: Boolean = false,
    val backupBusy: Boolean = false,
    val feedback: SettingsFeedback? = null,
    val activeDialog: SettingsDialog? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: AutoLockSettingsRepository,
    sensors: VaultSensors,
    private val vaultMetaRepository: VaultMetaRepository,
    private val biometricAvailabilityChecker: BiometricAvailabilityChecker,
    private val keystoreManager: KeystoreManager,
    private val prepareBiometricEnrollmentUseCase: PrepareBiometricEnrollmentUseCase,
    private val completeBiometricEnrollmentUseCase: CompleteBiometricEnrollmentUseCase,
    private val disableBiometricsUseCase: DisableBiometricsUseCase,
    private val changeMasterPasswordUseCase: ChangeMasterPasswordUseCase,
    private val exportVaultBackupUseCase: ExportVaultBackupUseCase,
    private val importVaultBackupUseCase: ImportVaultBackupUseCase,
    private val evaluatePasswordStrengthUseCase: EvaluatePasswordStrengthUseCase,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    private val availableTriggers = sensors.availableTriggers
    private val panelState = MutableStateFlow(SecurityPanelState())

    private var pendingExportBytes: ByteArray? = null
    private var pendingExportCount: Int = 0
    private var pendingImportBytes: ByteArray? = null

    private val _events = MutableSharedFlow<SettingsEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<SettingsEvent> = _events.asSharedFlow()

    val uiState = combine<AutoLockSettings, SecurityPanelState, UiState<SettingsContent>>(
        repository.settings,
        panelState
    ) { settings, panel ->
        UiState.Success(
            SettingsContent(
                settings = settings,
                availableTriggers = availableTriggers,
                saveFailed = panel.saveFailed,
                biometricEnabled = panel.biometricEnabled,
                biometricAvailability = panel.biometricAvailability,
                biometricBusy = panel.biometricBusy,
                backupBusy = panel.backupBusy,
                feedback = panel.feedback,
                activeDialog = panel.activeDialog
            )
        )
    }
        .catch { error ->
            if (error is IOException) emit(UiState.Error("settings_read_error")) else throw error
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    init {
        refreshBiometricState()
    }

    fun refreshBiometricState() {
        viewModelScope.launch {
            val availability = biometricAvailabilityChecker.checkAvailability()
            val metadata = runCatching { vaultMetaRepository.getMetadata() }.getOrNull()
            val hasKey = runCatching { keystoreManager.hasBiometricKey() }.getOrDefault(false)
            val enabled = availability == BiometricAvailability.AVAILABLE &&
                metadata?.biometricWrappedDek != null &&
                hasKey
            panelState.update {
                it.copy(
                    biometricAvailability = availability,
                    biometricEnabled = enabled
                )
            }
        }
    }

    fun evaluateStrength(password: String): PasswordStrengthResult =
        evaluatePasswordStrengthUseCase(password)

    fun onTriggerChange(trigger: AutoLockTrigger, enabled: Boolean) {
        if (trigger in availableTriggers) persist { repository.setTriggerEnabled(trigger, enabled) }
    }

    fun onInactivityTimeoutChange(timeout: InactivityTimeout) {
        persist { repository.setInactivityTimeout(timeout) }
    }

    fun onScanlinesChange(enabled: Boolean) {
        persist { repository.setScanlinesEnabled(enabled) }
    }

    fun onBiometricToggle(enabled: Boolean) {
        val current = panelState.value
        if (current.biometricBusy || current.biometricAvailability != BiometricAvailability.AVAILABLE) {
            return
        }

        if (enabled) {
            panelState.update { it.copy(biometricBusy = true, feedback = null) }
            viewModelScope.launch {
                try {
                    val cipher = prepareBiometricEnrollmentUseCase()
                    _events.tryEmit(SettingsEvent.LaunchBiometricEnrollment(cipher))
                } catch (_: Throwable) {
                    panelState.update {
                        it.copy(
                            biometricBusy = false,
                            feedback = SettingsFeedback.Resource(
                                R.string.settings_biometrics_error,
                                isError = true
                            )
                        )
                    }
                }
            }
        } else {
            panelState.update { it.copy(biometricBusy = true, feedback = null) }
            viewModelScope.launch {
                try {
                    disableBiometricsUseCase()
                    panelState.update {
                        it.copy(
                            biometricBusy = false,
                            biometricEnabled = false,
                            feedback = SettingsFeedback.Resource(R.string.settings_biometrics_disabled_ok)
                        )
                    }
                } catch (_: Throwable) {
                    panelState.update {
                        it.copy(
                            biometricBusy = false,
                            feedback = SettingsFeedback.Resource(
                                R.string.settings_biometrics_error,
                                isError = true
                            )
                        )
                    }
                }
            }
        }
    }

    fun onBiometricEnrollmentAuthenticated(cipher: Cipher) {
        viewModelScope.launch {
            try {
                completeBiometricEnrollmentUseCase(cipher)
                panelState.update {
                    it.copy(
                        biometricBusy = false,
                        biometricEnabled = true,
                        feedback = SettingsFeedback.Resource(R.string.settings_biometrics_enabled_ok)
                    )
                }
            } catch (_: Throwable) {
                panelState.update {
                    it.copy(
                        biometricBusy = false,
                        biometricEnabled = false,
                        feedback = SettingsFeedback.Resource(
                            R.string.settings_biometrics_error,
                            isError = true
                        )
                    )
                }
            }
        }
    }

    fun onBiometricEnrollmentCancelled() {
        panelState.update {
            it.copy(
                biometricBusy = false,
                feedback = SettingsFeedback.Resource(R.string.settings_biometrics_cancelled)
            )
        }
    }

    fun onBiometricEnrollmentError() {
        panelState.update {
            it.copy(
                biometricBusy = false,
                feedback = SettingsFeedback.Resource(
                    R.string.settings_biometrics_error,
                    isError = true
                )
            )
        }
    }

    fun onOpenChangeMasterPasswordDialog() {
        panelState.update {
            it.copy(
                activeDialog = SettingsDialog.ChangeMasterPassword(),
                feedback = null
            )
        }
    }

    fun onSubmitChangeMasterPassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ) {
        val currentDialog = panelState.value.activeDialog as? SettingsDialog.ChangeMasterPassword
            ?: return
        if (currentDialog.isProcessing) return

        panelState.update {
            it.copy(activeDialog = SettingsDialog.ChangeMasterPassword(isProcessing = true))
        }

        viewModelScope.launch {
            val result = changeMasterPasswordUseCase(
                currentPassword = currentPassword.toCharArray(),
                newPassword = newPassword.toCharArray(),
                confirmNewPassword = confirmPassword.toCharArray()
            )
            when (result) {
                ChangeMasterPasswordResult.Success -> {
                    panelState.update {
                        it.copy(
                            activeDialog = null,
                            feedback = SettingsFeedback.Resource(R.string.settings_master_changed_ok)
                        )
                    }
                }
                ChangeMasterPasswordResult.InvalidCurrentPassword -> {
                    panelState.update {
                        it.copy(
                            activeDialog = SettingsDialog.ChangeMasterPassword(
                                errorRes = R.string.settings_master_error_current
                            )
                        )
                    }
                }
                ChangeMasterPasswordResult.NewPasswordTooShort -> {
                    panelState.update {
                        it.copy(
                            activeDialog = SettingsDialog.ChangeMasterPassword(
                                errorRes = R.string.settings_master_error_short
                            )
                        )
                    }
                }
                ChangeMasterPasswordResult.PasswordsMismatch -> {
                    panelState.update {
                        it.copy(
                            activeDialog = SettingsDialog.ChangeMasterPassword(
                                errorRes = R.string.settings_master_error_mismatch
                            )
                        )
                    }
                }
                ChangeMasterPasswordResult.VaultLocked,
                is ChangeMasterPasswordResult.Error -> {
                    panelState.update {
                        it.copy(
                            activeDialog = null,
                            feedback = SettingsFeedback.Resource(
                                R.string.settings_master_error_generic,
                                isError = true
                            )
                        )
                    }
                }
            }
        }
    }

    fun onOpenExportBackupDialog() {
        if (panelState.value.backupBusy) return
        panelState.update {
            it.copy(
                activeDialog = SettingsDialog.ExportBackup(),
                feedback = null
            )
        }
    }

    fun onSubmitExportBackup(password: String, confirmPassword: String) {
        val currentDialog = panelState.value.activeDialog as? SettingsDialog.ExportBackup ?: return
        if (currentDialog.isProcessing) return

        if (password.length < MIN_MASTER_PASSWORD_LENGTH) {
            panelState.update {
                it.copy(activeDialog = SettingsDialog.ExportBackup(errorRes = R.string.settings_backup_error_short))
            }
            return
        }
        if (password != confirmPassword) {
            panelState.update {
                it.copy(activeDialog = SettingsDialog.ExportBackup(errorRes = R.string.settings_backup_error_mismatch))
            }
            return
        }

        panelState.update {
            it.copy(
                backupBusy = true,
                activeDialog = SettingsDialog.ExportBackup(isProcessing = true)
            )
        }

        viewModelScope.launch {
            when (val result = exportVaultBackupUseCase(password.toCharArray())) {
                is ExportBackupResult.Success -> {
                    pendingExportBytes = result.backupBytes
                    pendingExportCount = result.credentialCount
                    panelState.update { it.copy(activeDialog = null) }
                    _events.tryEmit(SettingsEvent.LaunchCreateBackupDocument(DEFAULT_BACKUP_FILENAME))
                }
                ExportBackupResult.PasswordTooShort -> {
                    panelState.update {
                        it.copy(
                            backupBusy = false,
                            activeDialog = SettingsDialog.ExportBackup(
                                errorRes = R.string.settings_backup_error_short
                            )
                        )
                    }
                }
                ExportBackupResult.VaultLocked,
                is ExportBackupResult.Error -> {
                    panelState.update {
                        it.copy(
                            backupBusy = false,
                            activeDialog = null,
                            feedback = SettingsFeedback.Resource(
                                R.string.settings_backup_error_io,
                                isError = true
                            )
                        )
                    }
                }
            }
        }
    }

    fun onWritePendingExport(writer: suspend (ByteArray) -> Unit) {
        val bytes = pendingExportBytes
        val count = pendingExportCount
        if (bytes == null) {
            panelState.update { it.copy(backupBusy = false) }
            return
        }
        viewModelScope.launch {
            try {
                withContext(dispatchers.io) {
                    writer(bytes)
                }
                panelState.update {
                    it.copy(
                        backupBusy = false,
                        feedback = SettingsFeedback.ExportSuccess(count)
                    )
                }
            } catch (_: Throwable) {
                panelState.update {
                    it.copy(
                        backupBusy = false,
                        feedback = SettingsFeedback.Resource(
                            R.string.settings_backup_error_io,
                            isError = true
                        )
                    )
                }
            } finally {
                clearPendingExport()
            }
        }
    }

    fun onExportPickerCancelled() {
        clearPendingExport()
        panelState.update {
            it.copy(
                backupBusy = false,
                feedback = SettingsFeedback.Resource(R.string.settings_backup_cancelled)
            )
        }
    }

    fun onBackupFileLoaded(bytes: ByteArray) {
        pendingImportBytes = bytes
        panelState.update {
            it.copy(
                backupBusy = false,
                activeDialog = SettingsDialog.ImportBackup(),
                feedback = null
            )
        }
    }

    fun onImportFileReadError(tooLarge: Boolean = false) {
        clearPendingImport()
        panelState.update {
            it.copy(
                backupBusy = false,
                activeDialog = null,
                feedback = SettingsFeedback.Resource(
                    messageRes = if (tooLarge) {
                        R.string.settings_backup_error_too_large
                    } else {
                        R.string.settings_backup_error_io
                    },
                    isError = true
                )
            )
        }
    }

    fun onImportPickerCancelled() {
        clearPendingImport()
        panelState.update {
            it.copy(
                backupBusy = false,
                feedback = SettingsFeedback.Resource(R.string.settings_backup_cancelled)
            )
        }
    }

    fun onSubmitImportBackup(password: String) {
        val currentDialog = panelState.value.activeDialog as? SettingsDialog.ImportBackup ?: return
        if (currentDialog.isProcessing) return
        val bytes = pendingImportBytes ?: run {
            panelState.update { it.copy(activeDialog = null) }
            return
        }

        if (password.isEmpty()) {
            panelState.update {
                it.copy(
                    activeDialog = SettingsDialog.ImportBackup(
                        errorRes = R.string.settings_backup_error_password_empty
                    )
                )
            }
            return
        }

        panelState.update {
            it.copy(
                backupBusy = true,
                activeDialog = SettingsDialog.ImportBackup(isProcessing = true)
            )
        }

        viewModelScope.launch {
            when (val result = importVaultBackupUseCase(bytes, password.toCharArray())) {
                is ImportBackupResult.Success -> {
                    clearPendingImport()
                    panelState.update {
                        it.copy(
                            backupBusy = false,
                            activeDialog = null,
                            feedback = SettingsFeedback.ImportSuccess(
                                importedCount = result.importedCount,
                                skippedCount = result.skippedCount
                            )
                        )
                    }
                }
                ImportBackupResult.InvalidPasswordOrTampered -> {
                    panelState.update {
                        it.copy(
                            backupBusy = false,
                            activeDialog = SettingsDialog.ImportBackup(
                                errorRes = R.string.settings_backup_error_bad_password
                            )
                        )
                    }
                }
                ImportBackupResult.InvalidFormat -> {
                    clearPendingImport()
                    panelState.update {
                        it.copy(
                            backupBusy = false,
                            activeDialog = null,
                            feedback = SettingsFeedback.Resource(
                                R.string.settings_backup_error_invalid_format,
                                isError = true
                            )
                        )
                    }
                }
                ImportBackupResult.VaultLocked,
                is ImportBackupResult.Error -> {
                    clearPendingImport()
                    panelState.update {
                        it.copy(
                            backupBusy = false,
                            activeDialog = null,
                            feedback = SettingsFeedback.Resource(
                                R.string.settings_backup_error_io,
                                isError = true
                            )
                        )
                    }
                }
            }
        }
    }

    fun onDismissDialog() {
        clearPendingImport()
        panelState.update { it.copy(activeDialog = null, backupBusy = false) }
    }

    fun onDismissFeedback() {
        panelState.update { it.copy(feedback = null) }
    }

    private fun persist(write: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                write()
                panelState.update { it.copy(saveFailed = false) }
            } catch (_: IOException) {
                panelState.update { it.copy(saveFailed = true) }
            }
        }
    }

    private fun clearPendingExport() {
        pendingExportBytes?.fill(0)
        pendingExportBytes = null
        pendingExportCount = 0
    }

    private fun clearPendingImport() {
        pendingImportBytes?.fill(0)
        pendingImportBytes = null
    }

    override fun onCleared() {
        clearPendingExport()
        clearPendingImport()
        super.onCleared()
    }

    companion object {
        const val DEFAULT_BACKUP_FILENAME = "atalaya-backup.atalaya.json"
        const val MAX_BACKUP_FILE_BYTES = 5 * 1024 * 1024
    }
}

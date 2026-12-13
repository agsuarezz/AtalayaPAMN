package es.ulpgc.pamn.atalaya.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.ulpgc.pamn.atalaya.core.security.SecureClipboardManager
import es.ulpgc.pamn.atalaya.core.security.VaultSessionManager
import es.ulpgc.pamn.atalaya.domain.model.AutoLockSettings
import es.ulpgc.pamn.atalaya.domain.repository.AutoLockSettingsRepository
import es.ulpgc.pamn.atalaya.domain.usecase.LockVaultUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.ObserveSensorAutoLockUseCase
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Coordina el bloqueo de la actividad única, cualquiera que sea el destino abierto. */
@HiltViewModel
class VaultAutoLockViewModel @Inject constructor(
    private val sessionManager: VaultSessionManager,
    settingsRepository: AutoLockSettingsRepository,
    private val observeSensorAutoLock: ObserveSensorAutoLockUseCase,
    private val lockVault: LockVaultUseCase,
    private val secureClipboardManager: SecureClipboardManager
) : ViewModel() {

    val isUnlocked = sessionManager.isUnlocked
    private val inForeground = MutableStateFlow(false)
    private val interactions = MutableStateFlow(0L)
    private var suspendNextBackgroundLock = false
    private val settings = settingsRepository.settings
        .retryWhen { error, _ ->
            if (error !is IOException) return@retryWhen false
            delay(SETTINGS_RETRY_MILLIS)
            true
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AutoLockSettings())

    val scanlinesEnabled = settings
        .map { it.scanlinesEnabled }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        viewModelScope.launch {
            combine(inForeground, isUnlocked) { visible, unlocked -> visible && unlocked }
                .distinctUntilChanged()
                .collectLatest { active ->
                    if (active) {
                        coroutineScope {
                            launch { watchSensors() }
                            launch { watchInactivity() }
                        }
                    }
                }
        }
    }

    fun onForeground() {
        suspendNextBackgroundLock = false
        sessionManager.setUnlockAllowed(true)
        inForeground.value = true
    }

    /**
     * Omite un único bloqueo por `onStop` cuando la propia app abre el selector de documentos
     * del sistema (SAF) para exportar o importar una copia cifrada.
     */
    fun suspendLockForSystemPicker() {
        if (isUnlocked.value) {
            suspendNextBackgroundLock = true
        }
    }

    fun onBackground() {
        inForeground.value = false
        if (suspendNextBackgroundLock) {
            suspendNextBackgroundLock = false
            return
        }
        sessionManager.setUnlockAllowed(false)
        lockVault()
    }

    fun onWindowFocused() {
        secureClipboardManager.clearPendingSensitiveClip()
    }

    fun onUserInteraction() {
        if (isUnlocked.value) interactions.update { it + 1 }
    }

    private suspend fun watchSensors() {
        settings.map { it.enabledTriggers }.distinctUntilChanged().collectLatest { triggers ->
            observeSensorAutoLock(triggers).collect {
                if (inForeground.value && isUnlocked.value) lockVault()
            }
        }
    }

    private suspend fun watchInactivity() {
        val timeout = settings.map { it.inactivityTimeout }.distinctUntilChanged()
        combine(timeout, interactions) { duration, activity -> duration to activity }
            .collectLatest { (duration, activity) ->
                delay(duration.seconds * 1_000L)
                if (inForeground.value && isUnlocked.value &&
                    activity == interactions.value && duration == settings.value.inactivityTimeout
                ) {
                    lockVault()
                }
            }
    }

    private companion object {
        const val SETTINGS_RETRY_MILLIS = 5_000L
    }
}

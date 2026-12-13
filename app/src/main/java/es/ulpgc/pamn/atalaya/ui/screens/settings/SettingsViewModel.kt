package es.ulpgc.pamn.atalaya.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.ulpgc.pamn.atalaya.domain.model.AutoLockSettings
import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import es.ulpgc.pamn.atalaya.domain.model.InactivityTimeout
import es.ulpgc.pamn.atalaya.domain.repository.AutoLockSettingsRepository
import es.ulpgc.pamn.atalaya.domain.sensor.VaultSensors
import es.ulpgc.pamn.atalaya.ui.state.UiState
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsContent(
    val settings: AutoLockSettings,
    val availableTriggers: Set<AutoLockTrigger>,
    val saveFailed: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: AutoLockSettingsRepository,
    sensors: VaultSensors
) : ViewModel() {
    private val availableTriggers = sensors.availableTriggers
    private val saveFailed = MutableStateFlow(false)

    val uiState = combine<AutoLockSettings, Boolean, UiState<SettingsContent>>(
        repository.settings, saveFailed
    ) { settings, failed ->
        UiState.Success(SettingsContent(settings, availableTriggers, failed))
    }
        .catch { error ->
            if (error is IOException) emit(UiState.Error("settings_read_error")) else throw error
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), UiState.Loading)

    fun onTriggerChange(trigger: AutoLockTrigger, enabled: Boolean) {
        if (trigger in availableTriggers) persist { repository.setTriggerEnabled(trigger, enabled) }
    }

    fun onInactivityTimeoutChange(timeout: InactivityTimeout) {
        persist { repository.setInactivityTimeout(timeout) }
    }

    private fun persist(write: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                write()
                saveFailed.value = false
            } catch (_: IOException) {
                saveFailed.value = true
            }
        }
    }
}

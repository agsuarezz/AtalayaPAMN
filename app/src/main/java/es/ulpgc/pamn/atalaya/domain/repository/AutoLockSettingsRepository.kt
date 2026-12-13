package es.ulpgc.pamn.atalaya.domain.repository

import es.ulpgc.pamn.atalaya.domain.model.AutoLockSettings
import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import es.ulpgc.pamn.atalaya.domain.model.InactivityTimeout
import kotlinx.coroutines.flow.Flow

interface AutoLockSettingsRepository {
    val settings: Flow<AutoLockSettings>

    suspend fun setTriggerEnabled(trigger: AutoLockTrigger, enabled: Boolean)

    suspend fun setInactivityTimeout(timeout: InactivityTimeout)

    suspend fun setScanlinesEnabled(enabled: Boolean)
}

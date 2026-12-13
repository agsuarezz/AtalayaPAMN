package es.ulpgc.pamn.atalaya.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import es.ulpgc.pamn.atalaya.domain.model.AutoLockSettings
import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import es.ulpgc.pamn.atalaya.domain.model.InactivityTimeout
import es.ulpgc.pamn.atalaya.domain.repository.AutoLockSettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Guarda únicamente preferencias de autobloqueo, sin material de la bóveda. */
class DataStoreAutoLockSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : AutoLockSettingsRepository {

    override val settings: Flow<AutoLockSettings> = dataStore.data
        .map { preferences ->
            val seconds = preferences[INACTIVITY_SECONDS]
            AutoLockSettings(
                enabledTriggers = TRIGGER_KEYS.filterValues { preferences[it] == true }.keys,
                inactivityTimeout = InactivityTimeout.entries.firstOrNull { it.seconds == seconds }
                    ?: InactivityTimeout.TWO_MINUTES,
                scanlinesEnabled = preferences[SCANLINES_ENABLED] == true
            )
        }

    override suspend fun setTriggerEnabled(trigger: AutoLockTrigger, enabled: Boolean) {
        dataStore.edit { it[TRIGGER_KEYS.getValue(trigger)] = enabled }
    }

    override suspend fun setInactivityTimeout(timeout: InactivityTimeout) {
        dataStore.edit { it[INACTIVITY_SECONDS] = timeout.seconds }
    }

    override suspend fun setScanlinesEnabled(enabled: Boolean) {
        dataStore.edit { it[SCANLINES_ENABLED] = enabled }
    }

    private companion object {
        val INACTIVITY_SECONDS = intPreferencesKey("inactivity_seconds")
        val SCANLINES_ENABLED = booleanPreferencesKey("scanlines_enabled")
        val TRIGGER_KEYS = mapOf(
            AutoLockTrigger.SHAKE to booleanPreferencesKey("shake"),
            AutoLockTrigger.FACE_DOWN to booleanPreferencesKey("face_down"),
            AutoLockTrigger.POCKET to booleanPreferencesKey("pocket")
        )
    }
}

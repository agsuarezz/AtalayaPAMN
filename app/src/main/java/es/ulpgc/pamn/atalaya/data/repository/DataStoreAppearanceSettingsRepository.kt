package es.ulpgc.pamn.atalaya.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import es.ulpgc.pamn.atalaya.domain.repository.AppearanceSettingsRepository
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class DataStoreAppearanceSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : AppearanceSettingsRepository {
    override val scanlinesEnabled = dataStore.data
        .map { preferences -> preferences[SCANLINES] ?: false }
        .catch { failure -> if (failure is IOException) emit(false) else throw failure }

    override suspend fun setScanlinesEnabled(enabled: Boolean) {
        dataStore.edit { it[SCANLINES] = enabled }
    }

    private companion object {
        val SCANLINES = booleanPreferencesKey("scanlines_enabled")
    }
}

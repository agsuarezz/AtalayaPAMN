package es.ulpgc.pamn.atalaya.domain.repository

import kotlinx.coroutines.flow.Flow

interface AppearanceSettingsRepository {
    val scanlinesEnabled: Flow<Boolean>
    suspend fun setScanlinesEnabled(enabled: Boolean)
}

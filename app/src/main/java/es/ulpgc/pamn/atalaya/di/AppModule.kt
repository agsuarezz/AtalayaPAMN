package es.ulpgc.pamn.atalaya.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import es.ulpgc.pamn.atalaya.core.dispatchers.DefaultDispatcherProvider
import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.data.repository.DataStoreAutoLockSettingsRepository
import es.ulpgc.pamn.atalaya.data.sensor.AndroidVaultSensors
import es.ulpgc.pamn.atalaya.domain.repository.AutoLockSettingsRepository
import es.ulpgc.pamn.atalaya.domain.sensor.VaultSensors
import javax.inject.Singleton

private val Context.autoLockDataStore by preferencesDataStore(name = "auto_lock")

/** Módulo de Hilt para dependencias globales de la aplicación. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindDispatcherProvider(
        implementation: DefaultDispatcherProvider
    ): DispatcherProvider

    @Binds
    @Singleton
    abstract fun bindAutoLockSettingsRepository(
        implementation: DataStoreAutoLockSettingsRepository
    ): AutoLockSettingsRepository

    @Binds
    @Singleton
    abstract fun bindVaultSensors(implementation: AndroidVaultSensors): VaultSensors

    companion object {
        @Provides
        @Singleton
        fun provideAutoLockDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
            context.autoLockDataStore
    }
}

package es.ulpgc.pamn.atalaya.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import es.ulpgc.pamn.atalaya.domain.model.AutoLockSettings
import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import es.ulpgc.pamn.atalaya.domain.model.InactivityTimeout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataStoreAutoLockSettingsRepositoryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)

    @Test
    fun conservaAmbosCambiosAlVolverAAbrirLosAjustes() = runBlocking {
        val file = temporaryFolder.root.resolve("test.preferences_pb")
        val initialJob = SupervisorJob()
        try {
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + initialJob)) { file }
            val repository = DataStoreAutoLockSettingsRepository(store)
            assertEquals(AutoLockSettings(), repository.settings.first())
            val sensorChange = launch { repository.setTriggerEnabled(AutoLockTrigger.POCKET, true) }
            val timeoutChange = launch { repository.setInactivityTimeout(InactivityTimeout.ONE_MINUTE) }
            val scanlinesChange = launch { repository.setScanlinesEnabled(true) }
            sensorChange.join()
            timeoutChange.join()
            scanlinesChange.join()
        } finally {
            initialJob.cancelAndJoin()
        }

        val reopenedJob = SupervisorJob()
        try {
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + reopenedJob)) { file }
            val repository = DataStoreAutoLockSettingsRepository(store)
            assertEquals(
                AutoLockSettings(
                    enabledTriggers = setOf(AutoLockTrigger.POCKET),
                    inactivityTimeout = InactivityTimeout.ONE_MINUTE,
                    scanlinesEnabled = true
                ),
                repository.settings.first()
            )
        } finally {
            reopenedJob.cancelAndJoin()
        }
    }
}

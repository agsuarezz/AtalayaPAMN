package es.ulpgc.pamn.atalaya.ui.screens.settings

import android.net.Uri
import androidx.lifecycle.viewModelScope
import es.ulpgc.pamn.atalaya.core.security.VaultSessionManager
import es.ulpgc.pamn.atalaya.data.backup.AndroidBackupDocuments
import es.ulpgc.pamn.atalaya.domain.usecase.ExportVaultBackupUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BackupViewModelTest {
    @Test
    fun `el selector conserva el documento y solo permite exportar tras desbloquear`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val session = VaultSessionManager()
        val documents = mockk<AndroidBackupDocuments>(relaxed = true)
        val export = mockk<ExportVaultBackupUseCase>()
        val encrypted = byteArrayOf(1, 2, 3)
        coEvery { export(any()) } returns encrypted
        val viewModel = BackupViewModel(session, documents, export, mockk())
        val uri = mockk<Uri>()
        try {
            viewModel.onDocumentSelected(BackupDirection.EXPORT, uri)
            val whileLocked = "Copia de pruebas".toCharArray()
            viewModel.onConfirm(whileLocked)
            runCurrent()
            assertTrue(whileLocked.all { it == '\u0000' })
            assertEquals(BackupDirection.EXPORT, viewModel.state.value?.direction)
            coVerify(exactly = 0) { documents.write(any(), any()) }

            session.unlock(ByteArray(32))
            val password = "Copia de pruebas".toCharArray()
            viewModel.onConfirm(password)
            runCurrent()

            coVerify(exactly = 1) { documents.write(uri, encrypted) }
            assertEquals(BackupResult.Exported, viewModel.state.value?.result)
            assertTrue(password.all { it == '\u0000' })
        } finally {
            viewModel.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }
}

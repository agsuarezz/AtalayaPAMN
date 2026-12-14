package es.ulpgc.pamn.atalaya.ui.screens.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.ulpgc.pamn.atalaya.core.security.CryptoException
import es.ulpgc.pamn.atalaya.core.security.VaultSessionManager
import es.ulpgc.pamn.atalaya.data.backup.AndroidBackupDocuments
import es.ulpgc.pamn.atalaya.domain.model.MIN_MASTER_PASSWORD_LENGTH
import es.ulpgc.pamn.atalaya.domain.repository.InvalidVaultBackupException
import es.ulpgc.pamn.atalaya.domain.repository.VaultBackupTooLargeException
import es.ulpgc.pamn.atalaya.domain.usecase.ExportVaultBackupUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.ImportVaultBackupUseCase
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class BackupDirection { EXPORT, IMPORT }

sealed interface BackupResult {
    data object Exported : BackupResult
    data class Imported(val count: Int) : BackupResult
    data object AuthenticationFailed : BackupResult
    data object InvalidFile : BackupResult
    data object TooLarge : BackupResult
    data object FileAccessFailed : BackupResult
    data object VaultOperationFailed : BackupResult
}

data class BackupContent(
    val direction: BackupDirection,
    val processing: Boolean = false,
    val result: BackupResult? = null
)

/** Conserva la selección del sistema en memoria aunque el selector bloquee la bóveda. */
@HiltViewModel
class BackupViewModel @Inject constructor(
    private val session: VaultSessionManager,
    private val documents: AndroidBackupDocuments,
    private val exportBackup: ExportVaultBackupUseCase,
    private val importBackup: ImportVaultBackupUseCase
) : ViewModel() {
    private val _state = MutableStateFlow<BackupContent?>(null)
    val state = _state.asStateFlow()
    private var selectedUri: Uri? = null
    private var processingJob: Job? = null

    init {
        viewModelScope.launch {
            session.isUnlocked.collect { unlocked ->
                if (!unlocked) {
                    processingJob?.cancel()
                    _state.value = _state.value?.copy(processing = false)
                }
            }
        }
    }

    fun onDocumentSelected(direction: BackupDirection, uri: Uri?) {
        if (uri == null) return
        processingJob?.cancel()
        selectedUri = uri
        _state.value = BackupContent(direction)
    }

    fun onConfirm(password: CharArray) {
        val state = _state.value
        val document = selectedUri
        if (state == null || document == null || state.processing || !session.isUnlocked.value ||
            password.isEmpty() || (state.direction == BackupDirection.EXPORT && password.size < MIN_MASTER_PASSWORD_LENGTH)
        ) {
            password.fill('\u0000')
            return
        }
        _state.value = state.copy(processing = true, result = null)
        processingJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = try {
                when (state.direction) {
                    BackupDirection.EXPORT -> {
                        documents.write(document, exportBackup(password))
                        BackupResult.Exported
                    }
                    BackupDirection.IMPORT -> BackupResult.Imported(importBackup(documents.read(document), password))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: CryptoException.AuthenticationFailedException) {
                BackupResult.AuthenticationFailed
            } catch (_: InvalidVaultBackupException) {
                BackupResult.InvalidFile
            } catch (_: VaultBackupTooLargeException) {
                BackupResult.TooLarge
            } catch (_: IOException) {
                BackupResult.FileAccessFailed
            } catch (_: SecurityException) {
                BackupResult.FileAccessFailed
            } catch (_: Exception) {
                BackupResult.VaultOperationFailed
            } finally {
                password.fill('\u0000')
            }
            _state.value = state.copy(processing = false, result = result)
        }
    }

    fun onClose() {
        processingJob?.cancel()
        selectedUri = null
        _state.value = null
    }
}

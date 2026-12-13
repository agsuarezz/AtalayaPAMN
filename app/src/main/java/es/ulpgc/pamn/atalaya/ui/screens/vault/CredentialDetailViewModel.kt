package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.core.security.SecureClipboardManager
import es.ulpgc.pamn.atalaya.domain.repository.HibpCheckResult
import es.ulpgc.pamn.atalaya.domain.usecase.CheckPasswordBreachUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.DeleteCredentialResult
import es.ulpgc.pamn.atalaya.domain.usecase.DeleteCredentialUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.GetCredentialByIdUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.GetCredentialResult
import es.ulpgc.pamn.atalaya.ui.navigation.AtalayaDestination
import es.ulpgc.pamn.atalaya.ui.state.UiState
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel del detalle de una credencial: carga el registro descifrado, gestiona
 * mostrar/ocultar contraseña, copia segura al portapapeles, comprobación HIBP y borrado.
 */
@HiltViewModel
class CredentialDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getCredentialByIdUseCase: GetCredentialByIdUseCase,
    private val deleteCredentialUseCase: DeleteCredentialUseCase,
    private val checkPasswordBreachUseCase: CheckPasswordBreachUseCase,
    private val secureClipboardManager: SecureClipboardManager
) : ViewModel() {

    private val credentialId: Long = savedStateHandle[AtalayaDestination.ARG_CREDENTIAL_ID] ?: -1L

    private val _uiState = MutableStateFlow<UiState<CredentialDetailContent>>(UiState.Loading)
    val uiState: StateFlow<UiState<CredentialDetailContent>> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<CredentialDetailEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<CredentialDetailEvent> = _events.asSharedFlow()

    init {
        loadCredential()
    }

    fun loadCredential() {
        viewModelScope.launch {
            val previous = (_uiState.value as? UiState.Success)?.data
            if (previous == null) {
                _uiState.value = UiState.Loading
            }
            when (val result = getCredentialByIdUseCase(credentialId)) {
                is GetCredentialResult.Success -> {
                    val passwordChanged = previous != null &&
                        previous.credential.password != result.credential.password
                    _uiState.value = UiState.Success(
                        CredentialDetailContent(
                            credential = result.credential,
                            isPasswordVisible = previous?.isPasswordVisible ?: false,
                            showDeleteConfirmation = false,
                            isDeleting = false,
                            statusMessageRes = previous?.statusMessageRes,
                            isStatusError = previous?.isStatusError ?: false,
                            hibpState = if (passwordChanged) {
                                HibpUiState.Idle
                            } else {
                                previous?.hibpState ?: HibpUiState.Idle
                            }
                        )
                    )
                }
                GetCredentialResult.NotFound -> {
                    _uiState.value = UiState.Error(ERROR_NOT_FOUND)
                }
                GetCredentialResult.VaultLocked -> {
                    _events.tryEmit(CredentialDetailEvent.NavigateToUnlock)
                }
                is GetCredentialResult.Error -> {
                    _uiState.value = UiState.Error(ERROR_LOAD)
                }
            }
        }
    }

    fun onTogglePasswordVisibility() {
        updateContent { current ->
            current.copy(isPasswordVisible = !current.isPasswordVisible)
        }
    }

    fun onCopyPassword(clipboardLabel: String) {
        val current = (_uiState.value as? UiState.Success)?.data ?: return
        secureClipboardManager.copySensitive(
            label = clipboardLabel,
            text = current.credential.password
        )
        showStatus(R.string.vault_status_password_copied, isError = false)
    }

    fun onCopyUsername(clipboardLabel: String) {
        val current = (_uiState.value as? UiState.Success)?.data ?: return
        secureClipboardManager.copyPlain(
            label = clipboardLabel,
            text = current.credential.username
        )
        showStatus(R.string.vault_status_username_copied, isError = false)
    }

    fun onCopyUrl(clipboardLabel: String) {
        val current = (_uiState.value as? UiState.Success)?.data ?: return
        if (current.credential.url.isBlank()) return
        secureClipboardManager.copyPlain(
            label = clipboardLabel,
            text = current.credential.url
        )
        showStatus(R.string.vault_status_url_copied, isError = false)
    }

    fun onCheckPasswordBreach() {
        val current = (_uiState.value as? UiState.Success)?.data ?: return
        if (current.hibpState == HibpUiState.Checking) return

        val passwordToCheck = current.credential.password
        updateContent { it.copy(hibpState = HibpUiState.Checking) }

        viewModelScope.launch {
            val result = checkPasswordBreachUseCase(passwordToCheck)
            val nextHibpState = when (result) {
                HibpCheckResult.Safe -> HibpUiState.Safe
                is HibpCheckResult.Compromised -> HibpUiState.Compromised(result.occurrences)
                HibpCheckResult.NetworkUnavailable -> HibpUiState.NetworkUnavailable
                is HibpCheckResult.Error -> HibpUiState.Error
            }
            updateContent { it.copy(hibpState = nextHibpState) }
        }
    }

    fun onDismissStatus() {
        updateContent { it.copy(statusMessageRes = null, isStatusError = false) }
    }

    fun onRequestDelete() {
        updateContent { it.copy(showDeleteConfirmation = true) }
    }

    fun onDismissDelete() {
        updateContent { it.copy(showDeleteConfirmation = false) }
    }

    fun onConfirmDelete() {
        val current = (_uiState.value as? UiState.Success)?.data ?: return
        if (current.isDeleting) return

        updateContent { it.copy(showDeleteConfirmation = false, isDeleting = true) }
        viewModelScope.launch {
            when (deleteCredentialUseCase(current.credential.id)) {
                DeleteCredentialResult.Success -> {
                    _events.tryEmit(CredentialDetailEvent.Deleted)
                }
                DeleteCredentialResult.VaultLocked -> {
                    _events.tryEmit(CredentialDetailEvent.NavigateToUnlock)
                }
                is DeleteCredentialResult.Error -> {
                    updateContent {
                        it.copy(
                            isDeleting = false,
                            statusMessageRes = R.string.detail_error_delete,
                            isStatusError = true
                        )
                    }
                }
            }
        }
    }

    private fun showStatus(@StringRes messageRes: Int, isError: Boolean) {
        updateContent {
            it.copy(statusMessageRes = messageRes, isStatusError = isError)
        }
    }

    private fun updateContent(transform: (CredentialDetailContent) -> CredentialDetailContent) {
        val current = (_uiState.value as? UiState.Success)?.data ?: return
        _uiState.value = UiState.Success(transform(current))
    }

    companion object {
        const val ERROR_NOT_FOUND = "not_found"
        const val ERROR_LOAD = "load_error"
    }
}

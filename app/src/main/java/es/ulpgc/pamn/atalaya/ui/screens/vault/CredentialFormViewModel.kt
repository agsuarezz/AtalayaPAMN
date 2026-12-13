package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.usecase.EvaluatePasswordStrengthUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.GetCredentialByIdUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.GetCredentialResult
import es.ulpgc.pamn.atalaya.domain.usecase.SaveCredentialResult
import es.ulpgc.pamn.atalaya.domain.usecase.SaveCredentialUseCase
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
 * ViewModel del formulario de alta y edición de credenciales con evaluación de fortaleza
 * en tiempo real y validación por campo.
 */
@HiltViewModel
class CredentialFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getCredentialByIdUseCase: GetCredentialByIdUseCase,
    private val saveCredentialUseCase: SaveCredentialUseCase,
    private val evaluatePasswordStrengthUseCase: EvaluatePasswordStrengthUseCase
) : ViewModel() {

    private val editingId: Long = savedStateHandle[AtalayaDestination.ARG_CREDENTIAL_ID] ?: -1L
    private var existingCreatedAtEpochMillis: Long? = null

    private val _uiState = MutableStateFlow<UiState<CredentialFormContent>>(
        if (editingId > 0L) UiState.Loading else UiState.Success(CredentialFormContent(isEditMode = false))
    )
    val uiState: StateFlow<UiState<CredentialFormContent>> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<CredentialFormEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<CredentialFormEvent> = _events.asSharedFlow()

    init {
        if (editingId > 0L) {
            loadForEdit(editingId)
        }
    }

    private fun loadForEdit(id: Long) {
        viewModelScope.launch {
            when (val result = getCredentialByIdUseCase(id)) {
                is GetCredentialResult.Success -> {
                    val credential = result.credential
                    existingCreatedAtEpochMillis = credential.createdAtEpochMillis
                    _uiState.value = UiState.Success(
                        CredentialFormContent(
                            isEditMode = true,
                            title = credential.title,
                            username = credential.username,
                            password = credential.password,
                            url = credential.url,
                            notes = credential.notes,
                            category = credential.category,
                            strengthResult = evaluatePasswordStrengthUseCase(credential.password)
                        )
                    )
                }
                GetCredentialResult.VaultLocked -> {
                    _events.tryEmit(CredentialFormEvent.NavigateToUnlock)
                }
                GetCredentialResult.NotFound,
                is GetCredentialResult.Error -> {
                    _uiState.value = UiState.Error(ERROR_LOAD_FOR_EDIT)
                }
            }
        }
    }

    fun onTitleChange(value: String) {
        updateContent { it.copy(title = value, titleErrorRes = null, generalErrorRes = null) }
    }

    fun onUsernameChange(value: String) {
        updateContent { it.copy(username = value, usernameErrorRes = null, generalErrorRes = null) }
    }

    fun onPasswordChange(value: String) {
        updatePassword(value, hidePassword = false)
    }

    fun onUseGeneratedPassword(value: String) {
        updatePassword(value, hidePassword = true)
    }

    private fun updatePassword(value: String, hidePassword: Boolean) {
        val strength = evaluatePasswordStrengthUseCase(value)
        updateContent {
            it.copy(
                password = value,
                isPasswordVisible = it.isPasswordVisible && !hidePassword,
                strengthResult = strength,
                passwordErrorRes = null,
                generalErrorRes = null
            )
        }
    }

    fun onTogglePasswordVisibility() {
        updateContent { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun onUrlChange(value: String) {
        updateContent { it.copy(url = value, generalErrorRes = null) }
    }

    fun onNotesChange(value: String) {
        updateContent { it.copy(notes = value, generalErrorRes = null) }
    }

    fun onCategorySelected(category: CredentialCategory) {
        updateContent { it.copy(category = category) }
    }

    fun onSave() {
        val current = (_uiState.value as? UiState.Success)?.data ?: return
        if (current.isSaving) return

        updateContent { it.copy(isSaving = true, generalErrorRes = null) }

        viewModelScope.launch {
            val result = saveCredentialUseCase(
                id = if (editingId > 0L) editingId else 0L,
                title = current.title,
                username = current.username,
                password = current.password,
                url = current.url,
                notes = current.notes,
                category = current.category,
                existingCreatedAtEpochMillis = existingCreatedAtEpochMillis
            )

            when (result) {
                is SaveCredentialResult.Success -> {
                    updateContent { it.copy(isSaving = false) }
                    _events.tryEmit(CredentialFormEvent.Saved(result.id))
                }
                is SaveCredentialResult.ValidationError -> {
                    updateContent {
                        it.copy(
                            isSaving = false,
                            titleErrorRes = if (result.titleBlank) R.string.form_error_title_required else null,
                            usernameErrorRes = if (result.usernameBlank) R.string.form_error_username_required else null,
                            passwordErrorRes = if (result.passwordEmpty) R.string.form_error_password_required else null
                        )
                    }
                }
                SaveCredentialResult.VaultLocked -> {
                    updateContent { it.copy(isSaving = false) }
                    _events.tryEmit(CredentialFormEvent.NavigateToUnlock)
                }
                is SaveCredentialResult.Error -> {
                    updateContent {
                        it.copy(
                            isSaving = false,
                            generalErrorRes = R.string.form_error_save
                        )
                    }
                }
            }
        }
    }

    private fun updateContent(transform: (CredentialFormContent) -> CredentialFormContent) {
        val current = (_uiState.value as? UiState.Success)?.data ?: return
        _uiState.value = UiState.Success(transform(current))
    }

    private companion object {
        const val ERROR_LOAD_FOR_EDIT = "load_for_edit_error"
    }
}

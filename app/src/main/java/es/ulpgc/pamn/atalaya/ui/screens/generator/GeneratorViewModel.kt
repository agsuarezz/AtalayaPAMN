package es.ulpgc.pamn.atalaya.ui.screens.generator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.SecureClipboardManager
import es.ulpgc.pamn.atalaya.domain.model.PasswordCharacterGroup
import es.ulpgc.pamn.atalaya.domain.model.PasswordGeneratorOptions
import es.ulpgc.pamn.atalaya.domain.usecase.GeneratePasswordUseCase
import es.ulpgc.pamn.atalaya.ui.state.UiState
import java.security.ProviderException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Gestiona las opciones, la generación fuera del hilo principal y la copia sensible. */
@HiltViewModel
class GeneratorViewModel @Inject constructor(
    private val generatePasswordUseCase: GeneratePasswordUseCase,
    private val secureClipboardManager: SecureClipboardManager,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(GeneratorUiState())
    val uiState: StateFlow<GeneratorUiState> = _uiState.asStateFlow()

    fun onLengthChange(length: Int) {
        updateOptions {
            it.copy(length = length.coerceIn(PasswordGeneratorOptions.MIN_LENGTH, PasswordGeneratorOptions.MAX_LENGTH))
        }
    }

    fun onGroupChange(group: PasswordCharacterGroup, checked: Boolean) {
        updateOptions {
            it.copy(groups = if (checked) it.groups + group else it.groups - group)
        }
    }

    fun onGenerate() {
        val current = _uiState.value
        if (current.result == UiState.Loading || current.options.groups.isEmpty()) return

        _uiState.value = current.copy(result = UiState.Loading, isCopied = false)
        viewModelScope.launch {
            val result = try {
                withContext(dispatchers.default) {
                    UiState.Success(generatePasswordUseCase(current.options))
                }
            } catch (_: ProviderException) {
                UiState.Error(ERROR_GENERATING_PASSWORD)
            }
            _uiState.value = _uiState.value.copy(result = result)
        }
    }

    fun onCopy(clipboardLabel: String) {
        val current = _uiState.value
        val generated = (current.result as? UiState.Success)?.data ?: return
        secureClipboardManager.copySensitive(label = clipboardLabel, text = generated.password)
        _uiState.value = current.copy(isCopied = true)
    }

    private fun updateOptions(transform: (PasswordGeneratorOptions) -> PasswordGeneratorOptions) {
        val current = _uiState.value
        if (current.result == UiState.Loading) return
        val options = transform(current.options)
        if (options != current.options) {
            _uiState.value = GeneratorUiState(options = options)
        }
    }

    private companion object {
        const val ERROR_GENERATING_PASSWORD = "generate_password_error"
    }
}

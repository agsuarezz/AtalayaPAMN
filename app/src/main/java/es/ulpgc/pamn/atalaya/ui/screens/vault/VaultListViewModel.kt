package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.core.security.SecureClipboardManager
import es.ulpgc.pamn.atalaya.core.security.VaultSessionManager
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.repository.VaultRepository
import es.ulpgc.pamn.atalaya.domain.usecase.LockVaultUseCase
import es.ulpgc.pamn.atalaya.domain.usecase.ObserveFilteredCredentialsUseCase
import es.ulpgc.pamn.atalaya.ui.state.UiState
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel de la pantalla principal de la bóveda: expone las credenciales descifradas
 * filtradas por búsqueda y categoría, gestiona copia sensible al portapapeles y el bloqueo.
 */
@HiltViewModel
class VaultListViewModel @Inject constructor(
    vaultRepository: VaultRepository,
    private val observeFilteredCredentialsUseCase: ObserveFilteredCredentialsUseCase,
    private val lockVaultUseCase: LockVaultUseCase,
    private val secureClipboardManager: SecureClipboardManager,
    sessionManager: VaultSessionManager
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow<CredentialCategory?>(null)
    private val statusBanner = MutableStateFlow<VaultStatusBanner?>(null)

    private val _events = MutableSharedFlow<VaultListEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<VaultListEvent> = _events.asSharedFlow()

    val uiState: StateFlow<UiState<VaultListContent>> = combine(
        vaultRepository.observeCredentials(),
        searchQuery,
        selectedCategory,
        statusBanner
    ) { allCredentials, query, category, banner ->
        val filtered = observeFilteredCredentialsUseCase.filter(
            credentials = allCredentials,
            query = query,
            category = category
        )
        UiState.Success(
            VaultListContent(
                credentials = filtered,
                totalCount = allCredentials.size,
                query = query,
                selectedCategory = category,
                statusBanner = banner
            )
        ) as UiState<VaultListContent>
    }
        .catch {
            emit(UiState.Error(ERROR_VAULT_LOAD_KEY))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            sessionManager.isUnlocked
                .drop(1)
                .filter { unlocked -> !unlocked }
                .collect {
                    _events.tryEmit(VaultListEvent.NavigateToUnlock)
                }
        }
    }

    fun onQueryChange(newQuery: String) {
        searchQuery.value = newQuery
    }

    fun onCategorySelected(category: CredentialCategory?) {
        selectedCategory.value = category
    }

    fun onClearFilters() {
        searchQuery.value = ""
        selectedCategory.value = null
    }

    fun onCopyPassword(credential: Credential, clipboardLabel: String) {
        secureClipboardManager.copySensitive(
            label = clipboardLabel,
            text = credential.password
        )
        statusBanner.value = VaultStatusBanner(
            messageRes = R.string.vault_status_password_copied,
            isError = false
        )
    }

    fun onDismissStatusBanner() {
        statusBanner.value = null
    }

    fun onLockVault() {
        secureClipboardManager.clearClipboard()
        lockVaultUseCase()
        _events.tryEmit(VaultListEvent.NavigateToUnlock)
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val ERROR_VAULT_LOAD_KEY = "vault_load_error"
    }
}

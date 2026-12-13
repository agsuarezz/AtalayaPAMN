package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.annotation.StringRes
import es.ulpgc.pamn.atalaya.domain.model.Credential

/** Estado de la comprobación bajo demanda en Have I Been Pwned (k-anonymity). */
sealed interface HibpUiState {
    data object Idle : HibpUiState
    data object Checking : HibpUiState
    data object Safe : HibpUiState
    data class Compromised(val occurrences: Int) : HibpUiState
    data object NetworkUnavailable : HibpUiState
    data object Error : HibpUiState
}

/** Estado visible del detalle de una credencial descifrada. */
data class CredentialDetailContent(
    val credential: Credential,
    val isPasswordVisible: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val isDeleting: Boolean = false,
    @param:StringRes val statusMessageRes: Int? = null,
    val isStatusError: Boolean = false,
    val hibpState: HibpUiState = HibpUiState.Idle
)

/** Eventos efímeros emitidos por [CredentialDetailViewModel]. */
sealed interface CredentialDetailEvent {
    data object Deleted : CredentialDetailEvent
    data object NavigateToUnlock : CredentialDetailEvent
}

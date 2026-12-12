package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.annotation.StringRes
import es.ulpgc.pamn.atalaya.domain.model.Credential

/** Estado visible del detalle de una credencial descifrada. */
data class CredentialDetailContent(
    val credential: Credential,
    val isPasswordVisible: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val isDeleting: Boolean = false,
    @param:StringRes val statusMessageRes: Int? = null,
    val isStatusError: Boolean = false
)

/** Eventos efímeros emitidos por [CredentialDetailViewModel]. */
sealed interface CredentialDetailEvent {
    data object Deleted : CredentialDetailEvent
    data object NavigateToUnlock : CredentialDetailEvent
}

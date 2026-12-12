package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.annotation.StringRes
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.model.PasswordStrength
import es.ulpgc.pamn.atalaya.domain.model.PasswordStrengthResult

/** Estado editable del formulario de creación o modificación de una credencial. */
data class CredentialFormContent(
    val isEditMode: Boolean = false,
    val title: String = "",
    val username: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val url: String = "",
    val notes: String = "",
    val category: CredentialCategory = CredentialCategory.GENERAL,
    val strengthResult: PasswordStrengthResult = PasswordStrengthResult(
        strength = PasswordStrength.VERY_WEAK,
        score = 0,
        estimatedEntropyBits = 0.0,
        meetsMinimumLength = false
    ),
    @param:StringRes val titleErrorRes: Int? = null,
    @param:StringRes val usernameErrorRes: Int? = null,
    @param:StringRes val passwordErrorRes: Int? = null,
    @param:StringRes val generalErrorRes: Int? = null,
    val isSaving: Boolean = false
)

/** Eventos efímeros emitidos por [CredentialFormViewModel]. */
sealed interface CredentialFormEvent {
    data class Saved(val credentialId: Long) : CredentialFormEvent
    data object NavigateToUnlock : CredentialFormEvent
}

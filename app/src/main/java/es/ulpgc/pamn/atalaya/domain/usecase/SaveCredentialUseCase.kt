package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.security.CryptoException
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.repository.VaultRepository
import javax.inject.Inject

/** Resultado tipado del guardado (alta o edición) de una credencial. */
sealed interface SaveCredentialResult {
    data class Success(val id: Long) : SaveCredentialResult
    data class ValidationError(
        val titleBlank: Boolean,
        val usernameBlank: Boolean,
        val passwordEmpty: Boolean
    ) : SaveCredentialResult
    data object VaultLocked : SaveCredentialResult
    data class Error(val cause: Throwable) : SaveCredentialResult
}

/**
 * Valida y persiste cifrada una credencial nueva o editada.
 * Recorta espacios sobrantes en campos de texto excepto en `password`, donde los espacios
 * pueden ser caracteres intencionados.
 */
class SaveCredentialUseCase @Inject constructor(
    private val vaultRepository: VaultRepository
) {
    suspend operator fun invoke(
        id: Long = 0L,
        title: String,
        username: String,
        password: String,
        url: String = "",
        notes: String = "",
        category: CredentialCategory = CredentialCategory.GENERAL,
        existingCreatedAtEpochMillis: Long? = null,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): SaveCredentialResult {
        val cleanTitle = title.trim()
        val cleanUsername = username.trim()
        val cleanUrl = url.trim()
        val cleanNotes = notes.trim()

        val titleBlank = cleanTitle.isEmpty()
        val usernameBlank = cleanUsername.isEmpty()
        val passwordEmpty = password.isEmpty()

        if (titleBlank || usernameBlank || passwordEmpty) {
            return SaveCredentialResult.ValidationError(
                titleBlank = titleBlank,
                usernameBlank = usernameBlank,
                passwordEmpty = passwordEmpty
            )
        }

        val credential = Credential(
            id = id,
            title = cleanTitle,
            username = cleanUsername,
            password = password,
            url = cleanUrl,
            notes = cleanNotes,
            category = category,
            createdAtEpochMillis = existingCreatedAtEpochMillis ?: nowEpochMillis,
            updatedAtEpochMillis = nowEpochMillis
        )

        return try {
            val savedId = vaultRepository.saveCredential(credential)
            SaveCredentialResult.Success(savedId)
        } catch (_: CryptoException.VaultLockedException) {
            SaveCredentialResult.VaultLocked
        } catch (e: Throwable) {
            SaveCredentialResult.Error(e)
        }
    }
}

package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.security.CryptoException
import es.ulpgc.pamn.atalaya.domain.repository.VaultRepository
import javax.inject.Inject

/** Resultado tipado de la eliminación de una credencial. */
sealed interface DeleteCredentialResult {
    data object Success : DeleteCredentialResult
    data object VaultLocked : DeleteCredentialResult
    data class Error(val cause: Throwable) : DeleteCredentialResult
}

/** Elimina de forma permanente una credencial de la bóveda local. */
class DeleteCredentialUseCase @Inject constructor(
    private val vaultRepository: VaultRepository
) {
    suspend operator fun invoke(id: Long): DeleteCredentialResult {
        return try {
            vaultRepository.deleteCredential(id)
            DeleteCredentialResult.Success
        } catch (_: CryptoException.VaultLockedException) {
            DeleteCredentialResult.VaultLocked
        } catch (e: Throwable) {
            DeleteCredentialResult.Error(e)
        }
    }
}

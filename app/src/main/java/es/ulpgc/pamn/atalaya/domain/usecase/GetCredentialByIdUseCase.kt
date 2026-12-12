package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.security.CryptoException
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.repository.VaultRepository
import javax.inject.Inject

/** Resultado tipado de la consulta de una credencial por identificador. */
sealed interface GetCredentialResult {
    data class Success(val credential: Credential) : GetCredentialResult
    data object NotFound : GetCredentialResult
    data object VaultLocked : GetCredentialResult
    data class Error(val cause: Throwable) : GetCredentialResult
}

/** Obtiene una credencial descifrada de la bóveda por su identificador. */
class GetCredentialByIdUseCase @Inject constructor(
    private val vaultRepository: VaultRepository
) {
    suspend operator fun invoke(id: Long): GetCredentialResult {
        if (id <= 0L) return GetCredentialResult.NotFound
        return try {
            val credential = vaultRepository.getCredentialById(id)
            if (credential != null) {
                GetCredentialResult.Success(credential)
            } else {
                GetCredentialResult.NotFound
            }
        } catch (_: CryptoException.VaultLockedException) {
            GetCredentialResult.VaultLocked
        } catch (e: Throwable) {
            GetCredentialResult.Error(e)
        }
    }
}

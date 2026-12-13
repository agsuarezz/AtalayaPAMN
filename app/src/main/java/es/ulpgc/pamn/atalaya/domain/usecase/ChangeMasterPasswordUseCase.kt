package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.AesGcmCipher
import es.ulpgc.pamn.atalaya.core.security.CryptoException
import es.ulpgc.pamn.atalaya.core.security.EncryptedPayload
import es.ulpgc.pamn.atalaya.core.security.KeyDerivation
import es.ulpgc.pamn.atalaya.core.security.VaultSessionManager
import es.ulpgc.pamn.atalaya.domain.model.MIN_MASTER_PASSWORD_LENGTH
import es.ulpgc.pamn.atalaya.domain.repository.VaultMetaRepository
import java.util.Base64
import javax.inject.Inject
import kotlinx.coroutines.withContext

/** Resultado tipado del cambio de contraseña maestra. */
sealed interface ChangeMasterPasswordResult {
    data object Success : ChangeMasterPasswordResult
    data object InvalidCurrentPassword : ChangeMasterPasswordResult
    data object NewPasswordTooShort : ChangeMasterPasswordResult
    data object PasswordsMismatch : ChangeMasterPasswordResult
    data object VaultLocked : ChangeMasterPasswordResult
    data class Error(val cause: Throwable) : ChangeMasterPasswordResult
}

/**
 * Cambia la contraseña maestra verificando primero la actual y re-envolviendo la misma `DEK`
 * con una sal nueva (`PBKDF2WithHmacSHA256`), sin necesidad de re-cifrar las credenciales de Room
 * ni invalidar la copia biométrica existente.
 */
class ChangeMasterPasswordUseCase @Inject constructor(
    private val keyDerivation: KeyDerivation,
    private val aesGcmCipher: AesGcmCipher,
    private val vaultMetaRepository: VaultMetaRepository,
    private val vaultSessionManager: VaultSessionManager,
    private val dispatchers: DispatcherProvider
) {

    suspend operator fun invoke(
        currentPassword: CharArray,
        newPassword: CharArray,
        confirmNewPassword: CharArray,
        newIterations: Int = KeyDerivation.DEFAULT_ITERATIONS,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): ChangeMasterPasswordResult = withContext(dispatchers.default) {
        var currentKek: ByteArray? = null
        var unwrappedDek: ByteArray? = null
        var newKek: ByteArray? = null
        try {
            if (!vaultSessionManager.isUnlocked.value) {
                return@withContext ChangeMasterPasswordResult.VaultLocked
            }
            if (currentPassword.isEmpty()) {
                return@withContext ChangeMasterPasswordResult.InvalidCurrentPassword
            }
            if (newPassword.size < MIN_MASTER_PASSWORD_LENGTH) {
                return@withContext ChangeMasterPasswordResult.NewPasswordTooShort
            }
            if (!newPassword.contentEquals(confirmNewPassword)) {
                return@withContext ChangeMasterPasswordResult.PasswordsMismatch
            }

            val metadata = vaultMetaRepository.getMetadata()
                ?: return@withContext ChangeMasterPasswordResult.Error(
                    IllegalStateException("Metadatos de bóveda no encontrados")
                )

            val currentSalt = Base64.getDecoder().decode(metadata.saltBase64)
            currentKek = keyDerivation.deriveKey(
                password = currentPassword,
                salt = currentSalt,
                iterations = metadata.kdfIterations
            )
            val currentWrappedPayload = EncryptedPayload.fromStorageString(metadata.masterWrappedDek)
            unwrappedDek = aesGcmCipher.decrypt(
                payload = currentWrappedPayload,
                key = currentKek,
                associatedData = MASTER_WRAP_AAD
            )

            val newSalt = keyDerivation.generateSalt()
            newKek = keyDerivation.deriveKey(
                password = newPassword,
                salt = newSalt,
                iterations = newIterations
            )
            val newWrappedDek = aesGcmCipher.encrypt(
                plaintext = unwrappedDek,
                key = newKek,
                associatedData = MASTER_WRAP_AAD
            ).toStorageString()

            vaultMetaRepository.saveMetadata(
                metadata.copy(
                    saltBase64 = Base64.getEncoder().encodeToString(newSalt),
                    kdfIterations = newIterations,
                    masterWrappedDek = newWrappedDek,
                    updatedAtEpochMillis = nowEpochMillis
                )
            )
            ChangeMasterPasswordResult.Success
        } catch (_: CryptoException.AuthenticationFailedException) {
            ChangeMasterPasswordResult.InvalidCurrentPassword
        } catch (_: CryptoException.VaultLockedException) {
            ChangeMasterPasswordResult.VaultLocked
        } catch (e: Throwable) {
            ChangeMasterPasswordResult.Error(e)
        } finally {
            currentPassword.fill('\u0000')
            newPassword.fill('\u0000')
            confirmNewPassword.fill('\u0000')
            currentKek?.fill(0)
            unwrappedDek?.fill(0)
            newKek?.fill(0)
        }
    }
}

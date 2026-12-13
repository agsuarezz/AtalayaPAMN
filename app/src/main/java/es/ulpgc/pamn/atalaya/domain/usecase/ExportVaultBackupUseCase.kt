package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.AesGcmCipher
import es.ulpgc.pamn.atalaya.core.security.CryptoException
import es.ulpgc.pamn.atalaya.core.security.KeyDerivation
import es.ulpgc.pamn.atalaya.data.backup.BackupJsonCodec
import es.ulpgc.pamn.atalaya.data.backup.BackupVaultPayload
import es.ulpgc.pamn.atalaya.data.backup.EncryptedBackupEnvelope
import es.ulpgc.pamn.atalaya.domain.model.MIN_MASTER_PASSWORD_LENGTH
import es.ulpgc.pamn.atalaya.domain.repository.VaultRepository
import java.util.Base64
import javax.inject.Inject
import kotlinx.coroutines.withContext

/** Resultado tipado de la exportación de copia de seguridad cifrada. */
sealed interface ExportBackupResult {
    data class Success(val backupBytes: ByteArray, val credentialCount: Int) : ExportBackupResult {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Success) return false
            return backupBytes.contentEquals(other.backupBytes) &&
                credentialCount == other.credentialCount
        }

        override fun hashCode(): Int = 31 * backupBytes.contentHashCode() + credentialCount
    }

    data object PasswordTooShort : ExportBackupResult
    data object VaultLocked : ExportBackupResult
    data class Error(val cause: Throwable) : ExportBackupResult
}

/**
 * Serializa todas las credenciales de la bóveda en JSON y las cifra con una clave derivada
 * mediante `PBKDF2WithHmacSHA256` + `AES/GCM/NoPadding` para guardarlas vía SAF.
 */
class ExportVaultBackupUseCase @Inject constructor(
    private val vaultRepository: VaultRepository,
    private val keyDerivation: KeyDerivation,
    private val aesGcmCipher: AesGcmCipher,
    private val dispatchers: DispatcherProvider
) {

    suspend operator fun invoke(
        backupPassword: CharArray,
        iterations: Int = KeyDerivation.DEFAULT_ITERATIONS,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): ExportBackupResult = withContext(dispatchers.default) {
        var derivedKey: ByteArray? = null
        try {
            if (backupPassword.size < MIN_MASTER_PASSWORD_LENGTH) {
                return@withContext ExportBackupResult.PasswordTooShort
            }

            val credentials = vaultRepository.getAllCredentialsSnapshot()
            val payloadJson = BackupJsonCodec.encodePayload(
                BackupVaultPayload(
                    exportedAtEpochMillis = nowEpochMillis,
                    credentials = credentials
                )
            )

            val salt = keyDerivation.generateSalt()
            derivedKey = keyDerivation.deriveKey(
                password = backupPassword,
                salt = salt,
                iterations = iterations
            )
            val encryptedPayload = aesGcmCipher.encryptString(
                plaintext = payloadJson,
                key = derivedKey,
                associatedData = BACKUP_AAD
            )
            val envelopeJson = BackupJsonCodec.encodeEnvelope(
                EncryptedBackupEnvelope(
                    format = BackupJsonCodec.FORMAT_ID,
                    version = BackupJsonCodec.FORMAT_VERSION,
                    kdf = BackupJsonCodec.KDF_NAME,
                    iterations = iterations,
                    saltBase64 = Base64.getEncoder().encodeToString(salt),
                    encryptedPayload = encryptedPayload
                )
            )
            ExportBackupResult.Success(
                backupBytes = envelopeJson.toByteArray(Charsets.UTF_8),
                credentialCount = credentials.size
            )
        } catch (_: CryptoException.VaultLockedException) {
            ExportBackupResult.VaultLocked
        } catch (e: Throwable) {
            ExportBackupResult.Error(e)
        } finally {
            backupPassword.fill('\u0000')
            derivedKey?.fill(0)
        }
    }

    internal companion object {
        val BACKUP_AAD: ByteArray = "atalaya:backup:v1".toByteArray(Charsets.UTF_8)
    }
}

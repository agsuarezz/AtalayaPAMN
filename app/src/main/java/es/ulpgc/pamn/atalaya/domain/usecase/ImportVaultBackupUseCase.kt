package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.AesGcmCipher
import es.ulpgc.pamn.atalaya.core.security.CryptoException
import es.ulpgc.pamn.atalaya.core.security.KeyDerivation
import es.ulpgc.pamn.atalaya.data.backup.BackupFormatException
import es.ulpgc.pamn.atalaya.data.backup.BackupJsonCodec
import es.ulpgc.pamn.atalaya.domain.repository.VaultRepository
import java.util.Base64
import javax.inject.Inject
import kotlinx.coroutines.withContext

/** Resultado tipado de la importación de una copia de seguridad cifrada. */
sealed interface ImportBackupResult {
    data class Success(val importedCount: Int, val skippedCount: Int) : ImportBackupResult
    data object InvalidFormat : ImportBackupResult
    data object InvalidPasswordOrTampered : ImportBackupResult
    data object VaultLocked : ImportBackupResult
    data class Error(val cause: Throwable) : ImportBackupResult
}

/**
 * Verifica, descifra e importa credenciales desde un fichero de copia cifrada de Atalaya,
 * omitiendo duplicados exactos ya presentes en la bóveda local.
 */
class ImportVaultBackupUseCase @Inject constructor(
    private val vaultRepository: VaultRepository,
    private val keyDerivation: KeyDerivation,
    private val aesGcmCipher: AesGcmCipher,
    private val dispatchers: DispatcherProvider
) {

    suspend operator fun invoke(
        backupBytes: ByteArray,
        backupPassword: CharArray
    ): ImportBackupResult = withContext(dispatchers.default) {
        var derivedKey: ByteArray? = null
        try {
            if (backupBytes.isEmpty() || backupPassword.isEmpty()) {
                return@withContext if (backupPassword.isEmpty()) {
                    ImportBackupResult.InvalidPasswordOrTampered
                } else {
                    ImportBackupResult.InvalidFormat
                }
            }

            // Verifica que la bóveda esté abierta antes de invertir tiempo en KDF.
            val existingCredentials = vaultRepository.getAllCredentialsSnapshot()

            val envelope = BackupJsonCodec.decodeEnvelope(backupBytes.toString(Charsets.UTF_8))
            if (
                envelope.format != BackupJsonCodec.FORMAT_ID ||
                envelope.version != BackupJsonCodec.FORMAT_VERSION ||
                envelope.kdf != BackupJsonCodec.KDF_NAME ||
                envelope.iterations < KeyDerivation.MIN_ITERATIONS
            ) {
                return@withContext ImportBackupResult.InvalidFormat
            }

            val salt = try {
                Base64.getDecoder().decode(envelope.saltBase64)
            } catch (_: IllegalArgumentException) {
                return@withContext ImportBackupResult.InvalidFormat
            }
            if (salt.size < KeyDerivation.MIN_SALT_SIZE) {
                return@withContext ImportBackupResult.InvalidFormat
            }

            derivedKey = keyDerivation.deriveKey(
                password = backupPassword,
                salt = salt,
                iterations = envelope.iterations
            )
            val decryptedJson = aesGcmCipher.decryptString(
                encodedPayload = envelope.encryptedPayload,
                key = derivedKey,
                associatedData = ExportVaultBackupUseCase.BACKUP_AAD
            )
            val payload = BackupJsonCodec.decodePayload(decryptedJson)

            val existingSignatures = existingCredentials
                .map { Triple(it.title, it.username, it.password) }
                .toMutableSet()

            var imported = 0
            var skipped = 0
            for (credential in payload.credentials) {
                val signature = Triple(credential.title, credential.username, credential.password)
                if (signature in existingSignatures) {
                    skipped++
                } else {
                    vaultRepository.saveCredential(credential.copy(id = 0L))
                    existingSignatures.add(signature)
                    imported++
                }
            }

            ImportBackupResult.Success(importedCount = imported, skippedCount = skipped)
        } catch (_: CryptoException.VaultLockedException) {
            ImportBackupResult.VaultLocked
        } catch (_: CryptoException.AuthenticationFailedException) {
            ImportBackupResult.InvalidPasswordOrTampered
        } catch (_: BackupFormatException) {
            ImportBackupResult.InvalidFormat
        } catch (_: CryptoException.CryptoOperationException) {
            ImportBackupResult.InvalidFormat
        } catch (e: Throwable) {
            ImportBackupResult.Error(e)
        } finally {
            backupPassword.fill('\u0000')
            derivedKey?.fill(0)
        }
    }
}

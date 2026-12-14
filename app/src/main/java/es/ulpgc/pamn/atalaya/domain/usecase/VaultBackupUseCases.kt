package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.domain.model.MIN_MASTER_PASSWORD_LENGTH
import es.ulpgc.pamn.atalaya.domain.repository.VaultBackupCodec
import es.ulpgc.pamn.atalaya.domain.repository.VaultRepository
import javax.inject.Inject

class ExportVaultBackupUseCase @Inject constructor(
    private val vault: VaultRepository,
    private val codec: VaultBackupCodec
) {
    suspend operator fun invoke(password: CharArray): ByteArray = try {
        require(password.size >= MIN_MASTER_PASSWORD_LENGTH)
        codec.encrypt(vault.getAllCredentialsSnapshot(), password)
    } finally {
        password.fill('\u0000')
    }
}

/** Verifica y descifra el documento completo antes de iniciar la transacción de Room. */
class ImportVaultBackupUseCase @Inject constructor(
    private val vault: VaultRepository,
    private val codec: VaultBackupCodec
) {
    suspend operator fun invoke(document: ByteArray, password: CharArray): Int = try {
        require(password.isNotEmpty())
        vault.importNewCredentials(codec.decrypt(document, password))
    } finally {
        password.fill('\u0000')
    }
}

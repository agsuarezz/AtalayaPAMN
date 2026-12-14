package es.ulpgc.pamn.atalaya.domain.repository

import es.ulpgc.pamn.atalaya.domain.model.Credential

interface VaultBackupCodec {
    suspend fun encrypt(credentials: List<Credential>, password: CharArray): ByteArray
    suspend fun decrypt(document: ByteArray, password: CharArray): List<Credential>
}

class InvalidVaultBackupException : Exception()

class VaultBackupTooLargeException : Exception()

const val MAX_VAULT_BACKUP_BYTES = 8 * 1024 * 1024

package es.ulpgc.pamn.atalaya.data.backup

import android.util.JsonReader
import android.util.JsonToken
import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.core.security.AesGcmCipher
import es.ulpgc.pamn.atalaya.core.security.CryptoException
import es.ulpgc.pamn.atalaya.core.security.EncryptedPayload
import es.ulpgc.pamn.atalaya.core.security.KeyDerivation
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.repository.InvalidVaultBackupException
import es.ulpgc.pamn.atalaya.domain.repository.MAX_VAULT_BACKUP_BYTES
import es.ulpgc.pamn.atalaya.domain.repository.VaultBackupCodec
import es.ulpgc.pamn.atalaya.domain.repository.VaultBackupTooLargeException
import java.io.IOException
import java.util.Base64
import javax.inject.Inject
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Formato v1 portable. Los datos de la bóveda se guardan dentro del bloque cifrado. */
class JsonVaultBackupCodec @Inject constructor(
    private val keyDerivation: KeyDerivation,
    private val cipher: AesGcmCipher,
    private val dispatchers: DispatcherProvider
) : VaultBackupCodec {
    override suspend fun encrypt(credentials: List<Credential>, password: CharArray): ByteArray =
        withContext(dispatchers.default) {
            val salt = keyDerivation.generateSalt(SALT_BYTES)
            val entries = JSONArray()
            credentials.forEach { entries.put(it.toBackupJson()) }
            val plain = entries.toString().toByteArray(Charsets.UTF_8)
            val payload = try {
                if (plain.size > MAX_VAULT_BACKUP_BYTES) throw VaultBackupTooLargeException()
                withBackupKey(password, salt) { key ->
                    cipher.encrypt(plain, key, BACKUP_AAD).toStorageString()
                }
            } finally {
                plain.fill(0)
            }
            JSONObject()
                .put("format", FORMAT)
                .put("version", VERSION)
                .put("salt", Base64.getEncoder().encodeToString(salt))
                .put("payload", payload)
                .toString()
                .toByteArray(Charsets.UTF_8)
                .also { if (it.size > MAX_VAULT_BACKUP_BYTES) throw VaultBackupTooLargeException() }
        }

    override suspend fun decrypt(document: ByteArray, password: CharArray): List<Credential> =
        withContext(dispatchers.default) {
            if (document.size > MAX_VAULT_BACKUP_BYTES) throw VaultBackupTooLargeException()
            try {
                val envelope = readDocument(document) { readFields(ENVELOPE_FIELDS) }
                if (envelope["format"] != FORMAT || envelope["version"] != VERSION.toLong()) {
                    throw InvalidVaultBackupException()
                }
                val salt = Base64.getDecoder().decode(envelope.requiredText("salt"))
                if (salt.size != SALT_BYTES) throw InvalidVaultBackupException()
                val payload = EncryptedPayload.fromStorageString(envelope.requiredText("payload"))
                val plain = withBackupKey(password, salt) { key -> cipher.decrypt(payload, key, BACKUP_AAD) }
                try {
                    readDocument(plain) {
                        beginArray()
                        val entries = buildList {
                            while (hasNext()) add(readFields(CREDENTIAL_FIELDS).toCredential())
                        }
                        endArray()
                        entries
                    }
                } finally {
                    plain.fill(0)
                }
            } catch (_: IOException) {
                throw InvalidVaultBackupException()
            } catch (_: IllegalStateException) {
                throw InvalidVaultBackupException()
            } catch (_: IllegalArgumentException) {
                throw InvalidVaultBackupException()
            } catch (_: CryptoException.CryptoOperationException) {
                throw InvalidVaultBackupException()
            }
        }

    private fun <T> withBackupKey(password: CharArray, salt: ByteArray, block: (ByteArray) -> T): T {
        val key = keyDerivation.deriveKey(password, salt, PBKDF2_ITERATIONS)
        return try {
            block(key)
        } finally {
            key.fill(0)
        }
    }

    private fun <T> readDocument(bytes: ByteArray, read: JsonReader.() -> T): T =
        JsonReader(bytes.inputStream().reader(Charsets.UTF_8)).use { reader ->
            val value = reader.read()
            if (reader.peek() != JsonToken.END_DOCUMENT) throw InvalidVaultBackupException()
            value
        }

    /** Cada objeto v1 tiene campos planos y conocidos. No se recorren estructuras arbitrarias. */
    private fun JsonReader.readFields(allowed: Set<String>): Map<String, Any> {
        val fields = mutableMapOf<String, Any>()
        beginObject()
        while (hasNext()) {
            val name = nextName()
            if (name !in allowed || name in fields) throw InvalidVaultBackupException()
            fields[name] = when (peek()) {
                JsonToken.STRING -> nextString()
                JsonToken.NUMBER -> nextString().toLongOrNull() ?: throw InvalidVaultBackupException()
                else -> throw InvalidVaultBackupException()
            }
        }
        endObject()
        return fields
    }

    private fun Credential.toBackupJson(): JSONObject = JSONObject()
        .put("title", title)
        .put("username", username)
        .put("password", password)
        .put("url", url)
        .put("notes", notes)
        .put("category", category.name)
        .put("createdAt", createdAtEpochMillis)
        .put("updatedAt", updatedAtEpochMillis)

    private fun Map<String, Any>.toCredential(): Credential = Credential(
        title = requiredText("title"),
        username = requiredText("username"),
        password = requiredText("password"),
        url = requiredText("url"),
        notes = requiredText("notes"),
        category = CredentialCategory.valueOf(requiredText("category")),
        createdAtEpochMillis = requiredTimestamp("createdAt"),
        updatedAtEpochMillis = requiredTimestamp("updatedAt")
    ).also {
        if (it.title.isBlank() || it.username.isBlank() || it.password.isEmpty()) throw InvalidVaultBackupException()
    }

    private fun Map<String, Any>.requiredText(name: String): String =
        this[name] as? String ?: throw InvalidVaultBackupException()

    private fun Map<String, Any>.requiredTimestamp(name: String): Long =
        this[name] as? Long ?: throw InvalidVaultBackupException()

    private companion object {
        const val FORMAT = "atalaya-vault-backup"
        const val VERSION = 1
        const val SALT_BYTES = 16
        const val PBKDF2_ITERATIONS = 310_000
        val BACKUP_AAD = "atalaya-vault-backup:v1".toByteArray(Charsets.UTF_8)
        val ENVELOPE_FIELDS = setOf("format", "version", "salt", "payload")
        val CREDENTIAL_FIELDS = setOf("title", "username", "password", "url", "notes", "category", "createdAt", "updatedAt")
    }
}

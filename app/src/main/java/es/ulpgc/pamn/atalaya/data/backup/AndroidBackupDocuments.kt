package es.ulpgc.pamn.atalaya.data.backup

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.domain.repository.MAX_VAULT_BACKUP_BYTES
import es.ulpgc.pamn.atalaya.domain.repository.VaultBackupTooLargeException
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Lee y escribe solo los documentos autorizados por el selector del sistema. */
class AndroidBackupDocuments @Inject constructor(
    @ApplicationContext context: Context,
    private val dispatchers: DispatcherProvider
) {
    private val resolver = context.contentResolver

    suspend fun read(uri: Uri): ByteArray = withContext(dispatchers.io) {
        val input = resolver.openInputStream(uri) ?: throw IOException()
        input.use { stream ->
            val document = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                ensureActive()
                val length = stream.read(buffer)
                if (length < 0) break
                if (document.size() + length > MAX_VAULT_BACKUP_BYTES) throw VaultBackupTooLargeException()
                document.write(buffer, 0, length)
            }
            document.toByteArray()
        }
    }

    suspend fun write(uri: Uri, encrypted: ByteArray) = withContext(dispatchers.io) {
        val output = resolver.openOutputStream(uri, "wt") ?: throw IOException()
        output.use { it.write(encrypted) }
    }
}

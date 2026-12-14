package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.domain.repository.InvalidPwnedRangeException
import es.ulpgc.pamn.atalaya.domain.repository.PwnedPasswordsGateway
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.net.ssl.SSLException
import kotlinx.coroutines.withContext

sealed interface PwnedPasswordResult {
    data class Found(val occurrences: Int) : PwnedPasswordResult
    data object NotFound : PwnedPasswordResult
    data object ConnectionUnavailable : PwnedPasswordResult
    data object ServiceError : PwnedPasswordResult
}

/** Calcula el SHA-1 para el protocolo HIBP y verifica el sufijo localmente. */
class CheckPwnedPasswordUseCase @Inject constructor(
    private val gateway: PwnedPasswordsGateway,
    private val dispatchers: DispatcherProvider
) {
    suspend operator fun invoke(password: String): PwnedPasswordResult = withContext(dispatchers.default) {
        val bytes = password.toByteArray(Charsets.UTF_8)
        val hash = try {
            MessageDigest.getInstance("SHA-1").digest(bytes).toHexString(HexFormat.UpperCase)
        } finally {
            bytes.fill(0)
        }
        try {
            val suffix = hash.substring(PREFIX_LENGTH)
            val range = gateway.getRange(hash.take(PREFIX_LENGTH))
            val rows = range.lineSequence().filter { it.isNotBlank() }
            var hasRows = false
            var occurrences = 0
            for (row in rows) {
                val match = RANGE_ROW.matchEntire(row) ?: throw InvalidPwnedRangeException()
                val (responseSuffix, count) = match.destructured
                val parsed = count.toIntOrNull() ?: throw InvalidPwnedRangeException()
                if (responseSuffix == suffix) occurrences = parsed
                hasRows = true
            }
            if (!hasRows) return@withContext PwnedPasswordResult.ServiceError
            if (occurrences > 0) PwnedPasswordResult.Found(occurrences) else PwnedPasswordResult.NotFound
        } catch (_: InvalidPwnedRangeException) {
            PwnedPasswordResult.ServiceError
        } catch (_: SSLException) {
            PwnedPasswordResult.ServiceError
        } catch (_: IOException) {
            PwnedPasswordResult.ConnectionUnavailable
        }
    }

    private companion object {
        const val PREFIX_LENGTH = 5
        val RANGE_ROW = Regex("([0-9A-F]{35}):([0-9]+)")
    }
}

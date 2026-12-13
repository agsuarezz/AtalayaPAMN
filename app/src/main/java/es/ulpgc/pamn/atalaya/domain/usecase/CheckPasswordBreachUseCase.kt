package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.domain.repository.HibpCheckResult
import es.ulpgc.pamn.atalaya.domain.repository.HibpRepository
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import kotlinx.coroutines.withContext

/**
 * Comprueba si una contraseña aparece en filtraciones públicas mediante el protocolo
 * k-anonymity de Have I Been Pwned: calcula SHA-1 en local, envía solo los primeros
 * 5 caracteres hexadecimales y compara localmente el sufijo de 35 caracteres.
 */
class CheckPasswordBreachUseCase @Inject constructor(
    private val hibpRepository: HibpRepository,
    private val dispatchers: DispatcherProvider
) {

    suspend operator fun invoke(password: String): HibpCheckResult {
        if (password.isEmpty()) return HibpCheckResult.Safe

        val (prefix, suffix) = withContext(dispatchers.default) {
            val sha1Hex = sha1HexUpper(password)
            sha1Hex.substring(0, PREFIX_LENGTH) to sha1Hex.substring(PREFIX_LENGTH)
        }

        val response = hibpRepository.fetchRangeSuffixes(prefix)
        return response.fold(
            onSuccess = { body ->
                val occurrences = findOccurrences(body = body, expectedSuffix = suffix)
                if (occurrences > 0) {
                    HibpCheckResult.Compromised(occurrences)
                } else {
                    HibpCheckResult.Safe
                }
            },
            onFailure = { error ->
                if (error is IOException) {
                    HibpCheckResult.NetworkUnavailable
                } else {
                    HibpCheckResult.Error(error.message ?: "Error al consultar HIBP")
                }
            }
        )
    }

    internal fun sha1HexUpper(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1")
            .digest(input.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (byte in digest) {
                val value = byte.toInt() and 0xFF
                append(HEX_CHARS[value ushr 4])
                append(HEX_CHARS[value and 0x0F])
            }
        }
    }

    internal fun findOccurrences(body: String, expectedSuffix: String): Int {
        for (rawLine in body.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val separatorIndex = line.indexOf(':')
            if (separatorIndex <= 0) continue
            val candidateSuffix = line.substring(0, separatorIndex).trim()
            if (candidateSuffix.equals(expectedSuffix, ignoreCase = true)) {
                val count = line.substring(separatorIndex + 1).trim().toIntOrNull() ?: 0
                return count.coerceAtLeast(0)
            }
        }
        return 0
    }

    private companion object {
        const val PREFIX_LENGTH = 5
        const val HEX_CHARS = "0123456789ABCDEF"
    }
}

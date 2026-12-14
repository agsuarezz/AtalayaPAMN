package es.ulpgc.pamn.atalaya.data.remote

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.domain.repository.InvalidPwnedRangeException
import es.ulpgc.pamn.atalaya.domain.repository.PwnedPasswordsGateway
import java.net.URL
import javax.inject.Inject
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Realiza una consulta HTTPS a la API pública por un prefijo de cinco caracteres. */
class HttpPwnedPasswordsGateway @Inject constructor(
    private val dispatchers: DispatcherProvider
) : PwnedPasswordsGateway {
    override suspend fun getRange(prefix: String): String = withContext(dispatchers.io) {
        require(PREFIX_PATTERN.matches(prefix))
        val connection = URL("https://api.pwnedpasswords.com/range/$prefix")
            .openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", "Atalaya-Android")
            connection.setRequestProperty("Add-Padding", "true")
            if (connection.responseCode != HttpsURLConnection.HTTP_OK) throw InvalidPwnedRangeException()
            connection.inputStream.bufferedReader(Charsets.US_ASCII).use { reader ->
                val response = StringBuilder()
                val buffer = CharArray(4096)
                while (true) {
                    ensureActive()
                    val read = reader.read(buffer)
                    if (read < 0) break
                    if (response.length + read > MAX_RESPONSE_CHARS) throw InvalidPwnedRangeException()
                    response.append(buffer, 0, read)
                }
                response.toString()
            }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        val PREFIX_PATTERN = Regex("[0-9A-F]{5}")
        const val TIMEOUT_MS = 8_000
        const val MAX_RESPONSE_CHARS = 256 * 1024
    }
}

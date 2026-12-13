package es.ulpgc.pamn.atalaya.data.remote

import es.ulpgc.pamn.atalaya.core.dispatchers.DispatcherProvider
import es.ulpgc.pamn.atalaya.domain.repository.HibpRepository
import java.io.IOException
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.withContext

/**
 * Cliente HTTPS sin dependencias externas para la API Pwned Passwords v3 (k-anonymity).
 * Envía únicamente el prefijo SHA-1 de 5 caracteres hexadecimales junto con `Add-Padding: true`.
 */
@Singleton
class HibpApiClient @Inject constructor(
    private val dispatchers: DispatcherProvider
) : HibpRepository {

    override suspend fun fetchRangeSuffixes(sha1Prefix: String): Result<String> =
        withContext(dispatchers.io) {
            val normalized = sha1Prefix.uppercase()
            if (!PREFIX_REGEX.matches(normalized)) {
                return@withContext Result.failure(
                    IllegalArgumentException("El prefijo SHA-1 debe tener exactamente 5 caracteres hexadecimales")
                )
            }

            var connection: HttpsURLConnection? = null
            try {
                val url = URL("$RANGE_BASE_URL$normalized")
                connection = (url.openConnection() as HttpsURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MILLIS
                    readTimeout = TIMEOUT_MILLIS
                    useCaches = false
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Add-Padding", "true")
                }

                val statusCode = connection.responseCode
                if (statusCode != HttpsURLConnection.HTTP_OK) {
                    return@withContext Result.failure(
                        IOException("Respuesta HTTP inesperada de HIBP: $statusCode")
                    )
                }

                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                Result.success(body)
            } catch (e: IOException) {
                Result.failure(e)
            } finally {
                connection?.disconnect()
            }
        }

    internal companion object {
        const val RANGE_BASE_URL = "https://api.pwnedpasswords.com/range/"
        const val USER_AGENT = "Atalaya-PAMN-ULPGC/1.0"
        const val TIMEOUT_MILLIS = 8_000
        val PREFIX_REGEX = Regex("^[0-9A-F]{5}$")
    }
}

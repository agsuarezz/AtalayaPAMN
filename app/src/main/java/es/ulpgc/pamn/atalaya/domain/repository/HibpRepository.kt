package es.ulpgc.pamn.atalaya.domain.repository

/** Resultado tipado de la comprobación de filtraciones mediante Have I Been Pwned. */
sealed interface HibpCheckResult {
    data object Safe : HibpCheckResult
    data class Compromised(val occurrences: Int) : HibpCheckResult
    data object NetworkUnavailable : HibpCheckResult
    data class Error(val message: String) : HibpCheckResult
}

/**
 * Cliente de consultas por rango a Pwned Passwords (k-anonymity).
 * Solo acepta un prefijo SHA-1 de 5 caracteres hexadecimales.
 */
interface HibpRepository {
    suspend fun fetchRangeSuffixes(sha1Prefix: String): Result<String>
}

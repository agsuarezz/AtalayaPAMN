package es.ulpgc.pamn.atalaya.domain.usecase

import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.domain.repository.VaultRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Observa las credenciales descifradas de la bóveda y aplica filtrado por categoría y búsqueda
 * en memoria. Nunca inspecciona el campo `password` durante la búsqueda para evitar filtraciones
 * por inferencia.
 */
class ObserveFilteredCredentialsUseCase @Inject constructor(
    private val vaultRepository: VaultRepository
) {
    operator fun invoke(
        query: String = "",
        category: CredentialCategory? = null
    ): Flow<List<Credential>> {
        return vaultRepository.observeCredentials().map { credentials ->
            filter(credentials = credentials, query = query, category = category)
        }
    }

    fun filter(
        credentials: List<Credential>,
        query: String,
        category: CredentialCategory?
    ): List<Credential> {
        val normalizedQuery = query.trim()
        return credentials.filter { credential ->
            val matchesCategory = category == null || credential.category == category
            val matchesQuery = normalizedQuery.isEmpty() ||
                credential.title.contains(normalizedQuery, ignoreCase = true) ||
                credential.username.contains(normalizedQuery, ignoreCase = true) ||
                credential.url.contains(normalizedQuery, ignoreCase = true) ||
                credential.notes.contains(normalizedQuery, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }
}

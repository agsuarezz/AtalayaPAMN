package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.annotation.StringRes
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory

/** Mensaje temporal de estado en formato log mostrado en la lista de bóveda. */
data class VaultStatusBanner(
    @param:StringRes val messageRes: Int,
    val isError: Boolean = false
)

/** Contenido visible de la pantalla principal de la bóveda cuando la carga tiene éxito. */
data class VaultListContent(
    val credentials: List<Credential> = emptyList(),
    val totalCount: Int = 0,
    val query: String = "",
    val selectedCategory: CredentialCategory? = null,
    val statusBanner: VaultStatusBanner? = null
)

/** Eventos de navegación efímeros emitidos por [VaultListViewModel]. */
sealed interface VaultListEvent {
    data object NavigateToUnlock : VaultListEvent
}

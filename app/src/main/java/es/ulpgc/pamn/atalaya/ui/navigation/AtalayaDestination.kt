package es.ulpgc.pamn.atalaya.ui.navigation

/** Destinos principales del grafo de navegación de Atalaya. */
enum class AtalayaDestination(val route: String) {
    Boot("boot"),
    Unlock("unlock"),
    VaultList("vault_list"),
    CredentialDetail("credential_detail/{credentialId}"),
    CredentialForm("credential_form?credentialId={credentialId}"),
    Generator("generator"),
    Settings("settings");

    companion object {
        const val ARG_CREDENTIAL_ID = "credentialId"
        const val NO_CREDENTIAL_ID = -1L

        fun credentialDetailRoute(credentialId: Long): String =
            "credential_detail/$credentialId"

        fun credentialFormRoute(credentialId: Long? = null): String =
            if (credentialId != null && credentialId > 0L) {
                "credential_form?credentialId=$credentialId"
            } else {
                "credential_form"
            }
    }
}

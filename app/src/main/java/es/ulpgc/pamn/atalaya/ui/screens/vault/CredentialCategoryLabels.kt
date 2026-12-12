package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.annotation.StringRes
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory

/** Devuelve el recurso de cadena en español correspondiente a cada [CredentialCategory]. */
@StringRes
fun CredentialCategory.labelRes(): Int = when (this) {
    CredentialCategory.GENERAL -> R.string.category_general
    CredentialCategory.SOCIAL -> R.string.category_social
    CredentialCategory.BANKING -> R.string.category_banking
    CredentialCategory.WORK -> R.string.category_work
    CredentialCategory.EMAIL -> R.string.category_email
    CredentialCategory.WIFI -> R.string.category_wifi
    CredentialCategory.OTHER -> R.string.category_other
}

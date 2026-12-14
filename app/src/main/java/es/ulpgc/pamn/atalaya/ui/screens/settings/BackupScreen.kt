package es.ulpgc.pamn.atalaya.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.domain.model.MIN_MASTER_PASSWORD_LENGTH
import es.ulpgc.pamn.atalaya.ui.components.RetroButton
import es.ulpgc.pamn.atalaya.ui.components.RetroCard
import es.ulpgc.pamn.atalaya.ui.components.RetroSecretField
import es.ulpgc.pamn.atalaya.ui.components.RetroTopBar

@Composable
fun BackupScreen(
    content: BackupContent,
    onConfirm: (CharArray) -> Unit,
    onClose: () -> Unit
) {
    val exporting = content.direction == BackupDirection.EXPORT
    val completed = content.result == BackupResult.Exported || content.result is BackupResult.Imported
    val action = stringResource(if (exporting) R.string.backup_export else R.string.backup_import)
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }

    BackHandler(onBack = onClose)
    Scaffold(
        topBar = { RetroTopBar(title = action, onNavigateBack = onClose) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            RetroCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!completed) {
                        Text(
                            if (exporting) stringResource(R.string.backup_export_help, MIN_MASTER_PASSWORD_LENGTH)
                            else stringResource(R.string.backup_import_help)
                        )
                        RetroSecretField(
                            label = stringResource(R.string.backup_password),
                            value = password,
                            enabled = !content.processing,
                            onValueChange = { password = it }
                        )
                        if (exporting) {
                            RetroSecretField(
                                label = stringResource(R.string.auth_setup_confirm_label),
                                value = confirmation,
                                enabled = !content.processing,
                                onValueChange = { confirmation = it }
                            )
                            if (confirmation.isNotEmpty() && password != confirmation) {
                                Text(
                                    stringResource(R.string.auth_error_passwords_mismatch),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        val valid = if (exporting) {
                            password.length >= MIN_MASTER_PASSWORD_LENGTH && password == confirmation
                        } else {
                            password.isNotEmpty()
                        }
                        RetroButton(
                            text = action,
                            enabled = valid && !content.processing,
                            onClick = {
                                val submitted = password.toCharArray()
                                password = ""
                                confirmation = ""
                                onConfirm(submitted)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    val message = if (content.processing) stringResource(R.string.backup_processing)
                    else backupMessage(content.result)
                    if (message != null) {
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun backupMessage(result: BackupResult?): String? = when (result) {
    null -> null
    BackupResult.Exported -> stringResource(R.string.backup_exported)
    is BackupResult.Imported -> pluralStringResource(R.plurals.backup_imported, result.count, result.count)
    BackupResult.AuthenticationFailed -> stringResource(R.string.backup_auth_failed)
    BackupResult.InvalidFile -> stringResource(R.string.backup_invalid_file)
    BackupResult.TooLarge -> stringResource(R.string.backup_too_large)
    BackupResult.FileAccessFailed -> stringResource(R.string.backup_file_access_failed)
    BackupResult.VaultOperationFailed -> stringResource(R.string.backup_vault_failed)
}

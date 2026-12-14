package es.ulpgc.pamn.atalaya.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.core.security.BiometricPromptHelper
import es.ulpgc.pamn.atalaya.core.security.findFragmentActivity
import es.ulpgc.pamn.atalaya.domain.model.MIN_MASTER_PASSWORD_LENGTH
import es.ulpgc.pamn.atalaya.domain.usecase.ChangeMasterPasswordResult
import es.ulpgc.pamn.atalaya.ui.components.RetroButton
import es.ulpgc.pamn.atalaya.ui.components.RetroButtonVariant
import es.ulpgc.pamn.atalaya.ui.components.RetroCard
import es.ulpgc.pamn.atalaya.ui.components.RetroSecretField
import es.ulpgc.pamn.atalaya.ui.components.RetroToggleRow

@Composable
internal fun VaultSecurityControls(viewModel: VaultSecuritySettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findFragmentActivity()
    val title = stringResource(R.string.biometric_prompt_enroll_title)
    val subtitle = stringResource(R.string.biometric_prompt_enroll_subtitle)
    val cancel = stringResource(R.string.settings_cancel)

    LaunchedEffect(viewModel, activity, title, subtitle, cancel) {
        viewModel.biometricPrompts.collect { cipher ->
            if (activity == null) {
                viewModel.onBiometricFailed()
            } else {
                BiometricPromptHelper.authenticateWithCrypto(
                    activity = activity,
                    cipher = cipher,
                    title = title,
                    subtitle = subtitle,
                    negativeButtonText = cancel,
                    onSuccess = viewModel::onBiometricAuthenticated,
                    onCancelled = viewModel::onBiometricCancelled,
                    onError = { _, _ -> viewModel.onBiometricFailed() }
                )
            }
        }
    }

    RetroCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RetroToggleRow(
                label = stringResource(R.string.settings_biometric_title),
                checked = state.biometricsEnabled,
                enabled = !state.loadingBiometrics && !state.biometricBusy &&
                    (state.biometricsAvailable || state.biometricsEnabled),
                supportingText = when {
                    state.loadingBiometrics -> null
                    !state.biometricsAvailable -> stringResource(R.string.settings_biometric_unavailable)
                    else -> null
                },
                onCheckedChange = viewModel::onBiometricChanged
            )
            state.biometricMessage?.let { message -> SettingsStatus(stringResource(message)) }
            ChangeMasterPasswordControls(
                state = state,
                onSave = viewModel::onChangeMaster,
                onDismissResult = viewModel::onDismissMasterResult
            )
        }
    }
}

@Composable
private fun ChangeMasterPasswordControls(
    state: VaultSecurityContent,
    onSave: (CharArray, CharArray) -> Unit,
    onDismissResult: () -> Unit
) {
    var editing by remember { mutableStateOf(false) }

    if (editing && state.masterResult != ChangeMasterPasswordResult.SUCCESS) {
        var current by remember { mutableStateOf("") }
        var replacement by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        val enabled = !state.changingMaster
        RetroSecretField(
            stringResource(R.string.settings_master_current), current,
            onValueChange = { current = it }, enabled = enabled
        )
        RetroSecretField(
            stringResource(R.string.settings_master_new), replacement,
            onValueChange = { replacement = it }, enabled = enabled
        )
        RetroSecretField(
            stringResource(R.string.auth_setup_confirm_label), confirm,
            onValueChange = { confirm = it }, enabled = enabled
        )
        Text(stringResource(R.string.settings_master_help, MIN_MASTER_PASSWORD_LENGTH))
        if (confirm.isNotEmpty() && replacement != confirm) {
            Text(stringResource(R.string.auth_error_passwords_mismatch), color = MaterialTheme.colorScheme.error)
        }
        RetroButton(
            text = stringResource(R.string.settings_master_save),
            onClick = {
                val oldPassword = current.toCharArray()
                val newPassword = replacement.toCharArray()
                current = ""
                replacement = ""
                confirm = ""
                onSave(oldPassword, newPassword)
            },
            enabled = enabled && current.isNotEmpty() &&
                replacement.length >= MIN_MASTER_PASSWORD_LENGTH && replacement == confirm,
            modifier = Modifier.fillMaxWidth()
        )
        RetroButton(
            text = stringResource(R.string.settings_cancel),
            enabled = enabled,
            onClick = { editing = false; onDismissResult() },
            variant = RetroButtonVariant.SECONDARY,
            modifier = Modifier.fillMaxWidth()
        )
    } else {
        RetroButton(
            text = stringResource(R.string.settings_master_change),
            onClick = { onDismissResult(); editing = true },
            variant = RetroButtonVariant.SECONDARY,
            modifier = Modifier.fillMaxWidth()
        )
    }

    val message = when (state.masterResult) {
        null -> if (state.changingMaster) R.string.settings_master_processing else null
        ChangeMasterPasswordResult.SUCCESS -> R.string.settings_master_changed
        ChangeMasterPasswordResult.INVALID_CURRENT -> R.string.auth_error_invalid_password
        ChangeMasterPasswordResult.INVALID_NEW -> R.string.auth_error_password_too_short
        ChangeMasterPasswordResult.LOCKED -> R.string.settings_locked
        ChangeMasterPasswordResult.ERROR -> R.string.settings_master_error
    }
    if (message != null) SettingsStatus(stringResource(message))
}

@Composable
private fun SettingsStatus(message: String) {
    Text(
        text = message,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )
}

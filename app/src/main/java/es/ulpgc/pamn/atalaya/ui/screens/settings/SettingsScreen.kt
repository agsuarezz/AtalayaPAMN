package es.ulpgc.pamn.atalaya.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.core.security.BiometricAvailability
import es.ulpgc.pamn.atalaya.core.security.BiometricPromptHelper
import es.ulpgc.pamn.atalaya.core.security.findFragmentActivity
import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import es.ulpgc.pamn.atalaya.domain.model.InactivityTimeout
import es.ulpgc.pamn.atalaya.domain.model.PasswordStrengthResult
import es.ulpgc.pamn.atalaya.ui.components.RetroButton
import es.ulpgc.pamn.atalaya.ui.components.RetroButtonVariant
import es.ulpgc.pamn.atalaya.ui.components.RetroCard
import es.ulpgc.pamn.atalaya.ui.components.RetroLogText
import es.ulpgc.pamn.atalaya.ui.components.RetroTextField
import es.ulpgc.pamn.atalaya.ui.components.RetroToggleRow
import es.ulpgc.pamn.atalaya.ui.components.RetroTopBar
import es.ulpgc.pamn.atalaya.ui.screens.auth.PasswordStrengthIndicator
import es.ulpgc.pamn.atalaya.ui.state.UiState
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onPrepareExternalPicker: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val enrollTitle = stringResource(R.string.biometric_prompt_enroll_title)
    val enrollSubtitle = stringResource(R.string.biometric_prompt_enroll_subtitle)
    val cancelLabel = stringResource(R.string.biometric_prompt_cancel)

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) {
            viewModel.onExportPickerCancelled()
        } else {
            viewModel.onWritePendingExport { bytes ->
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                } ?: throw IOException("No se pudo abrir el destino SAF")
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) {
            viewModel.onImportPickerCancelled()
        } else {
            coroutineScope.launch {
                val readResult = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val output = ByteArrayOutputStream()
                            val buffer = ByteArray(8 * 1024)
                            var total = 0
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                total += read
                                if (total > SettingsViewModel.MAX_BACKUP_FILE_BYTES) {
                                    throw BackupFileTooLargeException()
                                }
                                output.write(buffer, 0, read)
                            }
                            output.toByteArray()
                        } ?: throw IOException("No se pudo abrir el origen SAF")
                    }
                }
                readResult.fold(
                    onSuccess = { bytes -> viewModel.onBackupFileLoaded(bytes) },
                    onFailure = { err ->
                        viewModel.onImportFileReadError(tooLarge = err is BackupFileTooLargeException)
                    }
                )
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.LaunchBiometricEnrollment -> {
                    val activity = context.findFragmentActivity()
                    if (activity == null) {
                        viewModel.onBiometricEnrollmentError()
                    } else {
                        BiometricPromptHelper.authenticateWithCrypto(
                            activity = activity,
                            cipher = event.cipher,
                            title = enrollTitle,
                            subtitle = enrollSubtitle,
                            negativeButtonText = cancelLabel,
                            onSuccess = viewModel::onBiometricEnrollmentAuthenticated,
                            onCancelled = viewModel::onBiometricEnrollmentCancelled,
                            onError = { _, _ -> viewModel.onBiometricEnrollmentError() }
                        )
                    }
                }
                is SettingsEvent.LaunchCreateBackupDocument -> {
                    onPrepareExternalPicker()
                    createBackupLauncher.launch(event.suggestedFileName)
                }
            }
        }
    }

    SettingsScreenContent(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onTriggerChange = viewModel::onTriggerChange,
        onInactivityTimeoutChange = viewModel::onInactivityTimeoutChange,
        onScanlinesChange = viewModel::onScanlinesChange,
        onBiometricToggle = viewModel::onBiometricToggle,
        onOpenChangeMasterPassword = viewModel::onOpenChangeMasterPasswordDialog,
        onSubmitChangeMasterPassword = viewModel::onSubmitChangeMasterPassword,
        onOpenExportBackup = viewModel::onOpenExportBackupDialog,
        onSubmitExportBackup = viewModel::onSubmitExportBackup,
        onStartImportBackup = {
            onPrepareExternalPicker()
            openBackupLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
        },
        onSubmitImportBackup = viewModel::onSubmitImportBackup,
        onDismissDialog = viewModel::onDismissDialog,
        onDismissFeedback = viewModel::onDismissFeedback,
        evaluateStrength = viewModel::evaluateStrength,
        modifier = modifier
    )
}

@Composable
fun SettingsScreenContent(
    uiState: UiState<SettingsContent>,
    onNavigateBack: () -> Unit,
    onTriggerChange: (AutoLockTrigger, Boolean) -> Unit,
    onInactivityTimeoutChange: (InactivityTimeout) -> Unit,
    modifier: Modifier = Modifier,
    onScanlinesChange: (Boolean) -> Unit = {},
    onBiometricToggle: (Boolean) -> Unit = {},
    onOpenChangeMasterPassword: () -> Unit = {},
    onSubmitChangeMasterPassword: (current: String, newPassword: String, confirm: String) -> Unit = { _, _, _ -> },
    onOpenExportBackup: () -> Unit = {},
    onSubmitExportBackup: (password: String, confirm: String) -> Unit = { _, _ -> },
    onStartImportBackup: () -> Unit = {},
    onSubmitImportBackup: (password: String) -> Unit = {},
    onDismissDialog: () -> Unit = {},
    onDismissFeedback: () -> Unit = {},
    evaluateStrength: ((String) -> PasswordStrengthResult)? = null
) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            RetroTopBar(stringResource(R.string.settings_title), onNavigateBack = onNavigateBack)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (uiState) {
                UiState.Loading -> Text(stringResource(R.string.settings_loading))
                is UiState.Error -> Text(
                    text = stringResource(R.string.settings_load_error),
                    color = colors.error
                )
                is UiState.Success -> {
                    val content = uiState.data
                    if (content.saveFailed) {
                        Text(
                            text = stringResource(R.string.settings_save_error),
                            color = colors.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                    if (content.feedback != null) {
                        SettingsFeedbackBanner(
                            feedback = content.feedback,
                            onDismiss = onDismissFeedback
                        )
                    }
                    BiometricsSettingsCard(
                        content = content,
                        onBiometricToggle = onBiometricToggle
                    )
                    MasterPasswordSettingsCard(
                        onOpenChangeMasterPassword = onOpenChangeMasterPassword
                    )
                    SensorSettings(content, onTriggerChange)
                    InactivitySettings(content.settings.inactivityTimeout, onInactivityTimeoutChange)
                    AppearanceSettingsCard(
                        scanlinesEnabled = content.settings.scanlinesEnabled,
                        onScanlinesChange = onScanlinesChange
                    )
                    BackupSettingsCard(
                        isBusy = content.backupBusy,
                        onExportClick = onOpenExportBackup,
                        onImportClick = onStartImportBackup
                    )

                    when (val dialog = content.activeDialog) {
                        is SettingsDialog.ChangeMasterPassword -> ChangeMasterPasswordDialog(
                            dialog = dialog,
                            evaluateStrength = evaluateStrength,
                            onConfirm = onSubmitChangeMasterPassword,
                            onDismiss = onDismissDialog
                        )
                        is SettingsDialog.ExportBackup -> ExportBackupDialog(
                            dialog = dialog,
                            onConfirm = onSubmitExportBackup,
                            onDismiss = onDismissDialog
                        )
                        is SettingsDialog.ImportBackup -> ImportBackupDialog(
                            dialog = dialog,
                            onConfirm = onSubmitImportBackup,
                            onDismiss = onDismissDialog
                        )
                        null -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsFeedbackBanner(
    feedback: SettingsFeedback,
    onDismiss: () -> Unit
) {
    val color = if (feedback.isError) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val text = when (feedback) {
        is SettingsFeedback.Resource -> stringResource(feedback.messageRes)
        is SettingsFeedback.ExportSuccess ->
            stringResource(R.string.settings_backup_export_ok, feedback.credentialCount)
        is SettingsFeedback.ImportSuccess ->
            stringResource(
                R.string.settings_backup_import_ok,
                feedback.importedCount,
                feedback.skippedCount
            )
    }

    RetroCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = color,
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RetroLogText(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = color,
                isLiveRegion = true,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.vault_status_dismiss_cd),
                    tint = color
                )
            }
        }
    }
}

@Composable
private fun BiometricsSettingsCard(
    content: SettingsContent,
    onBiometricToggle: (Boolean) -> Unit
) {
    val available = content.biometricAvailability == BiometricAvailability.AVAILABLE
    val supportingText = when (content.biometricAvailability) {
        BiometricAvailability.AVAILABLE -> if (content.biometricEnabled) {
            stringResource(R.string.settings_biometrics_enabled_hint)
        } else {
            stringResource(R.string.settings_biometrics_disabled_hint)
        }
        BiometricAvailability.NOT_ENROLLED -> stringResource(R.string.settings_biometrics_not_enrolled)
        BiometricAvailability.UNAVAILABLE -> stringResource(R.string.settings_biometrics_unavailable)
    }

    RetroCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.settings_biometrics_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            RetroToggleRow(
                label = stringResource(R.string.settings_biometrics_toggle),
                checked = available && content.biometricEnabled,
                enabled = available && !content.biometricBusy,
                supportingText = supportingText,
                onCheckedChange = onBiometricToggle
            )
        }
    }
}

@Composable
private fun MasterPasswordSettingsCard(
    onOpenChangeMasterPassword: () -> Unit
) {
    RetroCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.settings_master_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.settings_master_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            RetroButton(
                text = stringResource(R.string.settings_master_action),
                onClick = onOpenChangeMasterPassword,
                variant = RetroButtonVariant.SECONDARY,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun BackupSettingsCard(
    isBusy: Boolean,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit
) {
    RetroCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.settings_backup_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.settings_backup_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isBusy) {
                Text(
                    text = stringResource(R.string.settings_backup_processing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            RetroButton(
                text = stringResource(R.string.settings_backup_export_action),
                onClick = onExportClick,
                enabled = !isBusy,
                variant = RetroButtonVariant.PRIMARY,
                modifier = Modifier.fillMaxWidth()
            )
            RetroButton(
                text = stringResource(R.string.settings_backup_import_action),
                onClick = onImportClick,
                enabled = !isBusy,
                variant = RetroButtonVariant.SECONDARY,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AppearanceSettingsCard(
    scanlinesEnabled: Boolean,
    onScanlinesChange: (Boolean) -> Unit
) {
    RetroCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.settings_appearance_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            RetroToggleRow(
                label = stringResource(R.string.settings_scanlines_toggle),
                checked = scanlinesEnabled,
                supportingText = stringResource(R.string.settings_scanlines_hint),
                onCheckedChange = onScanlinesChange
            )
        }
    }
}

@Composable
private fun SensorSettings(
    content: SettingsContent,
    onTriggerChange: (AutoLockTrigger, Boolean) -> Unit
) {
    RetroCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.settings_sensors_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            for (trigger in AutoLockTrigger.entries) {
                val labelRes = when (trigger) {
                    AutoLockTrigger.SHAKE -> R.string.settings_shake
                    AutoLockTrigger.FACE_DOWN -> R.string.settings_face_down
                    AutoLockTrigger.POCKET -> R.string.settings_pocket
                }
                val available = trigger in content.availableTriggers
                RetroToggleRow(
                    label = stringResource(labelRes),
                    checked = available && trigger in content.settings.enabledTriggers,
                    enabled = available,
                    supportingText = if (available) null else stringResource(R.string.settings_sensor_unavailable),
                    onCheckedChange = { onTriggerChange(trigger, it) }
                )
            }
        }
    }
}

@Composable
private fun InactivitySettings(
    currentTimeout: InactivityTimeout,
    onInactivityTimeoutChange: (InactivityTimeout) -> Unit
) {
    RetroCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.settings_inactivity_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() }
        )
        Column(modifier = Modifier.selectableGroup()) {
            for (timeout in InactivityTimeout.entries) {
                val selected = timeout == currentTimeout
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { onInactivityTimeoutChange(timeout) }
                        ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = selected, onClick = null, modifier = Modifier.clearAndSetSemantics {})
                    val label = if (timeout.seconds < 60) {
                        stringResource(R.string.settings_timeout_seconds, timeout.seconds)
                    } else {
                        val minutes = timeout.seconds / 60
                        pluralStringResource(R.plurals.settings_timeout_minutes, minutes, minutes)
                    }
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun ChangeMasterPasswordDialog(
    dialog: SettingsDialog.ChangeMasterPassword,
    evaluateStrength: ((String) -> PasswordStrengthResult)?,
    onConfirm: (current: String, newPassword: String, confirm: String) -> Unit,
    onDismiss: () -> Unit
) {
    var currentPassword by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!dialog.isProcessing) onDismiss() },
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.primary,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(
                text = stringResource(R.string.settings_master_dialog_title),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RetroTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it },
                    label = stringResource(R.string.settings_master_current_label),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !dialog.isProcessing,
                    modifier = Modifier.fillMaxWidth()
                )
                RetroTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = stringResource(R.string.settings_master_new_label),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !dialog.isProcessing,
                    modifier = Modifier.fillMaxWidth()
                )
                if (newPassword.isNotEmpty() && evaluateStrength != null) {
                    PasswordStrengthIndicator(strengthResult = evaluateStrength(newPassword))
                }
                RetroTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = stringResource(R.string.settings_master_confirm_label),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !dialog.isProcessing,
                    modifier = Modifier.fillMaxWidth()
                )
                if (dialog.errorRes != null) {
                    Text(
                        text = stringResource(dialog.errorRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            RetroButton(
                text = stringResource(R.string.settings_master_confirm_action),
                onClick = { onConfirm(currentPassword, newPassword, confirmPassword) },
                enabled = !dialog.isProcessing,
                variant = RetroButtonVariant.PRIMARY
            )
        },
        dismissButton = {
            RetroButton(
                text = stringResource(R.string.detail_delete_dialog_cancel),
                onClick = onDismiss,
                enabled = !dialog.isProcessing,
                variant = RetroButtonVariant.SECONDARY
            )
        }
    )
}

@Composable
private fun ExportBackupDialog(
    dialog: SettingsDialog.ExportBackup,
    onConfirm: (password: String, confirm: String) -> Unit,
    onDismiss: () -> Unit
) {
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!dialog.isProcessing) onDismiss() },
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.primary,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(
                text = stringResource(R.string.settings_backup_export_dialog_title),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.settings_backup_export_dialog_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RetroTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = stringResource(R.string.settings_backup_password_label),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !dialog.isProcessing,
                    modifier = Modifier.fillMaxWidth()
                )
                RetroTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = stringResource(R.string.settings_backup_password_confirm_label),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !dialog.isProcessing,
                    modifier = Modifier.fillMaxWidth()
                )
                if (dialog.errorRes != null) {
                    Text(
                        text = stringResource(dialog.errorRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            RetroButton(
                text = stringResource(R.string.settings_backup_export_confirm_action),
                onClick = { onConfirm(password, confirmPassword) },
                enabled = !dialog.isProcessing,
                variant = RetroButtonVariant.PRIMARY
            )
        },
        dismissButton = {
            RetroButton(
                text = stringResource(R.string.detail_delete_dialog_cancel),
                onClick = onDismiss,
                enabled = !dialog.isProcessing,
                variant = RetroButtonVariant.SECONDARY
            )
        }
    )
}

@Composable
private fun ImportBackupDialog(
    dialog: SettingsDialog.ImportBackup,
    onConfirm: (password: String) -> Unit,
    onDismiss: () -> Unit
) {
    var password by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!dialog.isProcessing) onDismiss() },
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.primary,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(
                text = stringResource(R.string.settings_backup_import_dialog_title),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.settings_backup_import_dialog_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RetroTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = stringResource(R.string.settings_backup_password_label),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !dialog.isProcessing,
                    modifier = Modifier.fillMaxWidth()
                )
                if (dialog.errorRes != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(dialog.errorRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            RetroButton(
                text = stringResource(R.string.settings_backup_import_confirm_action),
                onClick = { onConfirm(password) },
                enabled = !dialog.isProcessing,
                variant = RetroButtonVariant.PRIMARY
            )
        },
        dismissButton = {
            RetroButton(
                text = stringResource(R.string.detail_delete_dialog_cancel),
                onClick = onDismiss,
                enabled = !dialog.isProcessing,
                variant = RetroButtonVariant.SECONDARY
            )
        }
    )
}

private class BackupFileTooLargeException : IOException("Archivo de copia demasiado grande")

package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.ui.components.RetroButton
import es.ulpgc.pamn.atalaya.ui.components.RetroButtonVariant
import es.ulpgc.pamn.atalaya.ui.components.RetroCard
import es.ulpgc.pamn.atalaya.ui.components.RetroLogText
import es.ulpgc.pamn.atalaya.ui.components.RetroTopBar
import es.ulpgc.pamn.atalaya.ui.state.UiState
import java.text.DateFormat
import java.util.Date

/** Pantalla de detalle de credencial conectada a [CredentialDetailViewModel]. */
@Composable
fun CredentialDetailScreen(
    onNavigateBack: () -> Unit,
    onEditCredential: (Long) -> Unit,
    onVaultLocked: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CredentialDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val passwordLabel = stringResource(R.string.vault_clipboard_label_password)
    val usernameLabel = stringResource(R.string.vault_clipboard_label_username)
    val urlLabel = stringResource(R.string.vault_clipboard_label_url)

    LifecycleResumeEffect(viewModel) {
        viewModel.loadCredential()
        onPauseOrDispose {}
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                CredentialDetailEvent.Deleted -> onNavigateBack()
                CredentialDetailEvent.NavigateToUnlock -> onVaultLocked()
            }
        }
    }

    CredentialDetailScreenContent(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onEditCredential = onEditCredential,
        onTogglePasswordVisibility = viewModel::onTogglePasswordVisibility,
        onCopyUsername = { viewModel.onCopyUsername(usernameLabel) },
        onCopyPassword = { viewModel.onCopyPassword(passwordLabel) },
        onCopyUrl = { viewModel.onCopyUrl(urlLabel) },
        onCheckPasswordBreach = viewModel::onCheckPasswordBreach,
        onDismissStatus = viewModel::onDismissStatus,
        onRequestDelete = viewModel::onRequestDelete,
        onDismissDelete = viewModel::onDismissDelete,
        onConfirmDelete = viewModel::onConfirmDelete,
        modifier = modifier
    )
}

/** Contenido desacoplado de [CredentialDetailScreen] para Compose Testing. */
@Composable
fun CredentialDetailScreenContent(
    uiState: UiState<CredentialDetailContent>,
    onNavigateBack: () -> Unit,
    onEditCredential: (Long) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onCopyUsername: () -> Unit,
    onCopyPassword: () -> Unit,
    onCopyUrl: () -> Unit,
    onDismissStatus: () -> Unit,
    onRequestDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onCheckPasswordBreach: () -> Unit = {}
) {
    val currentCredentialId = (uiState as? UiState.Success)?.data?.credential?.id

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            RetroTopBar(
                title = stringResource(R.string.detail_title),
                onNavigateBack = onNavigateBack,
                actions = {
                    if (currentCredentialId != null) {
                        IconButton(
                            onClick = { onEditCredential(currentCredentialId) },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.detail_action_edit_cd),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when (uiState) {
            UiState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    RetroCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.detail_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            is UiState.Error -> {
                val errorRes = if (uiState.message == CredentialDetailViewModel.ERROR_NOT_FOUND) {
                    R.string.detail_error_not_found
                } else {
                    R.string.detail_error_load
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    RetroCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = MaterialTheme.colorScheme.error
                    ) {
                        Text(
                            text = stringResource(errorRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            is UiState.Success -> {
                val content = uiState.data
                val credential = content.credential
                val formattedDate = remember(credential.updatedAtEpochMillis) {
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                        .format(Date(credential.updatedAtEpochMillis))
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (content.statusMessageRes != null) {
                        val color = if (content.isStatusError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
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
                                    text = stringResource(content.statusMessageRes),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = color,
                                    isLiveRegion = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissStatus,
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

                    RetroCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = credential.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${stringResource(R.string.detail_field_category)}: ${stringResource(credential.category.labelRes())}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    DetailFieldCard(
                        label = stringResource(R.string.detail_field_username),
                        value = credential.username,
                        trailingActions = {
                            IconButton(
                                onClick = onCopyUsername,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.detail_action_copy_username_cd),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    )

                    val hiddenPasswordCd = stringResource(R.string.detail_password_hidden_cd)
                    DetailFieldCard(
                        label = stringResource(R.string.detail_field_password),
                        value = if (content.isPasswordVisible) {
                            credential.password
                        } else {
                            stringResource(R.string.detail_password_masked)
                        },
                        valueContentDescription = if (content.isPasswordVisible) null else hiddenPasswordCd,
                        trailingActions = {
                            IconButton(
                                onClick = onTogglePasswordVisibility,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = if (content.isPasswordVisible) {
                                        Icons.Filled.VisibilityOff
                                    } else {
                                        Icons.Filled.Visibility
                                    },
                                    contentDescription = stringResource(
                                        if (content.isPasswordVisible) {
                                            R.string.auth_hide_password_cd
                                        } else {
                                            R.string.auth_show_password_cd
                                        }
                                    ),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = onCopyPassword,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.detail_action_copy_password_cd),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    )

                    if (credential.url.isNotBlank()) {
                        DetailFieldCard(
                            label = stringResource(R.string.detail_field_url),
                            value = credential.url,
                            trailingActions = {
                                IconButton(
                                    onClick = onCopyUrl,
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = stringResource(R.string.detail_action_copy_url_cd),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        )
                    }

                    if (credential.notes.isNotBlank()) {
                        DetailFieldCard(
                            label = stringResource(R.string.detail_field_notes),
                            value = credential.notes
                        )
                    }

                    Text(
                        text = "${stringResource(R.string.detail_field_updated)}: $formattedDate",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    HibpStatusCard(hibpState = content.hibpState)

                    RetroButton(
                        text = stringResource(R.string.detail_hibp_action),
                        onClick = onCheckPasswordBreach,
                        variant = RetroButtonVariant.SECONDARY,
                        enabled = !content.isDeleting && content.hibpState != HibpUiState.Checking,
                        modifier = Modifier.fillMaxWidth()
                    )

                    RetroButton(
                        text = stringResource(R.string.detail_action_edit),
                        onClick = { onEditCredential(credential.id) },
                        variant = RetroButtonVariant.SECONDARY,
                        enabled = !content.isDeleting,
                        modifier = Modifier.fillMaxWidth()
                    )

                    RetroButton(
                        text = stringResource(R.string.detail_action_delete),
                        onClick = onRequestDelete,
                        variant = RetroButtonVariant.DANGER,
                        enabled = !content.isDeleting,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (content.showDeleteConfirmation) {
                    DeleteCredentialDialog(
                        credentialTitle = credential.title,
                        onConfirm = onConfirmDelete,
                        onDismiss = onDismissDelete
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailFieldCard(
    label: String,
    value: String,
    valueContentDescription: String? = null,
    trailingActions: @Composable () -> Unit = {}
) {
    RetroCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = if (valueContentDescription != null) {
                        Modifier.semantics { contentDescription = valueContentDescription }
                    } else {
                        Modifier
                    }
                )
            }
            trailingActions()
        }
    }
}

@Composable
private fun DeleteCredentialDialog(
    credentialTitle: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.error,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(
                text = stringResource(R.string.detail_delete_dialog_title),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = stringResource(R.string.detail_delete_dialog_message, credentialTitle),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        },
        confirmButton = {
            RetroButton(
                text = stringResource(R.string.detail_delete_dialog_confirm),
                onClick = onConfirm,
                variant = RetroButtonVariant.DANGER
            )
        },
        dismissButton = {
            RetroButton(
                text = stringResource(R.string.detail_delete_dialog_cancel),
                onClick = onDismiss,
                variant = RetroButtonVariant.SECONDARY
            )
        }
    )
}

@Composable
private fun HibpStatusCard(hibpState: HibpUiState) {
    if (hibpState == HibpUiState.Idle) return

    val colorScheme = MaterialTheme.colorScheme
    val (text, color) = when (hibpState) {
        HibpUiState.Idle -> return
        HibpUiState.Checking ->
            stringResource(R.string.detail_hibp_checking) to colorScheme.secondary
        HibpUiState.Safe ->
            stringResource(R.string.detail_hibp_safe) to colorScheme.primary
        is HibpUiState.Compromised ->
            stringResource(R.string.detail_hibp_compromised, hibpState.occurrences) to colorScheme.error
        HibpUiState.NetworkUnavailable ->
            stringResource(R.string.detail_hibp_offline) to colorScheme.error
        HibpUiState.Error ->
            stringResource(R.string.detail_hibp_error) to colorScheme.error
    }

    RetroCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = color,
        contentPadding = 12.dp
    ) {
        RetroLogText(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            isLiveRegion = true
        )
    }
}

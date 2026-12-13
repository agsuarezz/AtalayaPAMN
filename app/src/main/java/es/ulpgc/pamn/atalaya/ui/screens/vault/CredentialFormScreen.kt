package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.ui.components.RetroButton
import es.ulpgc.pamn.atalaya.ui.components.RetroButtonVariant
import es.ulpgc.pamn.atalaya.ui.components.RetroCard
import es.ulpgc.pamn.atalaya.ui.components.RetroTextField
import es.ulpgc.pamn.atalaya.ui.components.RetroTopBar
import es.ulpgc.pamn.atalaya.ui.screens.auth.PasswordStrengthIndicator
import es.ulpgc.pamn.atalaya.ui.state.UiState

/** Pantalla de alta y edición de credenciales conectada a [CredentialFormViewModel]. */
@Composable
fun CredentialFormScreen(
    onNavigateBack: () -> Unit,
    onOpenGenerator: () -> Unit,
    onSaved: (Long) -> Unit,
    onVaultLocked: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CredentialFormViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is CredentialFormEvent.Saved -> onSaved(event.credentialId)
                CredentialFormEvent.NavigateToUnlock -> onVaultLocked()
            }
        }
    }

    CredentialFormScreenContent(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onOpenGenerator = onOpenGenerator,
        onTitleChange = viewModel::onTitleChange,
        onUsernameChange = viewModel::onUsernameChange,
        onPasswordChange = viewModel::onPasswordChange,
        onTogglePasswordVisibility = viewModel::onTogglePasswordVisibility,
        onUrlChange = viewModel::onUrlChange,
        onNotesChange = viewModel::onNotesChange,
        onCategorySelected = viewModel::onCategorySelected,
        onSave = viewModel::onSave,
        modifier = modifier
    )
}

/** Contenido desacoplado de [CredentialFormScreen] para previews y Compose Testing. */
@Composable
fun CredentialFormScreenContent(
    uiState: UiState<CredentialFormContent>,
    onNavigateBack: () -> Unit,
    onOpenGenerator: () -> Unit,
    onTitleChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onUrlChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onCategorySelected: (CredentialCategory) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isEditMode = (uiState as? UiState.Success)?.data?.isEditMode == true
    val screenTitle = stringResource(
        if (isEditMode) R.string.form_title_edit else R.string.form_title_create
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            RetroTopBar(
                title = screenTitle,
                onNavigateBack = onNavigateBack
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
                            text = stringResource(R.string.form_error_load),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            is UiState.Success -> {
                val form = uiState.data
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (form.generalErrorRes != null) {
                        RetroCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = MaterialTheme.colorScheme.error,
                            contentPadding = 12.dp
                        ) {
                            Text(
                                text = stringResource(form.generalErrorRes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    RetroTextField(
                        value = form.title,
                        onValueChange = onTitleChange,
                        label = stringResource(R.string.form_field_title_label),
                        placeholder = stringResource(R.string.form_field_title_placeholder),
                        errorMessage = form.titleErrorRes?.let { stringResource(it) },
                        enabled = !form.isSaving,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth()
                    )

                    RetroTextField(
                        value = form.username,
                        onValueChange = onUsernameChange,
                        label = stringResource(R.string.form_field_username_label),
                        placeholder = stringResource(R.string.form_field_username_placeholder),
                        errorMessage = form.usernameErrorRes?.let { stringResource(it) },
                        enabled = !form.isSaving,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    RetroTextField(
                        value = form.password,
                        onValueChange = onPasswordChange,
                        label = stringResource(R.string.form_field_password_label),
                        placeholder = stringResource(R.string.form_field_password_placeholder),
                        errorMessage = form.passwordErrorRes?.let { stringResource(it) },
                        enabled = !form.isSaving,
                        visualTransformation = if (form.isPasswordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Next
                        ),
                        trailingIcon = {
                            IconButton(
                                onClick = onTogglePasswordVisibility,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = if (form.isPasswordVisible) {
                                        Icons.Filled.VisibilityOff
                                    } else {
                                        Icons.Filled.Visibility
                                    },
                                    contentDescription = stringResource(
                                        if (form.isPasswordVisible) {
                                            R.string.auth_hide_password_cd
                                        } else {
                                            R.string.auth_show_password_cd
                                        }
                                    ),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (form.password.isNotEmpty()) {
                        PasswordStrengthIndicator(strengthResult = form.strengthResult)
                    }

                    RetroButton(
                        text = stringResource(R.string.form_action_open_generator),
                        onClick = onOpenGenerator,
                        variant = RetroButtonVariant.SECONDARY,
                        enabled = !form.isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.form_field_category_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(
                                items = CredentialCategory.entries,
                                key = { it.name }
                            ) { category ->
                                RetroFilterChip(
                                    label = stringResource(category.labelRes()),
                                    isSelected = form.category == category,
                                    onClick = { onCategorySelected(category) }
                                )
                            }
                        }
                    }

                    RetroTextField(
                        value = form.url,
                        onValueChange = onUrlChange,
                        label = stringResource(R.string.form_field_url_label),
                        placeholder = stringResource(R.string.form_field_url_placeholder),
                        enabled = !form.isSaving,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    RetroTextField(
                        value = form.notes,
                        onValueChange = onNotesChange,
                        label = stringResource(R.string.form_field_notes_label),
                        placeholder = stringResource(R.string.form_field_notes_placeholder),
                        enabled = !form.isSaving,
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (form.isSaving) {
                        Text(
                            text = stringResource(R.string.form_saving),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    RetroButton(
                        text = stringResource(
                            if (form.isEditMode) {
                                R.string.form_action_save_edit
                            } else {
                                R.string.form_action_save_create
                            }
                        ),
                        onClick = onSave,
                        enabled = !form.isSaving,
                        variant = RetroButtonVariant.PRIMARY,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

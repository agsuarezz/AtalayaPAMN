package es.ulpgc.pamn.atalaya.ui.screens.vault

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.domain.model.Credential
import es.ulpgc.pamn.atalaya.domain.model.CredentialCategory
import es.ulpgc.pamn.atalaya.ui.components.RetroButton
import es.ulpgc.pamn.atalaya.ui.components.RetroButtonVariant
import es.ulpgc.pamn.atalaya.ui.components.RetroCard
import es.ulpgc.pamn.atalaya.ui.components.RetroTextField
import es.ulpgc.pamn.atalaya.ui.components.RetroTopBar
import es.ulpgc.pamn.atalaya.ui.state.UiState

/** Pantalla principal de la bóveda conectada a [VaultListViewModel]. */
@Composable
fun VaultListScreen(
    onCreateCredential: () -> Unit,
    onOpenCredential: (Long) -> Unit,
    onOpenGenerator: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockVault: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VaultListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val passwordClipboardLabel = stringResource(R.string.vault_clipboard_label_password)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                VaultListEvent.NavigateToUnlock -> onLockVault()
            }
        }
    }

    VaultListScreenContent(
        uiState = uiState,
        onQueryChange = viewModel::onQueryChange,
        onCategorySelected = viewModel::onCategorySelected,
        onClearFilters = viewModel::onClearFilters,
        onCopyPassword = { credential ->
            viewModel.onCopyPassword(credential, passwordClipboardLabel)
        },
        onDismissStatusBanner = viewModel::onDismissStatusBanner,
        onCreateCredential = onCreateCredential,
        onOpenCredential = onOpenCredential,
        onOpenGenerator = onOpenGenerator,
        onOpenSettings = onOpenSettings,
        onLockVault = viewModel::onLockVault,
        modifier = modifier
    )
}

/** Contenido desacoplado de [VaultListScreen] para facilitar previews y Compose Testing. */
@Composable
fun VaultListScreenContent(
    uiState: UiState<VaultListContent>,
    onQueryChange: (String) -> Unit,
    onCategorySelected: (CredentialCategory?) -> Unit,
    onClearFilters: () -> Unit,
    onCopyPassword: (Credential) -> Unit,
    onDismissStatusBanner: () -> Unit,
    onCreateCredential: () -> Unit,
    onOpenCredential: (Long) -> Unit,
    onOpenGenerator: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            RetroTopBar(
                title = stringResource(R.string.vault_title),
                actions = {
                    IconButton(
                        onClick = onOpenGenerator,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Password,
                            contentDescription = stringResource(R.string.vault_action_generator_cd),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.vault_action_settings_cd),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onLockVault,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = stringResource(R.string.vault_action_lock_cd),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (uiState is UiState.Success) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    RetroButton(
                        text = stringResource(R.string.vault_action_new_credential),
                        onClick = onCreateCredential,
                        variant = RetroButtonVariant.PRIMARY,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(12.dp)
                    )
                }
            }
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
                            text = stringResource(R.string.vault_loading),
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
                            text = stringResource(R.string.vault_error_load),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    RetroButton(
                        text = stringResource(R.string.vault_action_lock),
                        onClick = onLockVault,
                        variant = RetroButtonVariant.WARNING,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            is UiState.Success -> {
                VaultListBody(
                    content = uiState.data,
                    onQueryChange = onQueryChange,
                    onCategorySelected = onCategorySelected,
                    onClearFilters = onClearFilters,
                    onCopyPassword = onCopyPassword,
                    onDismissStatusBanner = onDismissStatusBanner,
                    onOpenCredential = onOpenCredential,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun VaultListBody(
    content: VaultListContent,
    onQueryChange: (String) -> Unit,
    onCategorySelected: (CredentialCategory?) -> Unit,
    onClearFilters: () -> Unit,
    onCopyPassword: (Credential) -> Unit,
    onDismissStatusBanner: () -> Unit,
    onOpenCredential: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "search_bar") {
            RetroTextField(
                value = content.query,
                onValueChange = onQueryChange,
                label = stringResource(R.string.vault_search_label),
                placeholder = stringResource(R.string.vault_search_placeholder),
                trailingIcon = if (content.query.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.vault_search_clear_cd),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        item(key = "category_filters") {
            CategoryFilterRow(
                selectedCategory = content.selectedCategory,
                onCategorySelected = onCategorySelected
            )
        }

        if (content.statusBanner != null) {
            item(key = "status_banner") {
                val borderColor = if (content.statusBanner.isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
                val textColor = if (content.statusBanner.isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
                RetroCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = borderColor,
                    contentPadding = 12.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(content.statusBanner.messageRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissStatusBanner,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.vault_status_dismiss_cd),
                                tint = textColor
                            )
                        }
                    }
                }
            }
        }

        if (content.totalCount > 0) {
            item(key = "count_summary") {
                Text(
                    text = stringResource(
                        R.string.vault_count_summary,
                        content.credentials.size,
                        content.totalCount
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (content.totalCount == 0) {
            item(key = "empty_vault") {
                RetroCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.vault_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.vault_empty_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (content.credentials.isEmpty()) {
            item(key = "empty_search") {
                RetroCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = MaterialTheme.colorScheme.secondary
                ) {
                    Text(
                        text = stringResource(R.string.vault_no_results_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.vault_no_results_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    RetroButton(
                        text = stringResource(R.string.vault_action_clear_filters),
                        onClick = onClearFilters,
                        variant = RetroButtonVariant.SECONDARY,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            items(
                items = content.credentials,
                key = { credential -> credential.id }
            ) { credential ->
                CredentialListItemCard(
                    credential = credential,
                    onClick = { onOpenCredential(credential.id) },
                    onCopyPassword = { onCopyPassword(credential) }
                )
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    selectedCategory: CredentialCategory?,
    onCategorySelected: (CredentialCategory?) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "cat_all") {
            RetroFilterChip(
                label = stringResource(R.string.category_all),
                isSelected = selectedCategory == null,
                onClick = { onCategorySelected(null) }
            )
        }
        items(
            items = CredentialCategory.entries,
            key = { category -> category.name }
        ) { category ->
            RetroFilterChip(
                label = stringResource(category.labelRes()),
                isSelected = selectedCategory == category,
                onClick = { onCategorySelected(category) }
            )
        }
    }
}

@Composable
internal fun RetroFilterChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val containerColor = if (isSelected) colorScheme.primary else colorScheme.surface
    val contentColor = if (isSelected) colorScheme.onPrimary else colorScheme.primary
    val borderColor = if (isSelected) colorScheme.primary else colorScheme.outline
    val a11yDescription = if (isSelected) {
        stringResource(R.string.form_category_selected_cd, label)
    } else {
        stringResource(R.string.form_category_unselected_cd, label)
    }

    Surface(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics(mergeDescendants = true) {
                selected = isSelected
                contentDescription = a11yDescription
            }
            .clickable(role = Role.Tab, onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics {}
            )
        }
    }
}

@Composable
private fun CredentialListItemCard(
    credential: Credential,
    onClick: () -> Unit,
    onCopyPassword: () -> Unit
) {
    val categoryLabel = stringResource(credential.category.labelRes())
    val openCd = stringResource(R.string.vault_action_open_credential_cd, credential.title)
    val copyCd = stringResource(R.string.vault_action_copy_password_cd, credential.title)

    RetroCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = openCd,
                onClick = onClick
            ),
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = credential.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = credential.username,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "[ ${categoryLabel.uppercase()} ]",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.semantics {
                        contentDescription = categoryLabel
                    }
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onCopyPassword,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = copyCd,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

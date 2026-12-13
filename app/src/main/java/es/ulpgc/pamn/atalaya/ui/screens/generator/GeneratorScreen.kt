package es.ulpgc.pamn.atalaya.ui.screens.generator

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.domain.model.PasswordCharacterGroup
import es.ulpgc.pamn.atalaya.domain.model.PasswordGeneratorOptions
import es.ulpgc.pamn.atalaya.ui.components.RetroButton
import es.ulpgc.pamn.atalaya.ui.components.RetroButtonVariant
import es.ulpgc.pamn.atalaya.ui.components.RetroCard
import es.ulpgc.pamn.atalaya.ui.components.RetroTopBar
import es.ulpgc.pamn.atalaya.ui.screens.auth.PasswordStrengthIndicator
import es.ulpgc.pamn.atalaya.ui.state.UiState
import kotlin.math.roundToInt

/** Consola del generador accesible desde la bóveda y el formulario de credenciales. */
@Composable
fun GeneratorScreen(
    onNavigateBack: () -> Unit,
    onApplyPassword: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: GeneratorViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboardLabel = stringResource(R.string.vault_clipboard_label_password)

    GeneratorScreenContent(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onLengthChange = viewModel::onLengthChange,
        onGroupChange = viewModel::onGroupChange,
        onGenerate = viewModel::onGenerate,
        onCopy = { viewModel.onCopy(clipboardLabel) },
        onApplyPassword = onApplyPassword,
        modifier = modifier
    )
}

/** Contenido desacoplado de [GeneratorScreen] para Compose Testing. */
@Composable
fun GeneratorScreenContent(
    uiState: GeneratorUiState,
    onNavigateBack: () -> Unit,
    onLengthChange: (Int) -> Unit,
    onGroupChange: (PasswordCharacterGroup, Boolean) -> Unit,
    onGenerate: () -> Unit,
    onCopy: () -> Unit,
    onApplyPassword: ((String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val options = uiState.options
    val isGenerating = uiState.result == UiState.Loading
    val colorScheme = MaterialTheme.colorScheme
    val lengthLabel = stringResource(R.string.generator_length, options.length)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colorScheme.background,
        topBar = {
            RetroTopBar(
                title = stringResource(R.string.generator_title),
                onNavigateBack = onNavigateBack
            )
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
            RetroCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = lengthLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                    Slider(
                        value = options.length.toFloat(),
                        onValueChange = { onLengthChange(it.roundToInt()) },
                        valueRange = PasswordGeneratorOptions.MIN_LENGTH.toFloat()..
                            PasswordGeneratorOptions.MAX_LENGTH.toFloat(),
                        steps = PasswordGeneratorOptions.MAX_LENGTH - PasswordGeneratorOptions.MIN_LENGTH - 1,
                        enabled = !isGenerating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .semantics { contentDescription = lengthLabel }
                    )

                    for (group in PasswordCharacterGroup.entries) {
                        GeneratorGroupRow(
                            group = group,
                            checked = group in options.groups,
                            enabled = !isGenerating,
                            onCheckedChange = { checked -> onGroupChange(group, checked) }
                        )
                    }

                    if (options.groups.isEmpty()) {
                        Text(
                            text = stringResource(R.string.generator_select_group),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.error
                        )
                    }
                }
            }

            RetroButton(
                text = stringResource(R.string.generator_action_generate),
                enabled = !isGenerating && options.groups.isNotEmpty(),
                onClick = onGenerate,
                modifier = Modifier.fillMaxWidth()
            )

            when (val result = uiState.result) {
                null -> Unit
                UiState.Loading -> Text(
                    text = stringResource(R.string.generator_generating),
                    color = colorScheme.secondary
                )
                is UiState.Error -> Text(
                    text = stringResource(R.string.generator_error),
                    color = colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                is UiState.Success -> {
                    val generated = result.data
                    RetroCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = generated.password,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colorScheme.primary
                            )
                            PasswordStrengthIndicator(strengthResult = generated.strength)
                            Text(
                                text = stringResource(
                                    R.string.generator_entropy,
                                    generated.strength.estimatedEntropyBits.toInt()
                                ),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    RetroButton(
                        text = stringResource(R.string.generator_action_copy),
                        onClick = onCopy,
                        variant = RetroButtonVariant.SECONDARY,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (onApplyPassword != null) {
                        RetroButton(
                            text = stringResource(R.string.generator_action_apply),
                            onClick = { onApplyPassword(generated.password) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (uiState.isCopied) {
                        Text(
                            text = stringResource(R.string.generator_copied),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.primary,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneratorGroupRow(
    group: PasswordCharacterGroup,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val labelRes = when (group) {
        PasswordCharacterGroup.UPPERCASE -> R.string.generator_group_uppercase
        PasswordCharacterGroup.LOWERCASE -> R.string.generator_group_lowercase
        PasswordCharacterGroup.DIGITS -> R.string.generator_group_digits
        PasswordCharacterGroup.SYMBOLS -> R.string.generator_group_symbols
    }
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .border(
                width = 1.dp,
                color = if (checked) colorScheme.primary else colorScheme.outline,
                shape = MaterialTheme.shapes.small
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = colorScheme.primary,
                uncheckedColor = colorScheme.outline,
                checkmarkColor = colorScheme.onPrimary
            ),
            modifier = Modifier.clearAndSetSemantics {}
        )
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

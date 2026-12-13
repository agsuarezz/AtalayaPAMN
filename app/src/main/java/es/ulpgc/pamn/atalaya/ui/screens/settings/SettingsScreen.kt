package es.ulpgc.pamn.atalaya.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.ulpgc.pamn.atalaya.R
import es.ulpgc.pamn.atalaya.domain.model.AutoLockTrigger
import es.ulpgc.pamn.atalaya.domain.model.InactivityTimeout
import es.ulpgc.pamn.atalaya.ui.components.RetroCard
import es.ulpgc.pamn.atalaya.ui.components.RetroToggleRow
import es.ulpgc.pamn.atalaya.ui.components.RetroTopBar
import es.ulpgc.pamn.atalaya.ui.state.UiState

@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreenContent(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onTriggerChange = viewModel::onTriggerChange,
        onInactivityTimeoutChange = viewModel::onInactivityTimeoutChange,
        modifier = modifier
    )
}

@Composable
fun SettingsScreenContent(
    uiState: UiState<SettingsContent>,
    onNavigateBack: () -> Unit,
    onTriggerChange: (AutoLockTrigger, Boolean) -> Unit,
    onInactivityTimeoutChange: (InactivityTimeout) -> Unit,
    modifier: Modifier = Modifier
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
                    if (uiState.data.saveFailed) {
                        Text(
                            text = stringResource(R.string.settings_save_error),
                            color = colors.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                    SensorSettings(uiState.data, onTriggerChange)
                    InactivitySettings(uiState.data.settings.inactivityTimeout, onInactivityTimeoutChange)
                }
            }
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

package com.example.detectorulcreeps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SettingsScreen(
    database: ReportDatabase,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val settings = remember { AppSettings(context) }
    var vibration by remember { mutableStateOf(settings.vibrationEnabled) }
    var threshold by remember { mutableFloatStateOf(settings.threshold) }
    var collectDataset by remember { mutableStateOf(settings.collectDataset) }
    val modelAvailable = remember { LensClassifier.isAvailable(context) }
    val collector = remember { DatasetCollector(context) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var cleared by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.start_settings), style = MaterialTheme.typography.titleLarge)

        Column(modifier = Modifier.fillMaxWidth().padding(top = 24.dp).selectableGroup()) {
            Text(stringResource(R.string.settings_appearance), style = MaterialTheme.typography.titleMedium)
            ThemeMode.entries.forEach { mode ->
                OptionRow(
                    selected = mode == themeMode,
                    onSelect = { onThemeModeChange(mode) },
                    title = stringResource(mode.labelRes),
                    description = stringResource(mode.descriptionRes),
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth().padding(top = 24.dp).selectableGroup()) {
            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
            AppLanguage.entries.forEach { option ->
                OptionRow(
                    selected = option == language,
                    onSelect = { if (option != language) onLanguageChange(option) },
                    // Numele limbilor rămân în limba lor; doar „Automat” se traduce.
                    title = option.nativeName ?: stringResource(R.string.language_system),
                    description = if (option == AppLanguage.SYSTEM) stringResource(R.string.language_system_desc) else null,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_vibration_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.settings_vibration_desc), style = MaterialTheme.typography.bodyMedium)
            }
            Switch(
                checked = vibration,
                onCheckedChange = {
                    vibration = it
                    settings.vibrationEnabled = it
                },
            )
        }

        Column(modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) {
            Text(
                stringResource(R.string.settings_threshold_title, String.format(Locale.US, "%.2f", threshold)),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.settings_threshold_desc),
                style = MaterialTheme.typography.bodyMedium,
            )
            Slider(
                value = threshold,
                onValueChange = { threshold = it },
                onValueChangeFinished = { settings.threshold = threshold },
                valueRange = MIN_THRESHOLD..MAX_THRESHOLD,
            )
            TextButton(onClick = {
                threshold = DEFAULT_THRESHOLD
                settings.threshold = DEFAULT_THRESHOLD
            }) { Text(stringResource(R.string.settings_threshold_reset)) }
        }

        // Rețeaua neuronală: dacă există un model și colectarea de date pentru antrenare.
        Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Text(stringResource(R.string.nn_section_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(if (modelAvailable) R.string.nn_model_active else R.string.nn_model_missing),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.nn_collect_title), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.nn_collect_desc), style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = collectDataset,
                    onCheckedChange = {
                        collectDataset = it
                        settings.collectDataset = it
                    },
                )
            }
            if (collectDataset) {
                Text(
                    stringResource(
                        R.string.nn_collect_location, collector.root.absolutePath,
                        collector.count(DatasetCollector.LENS), collector.count(DatasetCollector.OTHER),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Text(stringResource(R.string.settings_history_title), style = MaterialTheme.typography.titleMedium)
            Button(onClick = { confirmClear = true }, modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(R.string.settings_clear_history))
            }
            if (cleared) Text(stringResource(R.string.settings_cleared), modifier = Modifier.padding(top = 8.dp))
        }

        Button(onClick = onBack, modifier = Modifier.padding(top = 32.dp)) { Text(stringResource(R.string.common_back)) }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.settings_clear_title)) },
            text = { Text(stringResource(R.string.settings_clear_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    scope.launch {
                        database.deleteAll()
                        cleared = true
                    }
                }) { Text(stringResource(R.string.settings_clear_confirm)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

/** Un rând dintr-un grup de opțiuni: se selectează apăsând oriunde pe rând; butonul radio doar arată starea. */
@Composable
private fun OptionRow(selected: Boolean, onSelect: () -> Unit, title: String, description: String?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (description != null) Text(description, style = MaterialTheme.typography.bodySmall)
        }
    }
}

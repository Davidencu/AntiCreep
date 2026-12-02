package com.example.detectorulcreeps

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/**
 * Triajul de rețea: pornește singur, arată progresul și lista dispozitivelor găsite.
 * [onResult] primește rezultatul complet, sau unul incomplet dacă utilizatorul sare peste triaj.
 */
@Composable
fun NetworkTriageScreen(onResult: (NetworkTriageResult) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var permissionResolved by remember { mutableStateOf(hasLocalNetworkPermission(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissionResolved = true
    }
    LaunchedEffect(Unit) {
        if (!permissionResolved) launcher.launch(LOCAL_NETWORK_PERMISSION)
    }

    var attempt by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<TriageState?>(null) }
    LaunchedEffect(permissionResolved, attempt) {
        if (!permissionResolved) return@LaunchedEffect
        state = null
        NetworkScanner(context).scan().collect { state = it }
    }

    val current = state
    val finished = current as? TriageState.Finished
    val running = current as? TriageState.Running
    val devices = finished?.result?.devices ?: running?.devices.orEmpty()

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.triage_title), style = MaterialTheme.typography.titleLarge)

        when {
            finished != null -> TriageSummary(finished.result)
            running != null -> {
                Text(running.phase, modifier = Modifier.padding(top = 16.dp))
                LinearProgressIndicator(progress = { running.progress }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            else -> Text(stringResource(R.string.triage_waiting_permission), modifier = Modifier.padding(top = 16.dp))
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (devices.isEmpty() && current != null) {
                item { Text(stringResource(R.string.triage_none_yet), style = MaterialTheme.typography.bodyMedium) }
            }
            items(devices, key = { it.address }) { DeviceRow(it) }
        }

        Text(
            stringResource(R.string.triage_footnote),
            style = MaterialTheme.typography.bodySmall,
        )
        Row(modifier = Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onBack) { Text(stringResource(R.string.common_back)) }
            Button(onClick = {
                if (!hasLocalNetworkPermission(context)) {
                    permissionResolved = false
                    launcher.launch(LOCAL_NETWORK_PERMISSION)
                } else {
                    attempt++
                }
            }) { Text(stringResource(R.string.triage_retry)) }
        }
        val stoppedReason = stringResource(R.string.triage_stopped_reason)
        Button(
            onClick = {
                onResult(
                    finished?.result
                        ?: NetworkTriageResult(devices, stoppedReason)
                )
            },
            modifier = Modifier.padding(top = 8.dp),
        ) { Text(stringResource(if (finished != null) R.string.triage_continue else R.string.triage_skip)) }
    }
}

@Composable
private fun TriageSummary(result: NetworkTriageResult) {
    val text = when {
        result.hint -> stringResource(R.string.triage_summary_hint, result.suspects.size)
        result.complete -> stringResource(R.string.triage_summary_none)
        else -> stringResource(R.string.triage_summary_incomplete, result.incompleteReason.orEmpty())
    }
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
    if (result.complete && result.devices.size == 1 && result.devices[0].isGateway) {
        Text(
            stringResource(R.string.triage_gateway_only),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun DeviceRow(device: NetworkDevice) {
    val colors = if (device.suspect) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    } else {
        CardDefaults.cardColors()
    }
    Card(colors = colors, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                when {
                    device.suspect -> stringResource(R.string.triage_row_suspect, device.address)
                    device.isGateway -> stringResource(R.string.triage_row_router, device.address)
                    device.possible -> stringResource(R.string.triage_row_web_port, device.address)
                    else -> device.address
                },
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                if (device.openPorts.isEmpty()) stringResource(R.string.triage_ports_none)
                else stringResource(R.string.triage_ports_open, device.openPorts.joinToString(", ")),
                style = MaterialTheme.typography.bodySmall,
            )
            device.webInfo?.let { Text(stringResource(R.string.triage_web_server, it), style = MaterialTheme.typography.bodySmall) }
            if (device.possible) {
                Text(
                    stringResource(R.string.triage_possible_note),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            device.services.forEach {
                val label = when (it.type) {
                    SSDP_SERVICE_TYPE -> "UPnP"
                    ONVIF_SERVICE_TYPE -> "ONVIF"
                    else -> stringResource(R.string.triage_service_mdns)
                }
                Text("$label: ${it.name} (${it.type})", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

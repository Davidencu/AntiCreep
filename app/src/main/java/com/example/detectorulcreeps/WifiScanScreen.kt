package com.example.detectorulcreeps

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

private sealed interface WifiScanUi {
    data object Idle : WifiScanUi
    data object Scanning : WifiScanUi
    data class Done(val outcome: WifiScanOutcome) : WifiScanUi
}

/** F4: rețelele Wi-Fi din jur, cu puterea semnalului; cele cu nume de cameră apar primele. */
@Composable
fun WifiScanScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scanner = remember { WifiNetworkScanner(context) }
    var ui by remember { mutableStateOf<WifiScanUi>(WifiScanUi.Idle) }
    var run by remember { mutableIntStateOf(0) }
    var denied by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) run++
    }
    LaunchedEffect(Unit) {
        if (hasWifiScanPermission(context)) run++ else launcher.launch(wifiScanPermission())
    }
    LaunchedEffect(run) {
        if (run == 0) return@LaunchedEffect
        ui = WifiScanUi.Scanning
        ui = WifiScanUi.Done(scanner.scan())
    }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.start_wifi), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(R.string.wifi_intro),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp)) {
            when (val current = ui) {
                WifiScanUi.Idle -> Text(
                    stringResource(if (denied) R.string.wifi_no_permission else R.string.wifi_requesting),
                    modifier = Modifier.align(Alignment.Center),
                )
                WifiScanUi.Scanning -> Column(modifier = Modifier.align(Alignment.Center)) {
                    Text(stringResource(R.string.wifi_scanning))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
                is WifiScanUi.Done -> when (val outcome = current.outcome) {
                    WifiScanOutcome.NoPermission -> Text(
                        stringResource(R.string.wifi_no_permission),
                        modifier = Modifier.align(Alignment.Center),
                    )
                    WifiScanOutcome.WifiOff -> Text(
                        stringResource(R.string.wifi_off),
                        modifier = Modifier.align(Alignment.Center),
                    )
                    is WifiScanOutcome.Found -> NetworkList(outcome)
                }
            }
        }

        Row(modifier = Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onBack) { Text(stringResource(R.string.common_back)) }
            Button(onClick = { run++ }, enabled = ui != WifiScanUi.Scanning) { Text(stringResource(R.string.wifi_rescan)) }
        }
    }
}

@Composable
private fun NetworkList(found: WifiScanOutcome.Found) {
    val cameras = found.networks.count { it.kind == SsidKind.CAMERA }
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            when {
                found.networks.isEmpty() -> stringResource(R.string.wifi_none_found)
                cameras > 0 -> stringResource(R.string.wifi_cameras_found, cameras)
                else -> stringResource(R.string.wifi_no_cameras)
            },
            style = MaterialTheme.typography.titleSmall,
        )
        if (!found.fresh) {
            Text(
                stringResource(R.string.wifi_stale),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        LazyColumn(modifier = Modifier.weight(1f).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(found.networks, key = { it.ssid }) { NetworkRow(it) }
        }
    }
}

@Composable
private fun NetworkRow(network: WifiNetworkInfo) {
    val colors = when (network.kind) {
        SsidKind.CAMERA -> CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        else -> CardDefaults.cardColors()
    }
    Card(colors = colors, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                when (network.kind) {
                    SsidKind.CAMERA -> stringResource(R.string.wifi_row_camera, network.ssid)
                    SsidKind.WIFI_DIRECT -> "${network.ssid}  ·  Wi-Fi Direct"
                    SsidKind.NORMAL -> network.ssid
                },
                style = MaterialTheme.typography.titleSmall,
            )
            val signalText = stringResource(
                when (signalLevel(network.rssi)) {
                    SignalLevel.VERY_STRONG -> R.string.wifi_signal_very_strong
                    SignalLevel.STRONG -> R.string.wifi_signal_strong
                    SignalLevel.MEDIUM -> R.string.wifi_signal_medium
                    SignalLevel.WEAK -> R.string.wifi_signal_weak
                }
            )
            Text(
                stringResource(R.string.wifi_signal, signalText, network.rssi),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 2.dp),
            )
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(signalPercent(network.rssi) / 100f)
                        .height(6.dp)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
            if (network.kind == SsidKind.WIFI_DIRECT) {
                Text(
                    stringResource(R.string.wifi_direct_note),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

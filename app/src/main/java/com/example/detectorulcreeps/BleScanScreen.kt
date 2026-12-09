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

private sealed interface BleScanUi {
    data object Idle : BleScanUi
    data object Scanning : BleScanUi
    data class Done(val outcome: BleScanOutcome) : BleScanUi
}

/** F14: dispozitivele Bluetooth Low Energy din jur, cu puterea semnalului; cele cu nume de cameră apar primele. */
@Composable
fun BleScanScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scanner = remember { BleScanner(context) }
    var ui by remember { mutableStateOf<BleScanUi>(BleScanUi.Idle) }
    var run by remember { mutableIntStateOf(0) }
    var denied by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) run++
    }
    LaunchedEffect(Unit) {
        if (hasBleScanPermission(context)) run++ else launcher.launch(bleScanPermission())
    }
    LaunchedEffect(run) {
        if (run == 0) return@LaunchedEffect
        ui = BleScanUi.Scanning
        ui = BleScanUi.Done(scanner.scan())
    }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.start_ble), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(R.string.ble_intro),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp)) {
            when (val current = ui) {
                BleScanUi.Idle -> Text(
                    stringResource(if (denied) R.string.ble_no_permission else R.string.wifi_requesting),
                    modifier = Modifier.align(Alignment.Center),
                )
                BleScanUi.Scanning -> Column(modifier = Modifier.align(Alignment.Center)) {
                    Text(stringResource(R.string.ble_scanning))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
                is BleScanUi.Done -> {
                    val message = when (val outcome = current.outcome) {
                        BleScanOutcome.NoPermission -> stringResource(R.string.ble_no_permission)
                        BleScanOutcome.BluetoothOff -> stringResource(R.string.ble_off)
                        BleScanOutcome.NoBluetooth -> stringResource(R.string.ble_unsupported)
                        is BleScanOutcome.Failed -> stringResource(R.string.ble_failed, outcome.errorCode)
                        is BleScanOutcome.Found -> null
                    }
                    val found = current.outcome as? BleScanOutcome.Found
                    if (found != null) DeviceList(found.devices) else Text(message.orEmpty(), modifier = Modifier.align(Alignment.Center))
                }
            }
        }

        Row(modifier = Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onBack) { Text(stringResource(R.string.common_back)) }
            Button(onClick = { run++ }, enabled = ui != BleScanUi.Scanning) { Text(stringResource(R.string.wifi_rescan)) }
        }
    }
}

@Composable
private fun DeviceList(devices: List<BleDeviceInfo>) {
    val cameras = devices.count { it.kind == BleKind.CAMERA }
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            when {
                devices.isEmpty() -> stringResource(R.string.ble_none_found)
                cameras > 0 -> stringResource(R.string.ble_cameras_found, cameras)
                else -> stringResource(R.string.ble_no_cameras, devices.size)
            },
            style = MaterialTheme.typography.titleSmall,
        )
        LazyColumn(modifier = Modifier.weight(1f).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(devices, key = { it.address }) { DeviceRow(it) }
        }
    }
}

@Composable
private fun DeviceRow(device: BleDeviceInfo) {
    val colors = when (device.kind) {
        BleKind.CAMERA -> CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        else -> CardDefaults.cardColors()
    }
    val name = device.name ?: stringResource(R.string.ble_unnamed)
    Card(colors = colors, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                if (device.kind == BleKind.CAMERA) stringResource(R.string.ble_row_camera, name) else name,
                style = MaterialTheme.typography.titleSmall,
            )
            val signalText = stringResource(
                when (signalLevel(device.rssi)) {
                    SignalLevel.VERY_STRONG -> R.string.wifi_signal_very_strong
                    SignalLevel.STRONG -> R.string.wifi_signal_strong
                    SignalLevel.MEDIUM -> R.string.wifi_signal_medium
                    SignalLevel.WEAK -> R.string.wifi_signal_weak
                }
            )
            Text(
                stringResource(R.string.wifi_signal, signalText, device.rssi) + "  ·  " + device.address,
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
                        .fillMaxWidth(signalPercent(device.rssi) / 100f)
                        .height(6.dp)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

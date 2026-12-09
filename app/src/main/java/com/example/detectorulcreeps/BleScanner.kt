package com.example.detectorulcreeps

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** Permisiunea pentru scanarea Bluetooth: de la Android 12, „dispozitive din apropiere”; înainte, locația. */
fun bleScanPermission(): String =
    if (Build.VERSION.SDK_INT >= 31) Manifest.permission.BLUETOOTH_SCAN else Manifest.permission.ACCESS_FINE_LOCATION

fun hasBleScanPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, bleScanPermission()) == PackageManager.PERMISSION_GRANTED

sealed interface BleScanOutcome {
    data class Found(val devices: List<BleDeviceInfo>) : BleScanOutcome
    data object NoBluetooth : BleScanOutcome
    data object BluetoothOff : BleScanOutcome
    data object NoPermission : BleScanOutcome
    data class Failed(val errorCode: Int) : BleScanOutcome
}

/**
 * Scanează dispozitivele Bluetooth Low Energy din jur (F14) timp de [SCAN_MS], cu numele și puterea semnalului.
 * Numele vine din anunțul dispozitivului (scan record), deci nu cere permisiunea de conectare.
 */
class BleScanner(context: Context) {
    private val appContext = context.applicationContext
    private val adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    @SuppressLint("MissingPermission")
    suspend fun scan(durationMs: Long = SCAN_MS): BleScanOutcome {
        val bt = adapter ?: return BleScanOutcome.NoBluetooth
        if (!appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) return BleScanOutcome.NoBluetooth
        if (!hasBleScanPermission(appContext)) return BleScanOutcome.NoPermission
        if (!bt.isEnabled) return BleScanOutcome.BluetoothOff
        val scanner = bt.bluetoothLeScanner ?: return BleScanOutcome.BluetoothOff

        val seen = ConcurrentHashMap<String, BleDeviceInfo>()
        var error: Int? = null
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) = add(result)
            override fun onBatchScanResults(results: MutableList<ScanResult>) = results.forEach(::add)
            override fun onScanFailed(errorCode: Int) {
                error = errorCode
            }

            private fun add(result: ScanResult) {
                val address = result.device?.address ?: return
                val info = BleDeviceInfo(address, result.scanRecord?.deviceName, result.rssi)
                // Se păstrează semnalul cel mai puternic și numele, dacă a apărut măcar o dată.
                seen.merge(address, info) { old, new ->
                    BleDeviceInfo(address, new.name ?: old.name, maxOf(old.rssi, new.rssi))
                }
            }
        }
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            scanner.startScan(null, settings, callback)
            delay(durationMs)
        } catch (e: SecurityException) {
            return BleScanOutcome.NoPermission
        } finally {
            withContext(NonCancellable) { runCatching { scanner.stopScan(callback) } }
        }
        error?.let { if (seen.isEmpty()) return BleScanOutcome.Failed(it) }
        return BleScanOutcome.Found(prepareBleDevices(seen.values.toList()))
    }

    private companion object {
        const val SCAN_MS = 8_000L
    }
}

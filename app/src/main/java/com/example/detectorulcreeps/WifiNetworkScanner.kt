package com.example.detectorulcreeps

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Permisiunea de care are nevoie scanarea de rețele Wi-Fi: de la Android 13, „dispozitive Wi-Fi din apropiere”, înainte, locația. */
fun wifiScanPermission(): String =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.NEARBY_WIFI_DEVICES else Manifest.permission.ACCESS_FINE_LOCATION

fun hasWifiScanPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, wifiScanPermission()) == PackageManager.PERMISSION_GRANTED

sealed interface WifiScanOutcome {
    /** [fresh] este false când sistemul a refuzat o scanare nouă (limită de scanări) și s-au folosit ultimele rezultate. */
    data class Found(val networks: List<WifiNetworkInfo>, val fresh: Boolean) : WifiScanOutcome

    data object WifiOff : WifiScanOutcome

    data object NoPermission : WifiScanOutcome
}

/**
 * Scanează rețelele Wi-Fi din jur (F4), ca să se găsească punctele de acces ale camerelor, cu puterea semnalului.
 * Android limitează scanările pornite de aplicații (în prim-plan, cel mult 4 la fiecare 2 minute), deci
 * la o limită se folosesc ultimele rezultate, iar ecranul spune că nu sunt proaspete.
 */
class WifiNetworkScanner(context: Context) {
    private val appContext = context.applicationContext
    private val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    suspend fun scan(timeoutMs: Long = SCAN_TIMEOUT_MS): WifiScanOutcome {
        if (!hasWifiScanPermission(appContext)) return WifiScanOutcome.NoPermission
        if (!wifi.isWifiEnabled) return WifiScanOutcome.WifiOff

        val finished = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<Boolean> { cont ->
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        runCatching { appContext.unregisterReceiver(this) }
                        if (cont.isActive) cont.resume(intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, true))
                    }
                }
                ContextCompat.registerReceiver(
                    appContext, receiver, IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED,
                )
                // La timeout sau la anulare, receptorul se scoate aici; altfel s-a scos deja la răspuns.
                cont.invokeOnCancellation { runCatching { appContext.unregisterReceiver(receiver) } }
                // startScan() întoarce false când scanarea este refuzată (limită de scanări); atunci rămân ultimele rezultate.
                if (!runCatching { wifi.startScan() }.getOrDefault(false)) {
                    runCatching { appContext.unregisterReceiver(receiver) }
                    if (cont.isActive) cont.resume(false)
                }
            }
        }

        val results = try {
            wifi.scanResults
        } catch (e: SecurityException) {
            return WifiScanOutcome.NoPermission
        }
        val networks = prepareNetworks(results.map { WifiNetworkInfo(it.SSID.orEmpty(), it.level) })
        return WifiScanOutcome.Found(networks, fresh = finished == true)
    }

    private companion object {
        const val SCAN_TIMEOUT_MS = 10_000L
    }
}

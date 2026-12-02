package com.example.detectorulcreeps

/** Ce fel de rețea Wi-Fi este, după nume (SSID). */
enum class SsidKind {
    /** Nume de cameră (de exemplu „IPC-1234”, „YI-…”, „Camera-001”): multe camere ieftine își fac propriul punct de acces. */
    CAMERA,

    /** „DIRECT-…”: Wi-Fi Direct. Îl au imprimantele, televizoarele și telefoanele, dar și unele camere; nu este un semn sigur. */
    WIFI_DIRECT,

    NORMAL,
}

/** Prefixe de nume ale punctelor de acces ale camerelor; după prefix trebuie să urmeze un separator, o cifră sau sfârșitul numelui. */
private val CAMERA_SSID = Regex(
    """^(ipc|ipcam|yi|yicam|cam|camera|wificam|hdwificam|spycam|esp32[-_]?cam|cctv|nvr)([-_ ]|\d|$)""",
    RegexOption.IGNORE_CASE,
)

fun classifySsid(ssid: String): SsidKind {
    val name = ssid.trim()
    return when {
        CAMERA_SSID.containsMatchIn(name) || looksLikeCamera(name) -> SsidKind.CAMERA
        name.startsWith("DIRECT-", ignoreCase = true) -> SsidKind.WIFI_DIRECT
        else -> SsidKind.NORMAL
    }
}

/** O rețea Wi-Fi găsită la scanare; [rssi] este puterea semnalului în dBm (mai aproape de 0 înseamnă mai puternic). */
data class WifiNetworkInfo(val ssid: String, val rssi: Int) {
    val kind: SsidKind get() = classifySsid(ssid)
}

/** Puterea semnalului în patru trepte; textul fiecărei trepte este în resurse (`wifi_signal_*`). */
enum class SignalLevel { VERY_STRONG, STRONG, MEDIUM, WEAK }

/** Treapta semnalului; pragurile sunt orientative, pentru că depind de telefon și de pereți. */
fun signalLevel(rssi: Int): SignalLevel = when {
    rssi >= -50 -> SignalLevel.VERY_STRONG
    rssi >= -60 -> SignalLevel.STRONG
    rssi >= -70 -> SignalLevel.MEDIUM
    else -> SignalLevel.WEAK
}

/** Procentul pentru bara de semnal, între 0 (−100 dBm sau mai slab) și 100 (−40 dBm sau mai puternic). */
fun signalPercent(rssi: Int): Int = ((rssi + 100) * 100 / 60).coerceIn(0, 100)

/**
 * Pregătește lista pentru afișare: ignoră numele goale (rețele ascunse), păstrează pentru fiecare nume cel mai puternic semnal
 * (aceeași rețea apare pe mai multe benzi sau puncte de acces), apoi pune întâi rețelele de cameră, apoi Wi-Fi Direct,
 * fiecare grup cu cel mai puternic semnal primul.
 */
fun prepareNetworks(raw: List<WifiNetworkInfo>): List<WifiNetworkInfo> =
    raw.filter { it.ssid.isNotBlank() }
        .groupBy { it.ssid.trim() }
        .map { (ssid, group) -> WifiNetworkInfo(ssid, group.maxOf { it.rssi }) }
        .sortedWith(compareBy<WifiNetworkInfo> { it.kind.ordinal }.thenByDescending { it.rssi })

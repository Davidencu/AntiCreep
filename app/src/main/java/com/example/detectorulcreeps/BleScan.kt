package com.example.detectorulcreeps

/** Ce fel de dispozitiv Bluetooth Low Energy este, după numele pe care îl anunță. */
enum class BleKind {
    /** Nume de cameră (de exemplu „IPC-…”, „Camera”, „SpyCam”): unele camere se configurează prin Bluetooth. */
    CAMERA,

    /** Are un nume obișnuit (căști, brățări, televizoare...). */
    NAMED,

    /** Nu își anunță numele: multe dispozitive fac asta, deci nu este un semn de cameră. */
    UNNAMED,
}

/** Prefixe de nume ale camerelor; după prefix trebuie să urmeze un separator, o cifră sau sfârșitul numelui. */
private val CAMERA_BLE_NAME = Regex(
    """^(ipc|ipcam|cam|camera|wificam|spycam|minicam|hiddencam|cctv|nvr|dvr|esp32[-_]?cam)([-_ ]|\d|$)""",
    RegexOption.IGNORE_CASE,
)

fun classifyBleName(name: String?): BleKind {
    val trimmed = name?.trim().orEmpty()
    return when {
        trimmed.isEmpty() -> BleKind.UNNAMED
        CAMERA_BLE_NAME.containsMatchIn(trimmed) || looksLikeCamera(trimmed) -> BleKind.CAMERA
        else -> BleKind.NAMED
    }
}

/** Un dispozitiv BLE găsit la scanare; [rssi] este puterea semnalului în dBm (mai aproape de 0 înseamnă mai aproape). */
data class BleDeviceInfo(val address: String, val name: String?, val rssi: Int) {
    val kind: BleKind get() = classifyBleName(name)
}

/**
 * Pregătește lista pentru afișare: un dispozitiv apare de multe ori în timpul scanării, deci se păstrează câte unul pe adresă,
 * cu cel mai puternic semnal și cu numele, dacă l-a anunțat măcar o dată. Apoi: întâi cele cu nume de cameră,
 * apoi cele cu nume, apoi cele fără nume, fiecare grup cu cel mai puternic semnal primul.
 */
fun prepareBleDevices(raw: List<BleDeviceInfo>): List<BleDeviceInfo> =
    raw.groupBy { it.address }
        .map { (address, seen) ->
            BleDeviceInfo(
                address = address,
                name = seen.firstNotNullOfOrNull { it.name?.trim()?.ifEmpty { null } },
                rssi = seen.maxOf { it.rssi },
            )
        }
        .sortedWith(compareBy<BleDeviceInfo> { it.kind.ordinal }.thenByDescending { it.rssi })

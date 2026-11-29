package com.example.detectorulcreeps

/**
 * Semne că un dispozitiv din rețea este o cameră, citite din răspunsul lui web sau din numele unui serviciu mDNS.
 * Un port web deschis nu este un semn de cameră: și routerele, imprimantele și televizoarele îl au.
 */
private val CAMERA_WORDS = Regex(
    """\b(ip[ -]?cam(era)?|web ?cam|camera|cctv|netcam|nvr|dvr|onvif|networkvideotransmitter|hikvision|dahua|""" +
        """reolink|amcrest|foscam|wyze|ezviz|imou|eufy|arlo|yi ?home|esp32-?cam|mjpe?g|videostream)\b""",
    RegexOption.IGNORE_CASE,
)

fun looksLikeCamera(text: String?): Boolean = text != null && CAMERA_WORDS.containsMatchIn(text)

/** Content-Type-ul unui flux video: MJPEG (multipart/x-mixed-replace), imagine JPEG sau video. */
fun isVideoContentType(contentType: String?): Boolean {
    val ct = contentType?.lowercase()?.trim() ?: return false
    return ct.startsWith("multipart/x-mixed-replace") || ct.startsWith("image/jpeg") || ct.startsWith("video/")
}

/** Ce spune un server web despre el: antetul Server, tipul conținutului și titlul paginii. */
data class WebInfo(val server: String?, val contentType: String?, val title: String?) {
    /** Semn clar de cameră: cuvinte de cameră în server sau titlu, ori un flux video. */
    val cameraSign: Boolean
        get() = looksLikeCamera(server) || looksLikeCamera(title) || isVideoContentType(contentType)

    /** Descrierea scurtă afișată în listă, sau null dacă serverul nu a spus nimic util. */
    fun summary(): String? = listOfNotNull(server, title?.let { "„$it”" }).joinToString(" · ").ifEmpty { null }
}

private val TITLE = Regex("""<title[^>]*>([^<]{1,80})</title>""", RegexOption.IGNORE_CASE)

fun extractTitle(html: String): String? = TITLE.find(html)?.groupValues?.get(1)?.trim()?.ifEmpty { null }

/**
 * Citește un răspuns HTTP (antetele și începutul corpului). Întoarce null dacă textul nu începe cu „HTTP/”.
 * Antetele sunt comparate fără deosebire între litere mari și mici.
 */
fun parseWebReply(raw: String): WebInfo? {
    if (!raw.startsWith("HTTP/")) return null
    val headerEnd = raw.indexOf("\r\n\r\n").let { if (it < 0) raw.length else it }
    val headers = raw.substring(0, headerEnd).split("\r\n").drop(1).mapNotNull { line ->
        val i = line.indexOf(':')
        if (i <= 0) null else line.substring(0, i).trim().lowercase() to line.substring(i + 1).trim()
    }.toMap()
    val body = if (headerEnd + 4 <= raw.length) raw.substring(headerEnd + 4) else ""
    return WebInfo(headers["server"], headers["content-type"], extractTitle(body))
}

/** Căile pe care multe camere ieftine servesc un flux MJPEG; se încearcă doar dacă pagina principală nu a spus nimic. */
val STREAM_PATHS = listOf("/video", "/mjpeg", "/snapshot.jpg", "/live", "/mjpg/video.mjpg")

package com.example.detectorulcreeps

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.util.UUID
import javax.net.SocketFactory

/** Tipurile de „servicii” găsite prin descoperire multicast, pe lângă cele mDNS. */
const val SSDP_SERVICE_TYPE = "ssdp"
const val ONVIF_SERVICE_TYPE = "onvif"

/** Cererea SSDP de descoperire (UPnP), trimisă la 239.255.255.250:1900. */
const val SSDP_SEARCH =
    "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: ssdp:all\r\n\r\n"

/** Sonda WS-Discovery pentru camere ONVIF (NetworkVideoTransmitter), trimisă la 239.255.255.250:3702. */
fun wsDiscoveryProbe(messageId: String): String =
    """<?xml version="1.0" encoding="UTF-8"?>""" +
        """<e:Envelope xmlns:e="http://www.w3.org/2003/05/soap-envelope" """ +
        """xmlns:w="http://schemas.xmlsoap.org/ws/2004/08/addressing" """ +
        """xmlns:d="http://schemas.xmlsoap.org/ws/2005/04/discovery" """ +
        """xmlns:dn="http://www.onvif.org/ver10/network/wsdl">""" +
        """<e:Header><w:MessageID>uuid:$messageId</w:MessageID>""" +
        """<w:To e:mustUnderstand="true">urn:schemas-xmlsoap-org:ws:2005:04:discovery</w:To>""" +
        """<w:Action e:mustUnderstand="true">http://schemas.xmlsoap.org/ws/2005/04/discovery/Probe</w:Action>""" +
        """</e:Header><e:Body><d:Probe><d:Types>dn:NetworkVideoTransmitter</d:Types></d:Probe></e:Body></e:Envelope>"""

/**
 * Un răspuns WS-Discovery vine de la o cameră ONVIF dacă este un ProbeMatch cu tipul NetworkVideoTransmitter
 * sau cu „onvif” în text. Sonda cere doar acest tip, deci orice ProbeMatch este de regulă o cameră sau un recorder video.
 */
fun isOnvifProbeMatch(text: String): Boolean =
    text.contains("ProbeMatch") && (text.contains("NetworkVideoTransmitter") || text.contains("onvif", ignoreCase = true))

/** Ce spune descrierea unui dispozitiv UPnP (fișierul XML de la adresa LOCATION din răspunsul SSDP). */
data class UpnpInfo(val friendlyName: String?, val manufacturer: String?, val modelName: String?) {
    /** Textul afișat în listă, de exemplu „Hikvision DS-2CD (IP Camera)”. */
    fun describe(): String? {
        val vendorModel = listOfNotNull(manufacturer, modelName).joinToString(" ")
        return listOfNotNull(vendorModel.ifEmpty { null }, friendlyName?.let { "($it)" }).joinToString(" ").ifEmpty { null }
    }
}

private fun xmlValue(xml: String, tag: String): String? =
    Regex("<$tag>([^<]{1,80})</$tag>", RegexOption.IGNORE_CASE).find(xml)?.groupValues?.get(1)?.trim()?.ifEmpty { null }

fun parseUpnpDescription(xml: String): UpnpInfo =
    UpnpInfo(xmlValue(xml, "friendlyName"), xmlValue(xml, "manufacturer"), xmlValue(xml, "modelName"))

/** Valoarea unui antet dintr-un răspuns SSDP (care are forma unui răspuns HTTP), fără deosebire între litere mari și mici. */
fun ssdpHeader(reply: String, name: String): String? =
    reply.lineSequence().drop(1).firstNotNullOfOrNull { line ->
        val i = line.indexOf(':')
        if (i > 0 && line.substring(0, i).trim().equals(name, ignoreCase = true)) line.substring(i + 1).trim().ifEmpty { null } else null
    }

/**
 * Descoperire multicast (F2): SSDP (UPnP) și WS-Discovery (ONVIF). Dispozitivele răspund direct la telefon,
 * deci găsește și camere care nu au porturile standard deschise. Rezultatele au aceeași formă ca cele mDNS.
 */
class MulticastDiscovery(
    /** Folosită pentru descrierea UPnP; pe telefon: `network.socketFactory`. */
    private val socketFactory: SocketFactory,
    /** Leagă socketul de rețeaua Wi-Fi; pe telefon: `network::bindSocket`. */
    private val bindSocket: (DatagramSocket) -> Unit = {},
    private val ssdpTarget: InetSocketAddress = InetSocketAddress(InetAddress.getByName("239.255.255.250"), 1900),
    private val wsTarget: InetSocketAddress = InetSocketAddress(InetAddress.getByName("239.255.255.250"), 3702),
) {
    suspend fun discover(windowMs: Long = DEFAULT_WINDOW_MS): List<MdnsService> = coroutineScope {
        val ssdp = async(Dispatchers.IO) { ssdpHits(windowMs) }
        val onvif = async(Dispatchers.IO) { onvifHits(windowMs) }
        ssdp.await() + onvif.await()
    }

    private suspend fun onvifHits(windowMs: Long): List<MdnsService> =
        query(wsDiscoveryProbe(UUID.randomUUID().toString()), wsTarget, windowMs)
            .filter { (_, text) -> isOnvifProbeMatch(text) }
            .map { (ip, _) -> MdnsService(ONVIF_SERVICE_TYPE, "ONVIF (WS-Discovery)", ip) }
            .distinct()

    private suspend fun ssdpHits(windowMs: Long): List<MdnsService> {
        val replies = query(SSDP_SEARCH, ssdpTarget, windowMs)
        val byLocation = replies.distinctBy { (ip, text) -> ip to ssdpHeader(text, "location") }.take(MAX_DESCRIPTIONS)
        return coroutineScope {
            byLocation.map { (ip, text) ->
                async(Dispatchers.IO) {
                    val info = ssdpHeader(text, "location")?.let { fetchDescription(it) }
                    val name = info?.describe() ?: ssdpHeader(text, "server") ?: "dispozitiv UPnP"
                    MdnsService(SSDP_SERVICE_TYPE, name, ip)
                }
            }.awaitAll().distinct()
        }
    }

    /**
     * Trimite [message] la [target] și strânge răspunsurile timp de [windowMs]; întoarce perechi (adresă IPv4, text).
     * Fără rețea sau cu multicast blocat nu se găsește nimic, iar celelalte metode continuă.
     */
    private suspend fun query(message: String, target: InetSocketAddress, windowMs: Long): List<Pair<String, String>> =
        withContext(Dispatchers.IO) {
            val replies = mutableListOf<Pair<String, String>>()
            try {
                DatagramSocket().use { socket ->
                    bindSocket(socket)
                    socket.soTimeout = POLL_MS
                    val data = message.toByteArray(Charsets.UTF_8)
                    repeat(2) { socket.send(DatagramPacket(data, data.size, target)) }
                    val deadline = System.currentTimeMillis() + windowMs
                    val buffer = ByteArray(8192)
                    while (System.currentTimeMillis() < deadline) {
                        val packet = DatagramPacket(buffer, buffer.size)
                        try {
                            socket.receive(packet)
                        } catch (_: SocketTimeoutException) {
                            continue
                        }
                        val ip = (packet.address as? Inet4Address)?.hostAddress ?: continue
                        replies += ip to String(packet.data, 0, packet.length, Charsets.UTF_8)
                    }
                }
            } catch (_: IOException) {
                // fără rețea sau multicast blocat
            }
            replies
        }

    /** Descrierea UPnP: o cerere HTTP la adresa LOCATION; se citesc cel mult 4 KB. */
    private fun fetchDescription(location: String): UpnpInfo? = try {
        val uri = URI(location)
        if (uri.scheme != "http" || uri.host == null) null
        else {
            val port = if (uri.port > 0) uri.port else 80
            val path = (uri.rawPath ?: "/").ifEmpty { "/" } + (uri.rawQuery?.let { "?$it" } ?: "")
            socketFactory.createSocket().use { socket ->
                socket.connect(InetSocketAddress(uri.host, port), HTTP_TIMEOUT_MS)
                socket.soTimeout = HTTP_TIMEOUT_MS
                socket.getOutputStream().apply {
                    write("GET $path HTTP/1.0\r\nHost: ${uri.host}:$port\r\nUser-Agent: AntiCreep\r\nConnection: close\r\n\r\n".toByteArray(Charsets.ISO_8859_1))
                    flush()
                }
                val buffer = ByteArray(4096)
                var n = 0
                try {
                    val input = socket.getInputStream()
                    while (n < buffer.size) {
                        val r = input.read(buffer, n, buffer.size - n)
                        if (r < 0) break
                        n += r
                    }
                } catch (_: SocketTimeoutException) {
                    // ce s-a citit până acum ajunge
                }
                if (n == 0) null else parseUpnpDescription(String(buffer, 0, n, Charsets.ISO_8859_1))
            }
        }
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val DEFAULT_WINDOW_MS = 3_000L
        const val POLL_MS = 300
        const val HTTP_TIMEOUT_MS = 1_500
        const val MAX_DESCRIPTIONS = 12
    }
}

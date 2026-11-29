package com.example.detectorulcreeps

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import javax.net.SocketFactory

class MulticastDiscoveryTest {
    private val loopback = "127.0.0.1"
    private val sockets = mutableListOf<AutoCloseable>()

    @Before
    fun requireLoopback() {
        assumeTrue(runCatching { ServerSocket(0, 1, InetAddress.getByName(loopback)).close() }.isSuccess)
    }

    @After
    fun closeAll() {
        sockets.forEach { runCatching { it.close() } }
    }

    // --- părți pure ---

    @Test
    fun `sonda WS-Discovery cere camere ONVIF`() {
        val probe = wsDiscoveryProbe("abc")
        assertTrue(probe.contains("NetworkVideoTransmitter"))
        assertTrue(probe.contains("uuid:abc"))
    }

    @Test
    fun `un ProbeMatch ONVIF este recunoscut, alt raspuns nu`() {
        assertTrue(isOnvifProbeMatch("<d:ProbeMatches><d:ProbeMatch><d:Types>dn:NetworkVideoTransmitter</d:Types></d:ProbeMatch></d:ProbeMatches>"))
        assertTrue(isOnvifProbeMatch("<ProbeMatch><XAddrs>http://x/onvif/device_service</XAddrs></ProbeMatch>"))
        assertFalse(isOnvifProbeMatch("<d:ProbeMatches><d:Types>wsdp:Device</d:Types></d:ProbeMatches>"))
        assertFalse(isOnvifProbeMatch("Hello"))
    }

    @Test
    fun `descrierea UPnP se citeste`() {
        val info = parseUpnpDescription(
            "<root><device><friendlyName>IP Camera</friendlyName><manufacturer>Acme</manufacturer><modelName>X1</modelName></device></root>"
        )
        assertEquals("IP Camera", info.friendlyName)
        assertEquals("Acme X1 (IP Camera)", info.describe())
        assertNull(parseUpnpDescription("<root></root>").describe())
    }

    @Test
    fun `antetele SSDP se citesc fara deosebire intre litere`() {
        val reply = "HTTP/1.1 200 OK\r\nCACHE-CONTROL: max-age=1800\r\nLocation: http://192.168.1.9:80/desc.xml\r\nSERVER: Linux UPnP/1.0\r\n\r\n"
        assertEquals("http://192.168.1.9:80/desc.xml", ssdpHeader(reply, "location"))
        assertEquals("Linux UPnP/1.0", ssdpHeader(reply, "server"))
        assertNull(ssdpHeader(reply, "usn"))
    }

    @Test
    fun `un dispozitiv ONVIF este suspect, o descriere UPnP de camera la fel, un televizor nu`() {
        val devices = mergeDevices(
            probed = emptyList(),
            services = listOf(
                MdnsService(ONVIF_SERVICE_TYPE, "ONVIF (WS-Discovery)", "192.168.1.10"),
                MdnsService(SSDP_SERVICE_TYPE, "Hikvision DS-2CD (IP Camera)", "192.168.1.11"),
                MdnsService(SSDP_SERVICE_TYPE, "Samsung UE55 (Living TV)", "192.168.1.12"),
            ),
            gateway = null,
            self = null,
        )
        assertTrue(devices.single { it.address == "192.168.1.10" }.suspect)
        assertTrue(devices.single { it.address == "192.168.1.11" }.suspect)
        assertFalse(devices.single { it.address == "192.168.1.12" }.suspect)
    }

    @Test
    fun `routerul care raspunde la ONVIF nu este suspect`() {
        val devices = mergeDevices(
            probed = emptyList(),
            services = listOf(MdnsService(ONVIF_SERVICE_TYPE, "ONVIF (WS-Discovery)", "192.168.1.1")),
            gateway = "192.168.1.1",
            self = null,
        )
        assertFalse(devices.single().suspect)
    }

    // --- pe socket-uri reale, pe bucla locală ---

    /** Un „dispozitiv” UDP: la fiecare pachet primit răspunde cu [reply], dacă nu e null. */
    private fun udpResponder(reply: (String) -> String?): InetSocketAddress {
        val socket = DatagramSocket(0, InetAddress.getByName(loopback)).also { sockets += it }
        Thread {
            val buffer = ByteArray(4096)
            while (!socket.isClosed) {
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    reply(String(packet.data, 0, packet.length, Charsets.UTF_8))?.let { text ->
                        val data = text.toByteArray(Charsets.UTF_8)
                        socket.send(DatagramPacket(data, data.size, packet.address, packet.port))
                    }
                } catch (e: java.io.IOException) {
                    return@Thread
                }
            }
        }.apply { isDaemon = true }.start()
        return InetSocketAddress(loopback, socket.localPort)
    }

    private fun httpServer(body: String): Int {
        val server = ServerSocket(0, 50, InetAddress.getByName(loopback)).also { sockets += it }
        Thread {
            while (!server.isClosed) {
                try {
                    server.accept().use { socket ->
                        socket.soTimeout = 500
                        runCatching { socket.getInputStream().read(ByteArray(1024)) }
                        socket.getOutputStream().apply {
                            write("HTTP/1.0 200 OK\r\nContent-Type: text/xml\r\n\r\n$body".toByteArray(Charsets.ISO_8859_1))
                            flush()
                        }
                    }
                } catch (e: java.io.IOException) {
                    return@Thread
                }
            }
        }.apply { isDaemon = true }.start()
        return server.localPort
    }

    private fun discovery(ssdp: InetSocketAddress, ws: InetSocketAddress) =
        MulticastDiscovery(SocketFactory.getDefault(), ssdpTarget = ssdp, wsTarget = ws)

    private val nobody = InetSocketAddress(loopback, 9) // niciun răspuns

    @Test
    fun `SSDP gaseste o camera si ii citeste descrierea UPnP`() = runBlocking {
        val httpPort = httpServer(
            "<root><device><friendlyName>IP Camera Test</friendlyName><manufacturer>Acme</manufacturer><modelName>X1</modelName></device></root>"
        )
        val ssdp = udpResponder {
            if (it.startsWith("M-SEARCH")) "HTTP/1.1 200 OK\r\nLOCATION: http://$loopback:$httpPort/desc.xml\r\nSERVER: Linux UPnP/1.0\r\n\r\n" else null
        }
        val hits = discovery(ssdp, nobody).discover(windowMs = 800)
        val hit = hits.single { it.type == SSDP_SERVICE_TYPE }
        assertEquals(loopback, hit.address)
        assertTrue(hit.name, hit.name.contains("IP Camera Test"))

        val devices = mergeDevices(emptyList(), hits, gateway = null, self = null)
        assertTrue(devices.single().suspect)
    }

    @Test
    fun `WS-Discovery gaseste o camera ONVIF`() = runBlocking {
        val ws = udpResponder {
            if (it.contains("Probe")) "<d:ProbeMatches><d:ProbeMatch><d:Types>dn:NetworkVideoTransmitter</d:Types></d:ProbeMatch></d:ProbeMatches>" else null
        }
        val hits = discovery(nobody, ws).discover(windowMs = 800)
        assertEquals(listOf(MdnsService(ONVIF_SERVICE_TYPE, "ONVIF (WS-Discovery)", loopback)), hits)
    }

    @Test
    fun `un raspuns WS-Discovery care nu este de camera este ignorat`() = runBlocking {
        val ws = udpResponder { "<d:ProbeMatches><d:Types>wsdp:Device</d:Types></d:ProbeMatches>" }
        assertTrue(discovery(nobody, ws).discover(windowMs = 600).isEmpty())
    }

    @Test
    fun `fara raspunsuri descoperirea nu gaseste nimic si nu da eroare`() = runBlocking {
        assertTrue(discovery(nobody, nobody).discover(windowMs = 500).isEmpty())
    }
}

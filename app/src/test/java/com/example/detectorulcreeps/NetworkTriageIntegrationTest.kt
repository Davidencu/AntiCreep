package com.example.detectorulcreeps

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import javax.net.SocketFactory

/**
 * Teste de integrare pe socket-uri reale (bucla locală 127.0.0.1), fără telefon:
 * sondă reală, baleiere, îmbinare cu serviciile mDNS, indiciul de rețea și fuziune, într-un singur lanț.
 * Doar Network.socketFactory și NsdManager sunt specifice Android și nu sunt acoperite aici.
 */
class NetworkTriageIntegrationTest {
    private val loopback = "127.0.0.1"
    private val servers = mutableListOf<ServerSocket>()

    @Before
    fun checkLoopback() {
        // Pe un sistem fără bucla locală nu are sens să rulăm testele.
        assumeTrue(runCatching { ServerSocket(0, 1, InetAddress.getByName(loopback)).close() }.isSuccess)
    }

    @After
    fun closeServers() {
        servers.forEach { runCatching { it.close() } }
    }

    private fun listen(port: Int = 0): ServerSocket =
        ServerSocket(port, 50, InetAddress.getByName(loopback)).also { servers += it }

    /** Deschide un port de cameră real; sare testul dacă toate sunt ocupate sau cer drepturi de root. */
    private fun listenOnCameraPort(): ServerSocket {
        for (port in RTSP_PORTS.reversed()) {
            runCatching { listen(port) }.getOrNull()?.let { return it }
        }
        assumeTrue("niciun port de cameră nu este liber", false)
        error("neatins")
    }

    private fun closedPort(): Int = ServerSocket(0, 1, InetAddress.getByName(loopback)).use { it.localPort }

    private fun prober(vararg ports: Int) = SocketHostProber(SocketFactory.getDefault(), ports = ports.toList())

    @Test
    fun `sonda gaseste un port deschis`() = runBlocking {
        val server = listen()
        val probe = prober(server.localPort).probe(loopback)
        assertTrue(probe.alive)
        assertEquals(listOf(server.localPort), probe.openPorts)
    }

    @Test
    fun `un port inchis nu este raportat ca deschis`() = runBlocking {
        val open = listen()
        val closed = closedPort()
        val probe = prober(closed, open.localPort).probe(loopback)
        assertTrue(probe.alive)
        assertEquals(listOf(open.localPort), probe.openPorts)
    }

    @Test
    fun `gazda este activa chiar daca niciun port nu este deschis`() = runBlocking {
        val probe = prober(closedPort()).probe(loopback)
        assertTrue(probe.alive)
        assertTrue(probe.openPorts.isEmpty())
    }

    @Test
    fun `porturile deschise se gasesc toate, indiferent de ordine`() = runBlocking {
        val a = listen()
        val b = listen()
        val probe = prober(b.localPort, closedPort(), a.localPort).probe(loopback)
        assertEquals(setOf(a.localPort, b.localPort), probe.openPorts.toSet())
    }

    @Test
    fun `un port de cameră deschis duce de la sonda reala la risc mediu`() = runBlocking {
        val camera = listenOnCameraPort()
        val steps = sweep(
            hosts = listOf(loopback),
            prober = SocketHostProber(SocketFactory.getDefault()),
            gateway = null,
        ).toList()

        val devices = mergeDevices(steps.last().devices, emptyList(), gateway = null, self = null)
        assertEquals(1, devices.size)
        assertTrue(camera.localPort in devices[0].openPorts)
        assertTrue(devices[0].suspect)

        val triage = NetworkTriageResult(devices)
        assertTrue(triage.hint)
        val fused = FusionModule().fuse(0f, 0f, triage)
        assertEquals(RiskLevel.MEDIUM, fused.level)
        assertTrue(fused.networkFlag)
        assertTrue(fused.networkDevices.startsWith(loopback))
    }

    @Test
    fun `acelasi dispozitiv, ca router, nu ridica riscul`() = runBlocking {
        listenOnCameraPort()
        val steps = sweep(listOf(loopback), SocketHostProber(SocketFactory.getDefault()), gateway = loopback).toList()

        val triage = NetworkTriageResult(steps.last().devices)
        assertTrue(triage.devices[0].isGateway)
        assertFalse(triage.hint)
        assertEquals(RiskLevel.LOW, FusionModule().fuse(0f, 0f, triage).level)
    }

    @Test
    fun `un serviciu RTSP din mDNS plus un modul fizic duc la risc ridicat`() = runBlocking {
        val steps = sweep(listOf(loopback), prober(closedPort()), gateway = null).toList()
        val devices = mergeDevices(
            steps.last().devices,
            listOf(MdnsService("_rtsp._tcp", "Camera sufragerie", loopback)),
            gateway = null,
            self = null,
        )
        assertTrue(devices[0].suspect)

        val fused = FusionModule().fuse(0.9f, 0f, NetworkTriageResult(devices))
        assertEquals(RiskLevel.HIGH, fused.level)
        assertTrue(fused.networkDevices.contains("Camera sufragerie"))
    }

    // --- răspunsul web: un port web singur nu face dispozitivul suspect ---

    /** Un server HTTP minimal: la fiecare conexiune citește cererea și trimite [response], apoi închide. */
    private fun serveHttp(response: String): ServerSocket {
        val server = listen()
        Thread {
            while (!server.isClosed) {
                try {
                    server.accept().use { socket ->
                        socket.soTimeout = 500
                        runCatching { socket.getInputStream().read(ByteArray(1024)) }
                        socket.getOutputStream().apply { write(response.toByteArray(Charsets.ISO_8859_1)); flush() }
                    }
                } catch (e: java.io.IOException) {
                    return@Thread
                }
            }
        }.apply { isDaemon = true }.start()
        return server
    }

    private fun webProber(port: Int) =
        SocketHostProber(SocketFactory.getDefault(), ports = listOf(port), webPorts = listOf(port))

    @Test
    fun `un server web cu antet de camera are semn de camera`() = runBlocking {
        val server = serveHttp("HTTP/1.0 200 OK\r\nServer: Hikvision-Webs\r\nContent-Type: text/html\r\n\r\n<html></html>")
        val probe = webProber(server.localPort).probe(loopback)
        assertEquals(listOf(server.localPort), probe.openPorts)
        assertTrue(probe.cameraSign)
        assertTrue(probe.webInfo!!.contains("Hikvision"))
    }

    @Test
    fun `un flux MJPEG are semn de camera chiar fara cuvinte de camera`() = runBlocking {
        val server = serveHttp("HTTP/1.0 200 OK\r\nContent-Type: multipart/x-mixed-replace;boundary=x\r\n\r\n--x")
        assertTrue(webProber(server.localPort).probe(loopback).cameraSign)
    }

    @Test
    fun `o imprimanta cu port web deschis nu are semn de camera si nu e suspecta`() = runBlocking {
        val server = serveHttp("HTTP/1.0 200 OK\r\nServer: HP HTTP Server\r\nContent-Type: text/html\r\n\r\n<title>HP LaserJet</title>")
        val probe = webProber(server.localPort).probe(loopback)
        assertTrue(probe.alive)
        assertFalse(probe.cameraSign)

        val device = NetworkDevice(loopback, probe.openPorts, cameraSign = probe.cameraSign, webInfo = probe.webInfo)
        assertFalse(device.suspect)
        assertFalse(NetworkTriageResult(listOf(device)).hint)
    }

    @Test
    fun `un port web care nu raspunde nu are semn de camera`() = runBlocking {
        val server = listen() // acceptă conexiuni, dar nu trimite nimic
        val probe = webProber(server.localPort).probe(loopback)
        assertEquals(listOf(server.localPort), probe.openPorts)
        assertFalse(probe.cameraSign)
    }

    /** Ca [serveHttp], dar răspunsul depinde de calea cerută (prima linie a cererii). */
    private fun serveRoutes(routes: Map<String, String>, default: String): ServerSocket {
        val server = listen()
        Thread {
            while (!server.isClosed) {
                try {
                    server.accept().use { socket ->
                        socket.soTimeout = 500
                        val head = runCatching { String(socket.getInputStream().let { s -> ByteArray(1024).also { s.read(it) } }, Charsets.ISO_8859_1) }
                            .getOrDefault("")
                        val path = head.lineSequence().firstOrNull()?.split(' ')?.getOrNull(1)
                        val response = routes[path] ?: default
                        socket.getOutputStream().apply { write(response.toByteArray(Charsets.ISO_8859_1)); flush() }
                    }
                } catch (e: java.io.IOException) {
                    return@Thread
                }
            }
        }.apply { isDaemon = true }.start()
        return server
    }

    @Test
    fun `o camera care serveste imagine doar pe snapshot jpg este gasita`() = runBlocking {
        val page = "HTTP/1.0 200 OK\r\nServer: lighttpd\r\nContent-Type: text/html\r\n\r\n<title>Home</title>"
        val server = serveRoutes(
            routes = mapOf("/snapshot.jpg" to "HTTP/1.0 200 OK\r\nContent-Type: image/jpeg\r\n\r\n"),
            default = page,
        )
        val probe = webProber(server.localPort).probe(loopback)
        assertTrue(probe.cameraSign)
    }

    @Test
    fun `fiecare cale documentata este incercata`() {
        assertEquals(setOf("/video", "/mjpeg", "/snapshot.jpg", "/live"), STREAM_PATHS.toSet() - "/mjpg/video.mjpg")
    }

    @Test
    fun `un dispozitiv fara niciun flux pe caile incercate nu are semn de camera`() = runBlocking {
        val page = "HTTP/1.0 404 Not Found\r\nServer: lighttpd\r\nContent-Type: text/html\r\n\r\n<title>Nu exista</title>"
        val server = serveRoutes(routes = emptyMap(), default = page)
        assertFalse(webProber(server.localPort).probe(loopback).cameraSign)
    }
}

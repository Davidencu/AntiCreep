package com.example.detectorulcreeps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraSignalsTest {
    // --- semne de cameră ---

    @Test
    fun `cuvintele de camera sunt recunoscute, cele obisnuite nu`() {
        assertTrue(looksLikeCamera("Hikvision-Webs"))
        assertTrue(looksLikeCamera("IP Camera"))
        assertTrue(looksLikeCamera("ESP32-CAM stream"))
        assertFalse(looksLikeCamera("HP LaserJet printer"))
        assertFalse(looksLikeCamera("Samsung Smart TV"))
        assertFalse(looksLikeCamera("nginx"))
        assertFalse(looksLikeCamera(null))
    }

    @Test
    fun `fluxurile video se recunosc dupa tipul continutului`() {
        assertTrue(isVideoContentType("multipart/x-mixed-replace; boundary=frame"))
        assertTrue(isVideoContentType("image/jpeg"))
        assertTrue(isVideoContentType("video/mp4"))
        assertFalse(isVideoContentType("text/html; charset=utf-8"))
        assertFalse(isVideoContentType(null))
    }

    @Test
    fun `raspunsul web se citeste cu server, tip si titlu`() {
        val info = parseWebReply(
            "HTTP/1.1 200 OK\r\nServer: Hikvision-Webs\r\nContent-Type: text/html\r\n\r\n<html><title> Web Client </title></html>"
        )!!
        assertEquals("Hikvision-Webs", info.server)
        assertEquals("text/html", info.contentType)
        assertEquals("Web Client", info.title)
        assertTrue(info.cameraSign)
    }

    @Test
    fun `un raspuns care nu e HTTP nu se citeste`() {
        assertNull(parseWebReply("RTSP/1.0 200 OK\r\n\r\n"))
        assertNull(parseWebReply("ceva oarecare"))
    }

    @Test
    fun `o imprimanta nu are semne de camera`() {
        val info = parseWebReply("HTTP/1.1 200 OK\r\nServer: HP HTTP Server\r\n\r\n<title>HP LaserJet</title>")!!
        assertFalse(info.cameraSign)
        assertEquals("HP HTTP Server · „HP LaserJet”", info.summary())
    }

    @Test
    fun `un flux MJPEG este semn de camera chiar fara cuvinte`() {
        val info = parseWebReply("HTTP/1.1 200 OK\r\nContent-Type: multipart/x-mixed-replace;boundary=x\r\n\r\n")!!
        assertTrue(info.cameraSign)
    }

    // --- dispozitive ---

    @Test
    fun `un port web singur nu face dispozitivul suspect, dar este marcat posibil`() {
        for (port in HTTP_PORTS) {
            val device = NetworkDevice("192.168.1.9", listOf(port))
            assertFalse(device.suspect)
            assertTrue(device.possible)
        }
    }

    @Test
    fun `un port web plus semne de camera face dispozitivul suspect`() {
        val device = NetworkDevice("192.168.1.9", listOf(80), cameraSign = true)
        assertTrue(device.suspect)
        assertFalse(device.possible)
    }

    @Test
    fun `routerul cu port web nu este nici suspect, nici posibil`() {
        val router = NetworkDevice("192.168.1.1", listOf(80), isGateway = true, cameraSign = true)
        assertFalse(router.suspect)
        assertFalse(router.possible)
    }

    @Test
    fun `un serviciu mDNS HTTP cu nume de camera face dispozitivul suspect, unul de imprimanta nu`() {
        val merged = mergeDevices(
            probed = emptyList(),
            services = listOf(
                MdnsService("_http._tcp", "IP Camera sufragerie", "192.168.1.30"),
                MdnsService("_http._tcp", "Imprimanta birou", "192.168.1.31"),
            ),
            gateway = null,
            self = null,
        )
        assertTrue(merged.single { it.address == "192.168.1.30" }.suspect)
        assertFalse(merged.single { it.address == "192.168.1.31" }.suspect)
    }

    @Test
    fun `descrierea include ce a spus serverul web`() {
        val device = NetworkDevice("192.168.1.9", listOf(80), webInfo = "nginx")
        assertEquals("192.168.1.9 · porturi 80 · web: nginx", device.describe())
    }

    // --- rezultat incomplet ---

    @Test
    fun `un rezultat complet nu are nota de acoperire`() {
        val r = FusionModule().fuse(0.1f, 0.1f)
        assertFalse(r.incomplete)
        assertFalse(r.inconclusive)
        assertNull(r.coverageNote())
    }

    @Test
    fun `fara scanare optica rezultatul este incomplet, iar riscul scazut devine neconcludent`() {
        val r = FusionModule().fuse(0.1f, 0f).copy(opticScanned = false)
        assertTrue(r.incomplete)
        assertTrue(r.inconclusive)
        assertFalse(r.noPhysicalScan)
        assertEquals("Nu s-a făcut scanarea optică.", r.coverageNote())
    }

    @Test
    fun `fara nicio scanare fizica raportul nu se poate salva`() {
        val r = FusionModule().fuse(0f, 0f).copy(opticScanned = false, magneticScanned = false)
        assertTrue(r.noPhysicalScan)
        assertEquals("Nu s-a făcut scanarea optică și scanarea magnetică.", r.coverageNote())
    }

    @Test
    fun `un rezultat ridicat nu devine neconcludent chiar daca e incomplet`() {
        val r = FusionModule().fuse(0.9f, 0f, NetworkTriageResult(listOf(NetworkDevice("192.168.1.9", listOf(554)))))
            .copy(opticScanned = false)
        assertEquals(RiskLevel.HIGH, r.level)
        assertTrue(r.incomplete)
        assertFalse(r.inconclusive)
    }

    @Test
    fun `procesorul optic numara cadrele analizate si se reseteaza`() {
        val processor = OpticProcessor()
        var state = processor.process(OpticDetection(0f, emptyList()))
        repeat(MIN_OPTIC_FRAMES - 1) { state = processor.process(OpticDetection(0f, emptyList())) }
        assertEquals(MIN_OPTIC_FRAMES, state.frames)
        processor.reset()
        assertEquals(1, processor.process(OpticDetection(0f, emptyList())).frames)
    }
}

package com.example.detectorulcreeps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SsidScanTest {
    @Test
    fun `numele de punct de acces ale camerelor sunt recunoscute`() {
        for (name in listOf("IPC-1234", "ipc_abcd", "YI-Home-88", "Camera-001", "CAM-12", "HDWifiCam", "ESP32-CAM", "WIFICAM_5G", "Hikvision-Setup")) {
            assertEquals(name, SsidKind.CAMERA, classifySsid(name))
        }
    }

    @Test
    fun `retelele obisnuite nu sunt socotite camere`() {
        for (name in listOf("Hotel-Guest", "Yiannis_WiFi", "Camping_Wifi", "Cameron-5G", "Vecini", "TP-Link_8A2F", "Orange-4421")) {
            assertEquals(name, SsidKind.NORMAL, classifySsid(name))
        }
    }

    @Test
    fun `Wi-Fi Direct este marcat separat`() {
        assertEquals(SsidKind.WIFI_DIRECT, classifySsid("DIRECT-4F-HP LaserJet"))
        assertEquals(SsidKind.WIFI_DIRECT, classifySsid("direct-ab"))
    }

    @Test
    fun `semnalul este impartit in patru trepte`() {
        assertEquals(SignalLevel.VERY_STRONG, signalLevel(-40))
        assertEquals(SignalLevel.STRONG, signalLevel(-55))
        assertEquals(SignalLevel.MEDIUM, signalLevel(-65))
        assertEquals(SignalLevel.WEAK, signalLevel(-85))
    }

    @Test
    fun `procentul semnalului ramane intre 0 si 100`() {
        assertEquals(100, signalPercent(-30))
        assertEquals(100, signalPercent(-40))
        assertEquals(50, signalPercent(-70))
        assertEquals(0, signalPercent(-100))
        assertEquals(0, signalPercent(-120))
    }

    @Test
    fun `lista pastreaza cel mai puternic semnal pentru acelasi nume si ignora numele goale`() {
        val list = prepareNetworks(
            listOf(
                WifiNetworkInfo("Hotel-Guest", -70),
                WifiNetworkInfo("Hotel-Guest", -45),
                WifiNetworkInfo("", -30),
                WifiNetworkInfo("   ", -35),
            )
        )
        assertEquals(listOf(WifiNetworkInfo("Hotel-Guest", -45)), list)
    }

    @Test
    fun `retelele de camera apar primele, apoi Wi-Fi Direct, fiecare dupa semnal`() {
        val list = prepareNetworks(
            listOf(
                WifiNetworkInfo("Hotel-Guest", -30),
                WifiNetworkInfo("DIRECT-1a", -40),
                WifiNetworkInfo("IPC-77", -80),
                WifiNetworkInfo("YI-Home", -60),
            )
        )
        assertEquals(listOf("YI-Home", "IPC-77", "DIRECT-1a", "Hotel-Guest"), list.map { it.ssid })
    }

    @Test
    fun `permisiunea de scanare depinde de versiunea Android`() {
        // Pe calculator, SDK_INT este 0 (sub 33), deci se cere locația; pe Android 13+ se cere „dispozitive Wi-Fi din apropiere”.
        assertTrue(wifiScanPermission() in listOf("android.permission.ACCESS_FINE_LOCATION", "android.permission.NEARBY_WIFI_DEVICES"))
    }
}

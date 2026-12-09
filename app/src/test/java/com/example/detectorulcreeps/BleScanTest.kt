package com.example.detectorulcreeps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BleScanTest {
    @Test
    fun `numele de camera sunt recunoscute`() {
        for (name in listOf("IPC-1234", "Camera", "CAM_88", "SpyCam 2", "MiniCam", "ESP32-CAM", "Hikvision BLE")) {
            assertEquals(name, BleKind.CAMERA, classifyBleName(name))
        }
    }

    @Test
    fun `numele obisnuite nu sunt camere`() {
        for (name in listOf("JBL Flip 5", "Mi Band 6", "Cameron's Buds", "Camping Lamp", "Living TV")) {
            assertEquals(name, BleKind.NAMED, classifyBleName(name))
        }
    }

    @Test
    fun `dispozitivele fara nume sunt marcate separat`() {
        assertEquals(BleKind.UNNAMED, classifyBleName(null))
        assertEquals(BleKind.UNNAMED, classifyBleName("   "))
    }

    @Test
    fun `acelasi dispozitiv apare o data, cu semnalul cel mai puternic si cu numele lui`() {
        val list = prepareBleDevices(
            listOf(
                BleDeviceInfo("AA:01", null, -80),
                BleDeviceInfo("AA:01", "IPC-77", -60),
                BleDeviceInfo("AA:01", null, -70),
            )
        )
        assertEquals(listOf(BleDeviceInfo("AA:01", "IPC-77", -60)), list)
    }

    @Test
    fun `ordinea este camere, apoi cu nume, apoi fara nume, fiecare dupa semnal`() {
        val list = prepareBleDevices(
            listOf(
                BleDeviceInfo("01", null, -40),
                BleDeviceInfo("02", "JBL Flip 5", -50),
                BleDeviceInfo("03", "Camera", -85),
                BleDeviceInfo("04", "Mi Band 6", -45),
                BleDeviceInfo("05", "IPC-9", -70),
            )
        )
        assertEquals(listOf("05", "03", "04", "02", "01"), list.map { it.address })
    }

    @Test
    fun `permisiunea de scanare depinde de versiunea Android`() {
        assertTrue(bleScanPermission() in listOf("android.permission.ACCESS_FINE_LOCATION", "android.permission.BLUETOOTH_SCAN"))
    }
}

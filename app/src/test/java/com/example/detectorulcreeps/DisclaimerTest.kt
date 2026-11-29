package com.example.detectorulcreeps

import org.junit.Assert.assertTrue
import org.junit.Test

class DisclaimerTest {
    @Test
    fun `mesajul de la pornire spune ca detectia nu este sigura 100 la suta`() {
        assertTrue("100%" in DISCLAIMER_TEXT)
        assertTrue("nu garantează" in DISCLAIMER_TEXT)
        assertTrue("risc scăzut" in DISCLAIMER_TEXT)
    }

    @Test
    fun `mesajul spune ce sa faca utilizatorul daca banuieste o camera`() {
        assertTrue("anunțați" in DISCLAIMER_TEXT)
        assertTrue("nu atingeți" in DISCLAIMER_TEXT)
    }
}

package com.example.autotallerapp.ui

import com.example.autotallerapp.ui.screens.comprobante.CodigoQrOst
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Pruebas del texto del QR del comprobante (HU10). */
class CodigoQrOstTest {

    @Test
    fun generarYLeer_devuelveElMismoId() {
        val texto = CodigoQrOst.generar("abc-123")
        assertEquals("AUTOTALLER-OST:abc-123", texto)
        assertEquals("abc-123", CodigoQrOst.leer(texto))
    }

    @Test
    fun qrConEspacios_seLeeIgual() {
        assertEquals("abc-123", CodigoQrOst.leer("  AUTOTALLER-OST:abc-123 \n"))
    }

    @Test
    fun qrDeOtraApp_noSeAcepta() {
        assertNull(CodigoQrOst.leer("https://www.google.com"))
        assertNull(CodigoQrOst.leer("AUTOTALLER-OST:"))
        assertNull(CodigoQrOst.leer(""))
    }
}

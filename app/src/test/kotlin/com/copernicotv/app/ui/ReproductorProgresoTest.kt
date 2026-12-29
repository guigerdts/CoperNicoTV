package com.copernicotv.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Reglas de presentación de la barra de progreso del reproductor (S14). */
class ReproductorProgresoTest {
    @Test
    fun laFraccionEsLaPosicionSobreLaDuracion() {
        assertEquals(0.5f, fraccionProgreso(50_000L, 100_000L), 0.0001f)
    }

    @Test
    fun sinDuracionConocidaLaFraccionEsCero() {
        assertEquals(0f, fraccionProgreso(10_000L, 0L), 0.0001f)
        assertEquals(0f, fraccionProgreso(10_000L, -1L), 0.0001f)
    }

    @Test
    fun laFraccionSeAcotaEntreCeroYUno() {
        assertEquals(0f, fraccionProgreso(-5_000L, 100_000L), 0.0001f)
        assertEquals(1f, fraccionProgreso(150_000L, 100_000L), 0.0001f)
    }
}

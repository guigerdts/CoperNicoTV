package com.copernicotv.core.progreso

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Reglas puras de progreso, visto al 90 % y reanudación (S19). */
class ProgresoReproduccionTest {
    @Test
    fun `solo hay vod cuando la duracion es positiva`() {
        assertTrue(esVod(3_600_000L))
        assertFalse(esVod(0L))
        assertFalse(esVod(-1L))
    }

    @Test
    fun `la fraccion de avance se acota entre cero y uno`() {
        assertEquals(0f, fraccionAvance(-500L, 100_000L))
        assertEquals(0.25f, fraccionAvance(25_000L, 100_000L))
        assertEquals(1f, fraccionAvance(200_000L, 100_000L))
        assertEquals(0f, fraccionAvance(50_000L, 0L))
    }

    @Test
    fun `se marca visto exactamente al noventa por ciento`() {
        assertFalse(esVisto(89_999L, 100_000L))
        assertTrue(esVisto(90_000L, 100_000L))
        assertTrue(esVisto(100_000L, 100_000L))
        assertFalse(esVisto(100_000L, 0L))
    }

    @Test
    fun `se ofrece reanudar solo con posicion util y contenido no visto`() {
        assertFalse(esReanudable(9_999L, 100_000L))
        assertTrue(esReanudable(10_000L, 100_000L))
        assertTrue(esReanudable(89_999L, 100_000L))
        assertFalse(esReanudable(90_000L, 100_000L))
        assertFalse(esReanudable(50_000L, 0L))
    }

    @Test
    fun `la posicion de reanudacion es cero cuando no se ofrece reanudar`() {
        assertEquals(21 * 60_000L, posicionDeReanudacion(21 * 60_000L, 3_600_000L))
        assertEquals(0L, posicionDeReanudacion(5_000L, 3_600_000L))
        assertEquals(0L, posicionDeReanudacion(3_500_000L, 3_600_000L))
        assertEquals(0L, posicionDeReanudacion(21 * 60_000L, 0L))
    }
}

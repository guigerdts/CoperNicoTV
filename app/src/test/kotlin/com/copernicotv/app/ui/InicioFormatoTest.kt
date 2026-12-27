package com.copernicotv.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Reglas de presentación de las tarjetas de inicio (S5). */
class InicioFormatoTest {
    @Test
    fun lasInicialesUsanLasDosPrimerasPalabras() {
        assertEquals("C2", inicialesCanal("Canal 24 Horas"))
        assertEquals("EG", inicialesCanal("  el   gran  canal "))
    }

    @Test
    fun lasInicialesUsanDosLetrasSiHayUnaSolaPalabra() {
        assertEquals("DE", inicialesCanal("Deportes"))
        assertEquals("ÑA", inicialesCanal("ñandú"))
    }

    @Test
    fun lasInicialesTienenRespaldoSinNombre() {
        assertEquals("?", inicialesCanal(null))
        assertEquals("?", inicialesCanal("   "))
    }

    @Test
    fun elProgresoSeAcotaEntreCeroYUno() {
        assertEquals(0.25f, progresoPrograma(0L, 100L, 25L), 0.0001f)
        assertEquals(0f, progresoPrograma(0L, 100L, -5L), 0.0001f)
        assertEquals(1f, progresoPrograma(0L, 100L, 150L), 0.0001f)
    }

    @Test
    fun elProgresoSinDuracionValidaQuedaEnCero() {
        assertEquals(0f, progresoPrograma(100L, 100L, 100L), 0.0001f)
        assertEquals(0f, progresoPrograma(100L, 50L, 75L), 0.0001f)
    }
}

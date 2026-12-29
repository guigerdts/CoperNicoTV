package com.copernicotv.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Medidas adaptativas de la cuadrícula de la Guía (S11, S13). */
class GuiaMedidasTest {
    @Test
    fun laColumnaDeCanalEsMasAnchaEnTableta() {
        assertEquals(ANCHO_CANAL_GUIA_BASE_DP, anchoCanalGuia(360f, 1f))
        assertEquals(ANCHO_CANAL_GUIA_ANCHA_DP, anchoCanalGuia(800f, 1f))
    }

    @Test
    fun laColumnaDeCanalCreceConLaLetraGrandeHastaElTope() {
        assertEquals(ANCHO_CANAL_GUIA_MAX_DP, anchoCanalGuia(360f, 2f))
        assertEquals(ANCHO_CANAL_GUIA_MAX_DP, anchoCanalGuia(800f, 2f))
        assertTrue(anchoCanalGuia(360f, 1.2f) > ANCHO_CANAL_GUIA_BASE_DP)
    }

    @Test
    fun laEscalaDeTiempoEsMasAnchaQueLaAnteriorYCreceEnTableta() {
        assertTrue(ANCHO_HORA_GUIA_BASE_DP >= 120f)
        assertEquals(ANCHO_HORA_GUIA_BASE_DP, anchoHoraGuia(360f))
        assertEquals(ANCHO_HORA_GUIA_ANCHA_DP, anchoHoraGuia(800f))
    }

    @Test
    fun lasFilasSonMasBajasQueAntesYRespetanLaLetraGrande() {
        assertTrue(ALTO_FILA_GUIA_BASE_DP < 104f)
        assertEquals(ALTO_FILA_GUIA_BASE_DP, altoFilaGuia(1f))
        assertEquals(ALTO_FILA_GUIA_MAX_DP, altoFilaGuia(2f))
    }

    @Test
    fun unBloqueAngostoNoMuestraTexto() {
        assertFalse(mostrarTextoBloqueGuia(40f, 1f))
        assertTrue(mostrarTextoBloqueGuia(ANCHO_TEXTO_BLOQUE_GUIA_BASE_DP, 1f))
    }

    @Test
    fun conLetraGrandeUnBloqueNecesitaMasAnchoParaMostrarTexto() {
        val anchoSuficienteEnNormal = ANCHO_TEXTO_BLOQUE_GUIA_BASE_DP + 10f

        assertTrue(mostrarTextoBloqueGuia(anchoSuficienteEnNormal, 1f))
        assertFalse(mostrarTextoBloqueGuia(anchoSuficienteEnNormal, 2f))
        assertTrue(mostrarTextoBloqueGuia(ANCHO_TEXTO_BLOQUE_GUIA_MAX_DP, 2f))
    }
}

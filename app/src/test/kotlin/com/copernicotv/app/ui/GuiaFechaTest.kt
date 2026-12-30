package com.copernicotv.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Etiqueta corta de la fecha en los controles de la Guía (S18). */
class GuiaFechaTest {
    private val hoy = LocalDate.of(2026, 12, 29)

    @Test
    fun elDiaActualSeEtiquetaComoHoy() {
        assertEquals("Hoy", etiquetaDiaGuia(hoy, hoy))
    }

    @Test
    fun ayerYMananaTienenEtiquetaPropia() {
        assertEquals("Ayer", etiquetaDiaGuia(hoy.minusDays(1), hoy))
        assertEquals("Mañana", etiquetaDiaGuia(hoy.plusDays(1), hoy))
    }

    @Test
    fun otroDiaDelAnoSeAbreviaEnEspanol() {
        assertEquals("31 dic", etiquetaDiaGuia(hoy.plusDays(1).plusDays(1), hoy))
        assertEquals("27 dic", etiquetaDiaGuia(hoy.minusDays(1).minusDays(1), hoy))
    }

    @Test
    fun unDiaDeOtroAnoIncluyeElAnoAbreviado() {
        assertEquals("30 dic 25", etiquetaDiaGuia(LocalDate.of(2025, 12, 30), hoy))
    }

    @Test
    fun sinDiaSeleccionadoNoHayEtiqueta() {
        assertEquals("", etiquetaDiaGuia(null, hoy))
    }
}

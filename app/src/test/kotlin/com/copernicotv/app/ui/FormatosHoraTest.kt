package com.copernicotv.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** Formato español y hora local de fechas y horas (S11, S4). */
class FormatosHoraTest {
    private val madrid = ZoneId.of("Europe/Madrid")

    @Test
    fun laHoraLocalUsaFormatoDe24HorasEnEspanol() {
        val instante = Instant.parse("2026-12-28T14:05:00Z")

        assertEquals("15:05", horaLocalEn(instante, madrid))
    }

    @Test
    fun laHoraLocalCambiaConLaHoraDeVerano() {
        val instante = Instant.parse("2026-07-01T12:00:00Z")

        assertEquals("14:00", horaLocalEn(instante, madrid))
    }

    @Test
    fun laFechaDelDiaSeEscribeEnEspanol() {
        val fecha = fechaDiaLocal(LocalDate.of(2026, 12, 28))

        assertTrue(fecha, fecha.contains("2026"))
        assertTrue(fecha, fecha.lowercase(Locale.ROOT).contains("dic"))
        assertFalse(fecha, fecha.contains("Dec"))
    }

    @Test
    fun elDiaDeEneroUsaLaAbreviaturaEspanola() {
        val fecha = fechaDiaLocal(LocalDate.of(2026, 1, 5))

        assertTrue(fecha, fecha.lowercase(Locale.ROOT).contains("ene"))
        assertFalse(fecha, fecha.contains("Jan"))
    }

    @Test
    fun laFechaYHoraLocalSeEscribenEnEspanolYHoraLocal() {
        val instante = Instant.parse("2026-12-28T14:05:00Z")

        val texto = fechaHoraLocalEn(instante, madrid)

        assertTrue(texto, texto.contains("15:05"))
        assertTrue(texto, texto.lowercase(Locale.ROOT).contains("dic"))
        assertFalse(texto, texto.contains("Dec"))
        assertFalse(texto, texto.contains("PM"))
    }

    @Test
    fun elRangoUneInicioYFinConGuionLargo() {
        val inicio = Instant.parse("2026-12-28T14:05:00Z")
        val fin = Instant.parse("2026-12-28T15:35:00Z")

        val rango = rangoLocal(inicio, fin)

        assertEquals("${horaLocal(inicio)}–${horaLocal(fin)}", rango)
    }
}

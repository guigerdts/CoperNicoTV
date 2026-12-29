package com.copernicotv.core.epg

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CuadriculaGuiaTest {
    @Test
    fun `la ventana de un dia en UTC va de medianoche a medianoche con 24 marcas`() {
        val ventana = ventanaDia(LocalDate.of(2026, 1, 1), ZoneOffset.UTC)

        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), ventana.inicio)
        assertEquals(Instant.parse("2026-01-02T00:00:00Z"), ventana.fin)
        val marcas = ventana.marcasHorarias()
        assertEquals(24, marcas.size)
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), marcas.first())
        assertEquals(Instant.parse("2026-01-01T23:00:00Z"), marcas.last())
    }

    @Test
    fun `la ventana usa la medianoche local de la zona`() {
        val ventana = ventanaDia(LocalDate.of(2026, 1, 1), ZoneId.of("America/Argentina/Buenos_Aires"))

        assertEquals(Instant.parse("2026-01-01T03:00:00Z"), ventana.inicio)
        assertEquals(Instant.parse("2026-01-02T03:00:00Z"), ventana.fin)
    }

    @Test
    fun `la ventana respeta los dias de horario de verano de 23 y 25 horas`() {
        val corto = ventanaDia(LocalDate.of(2026, 3, 29), ZoneId.of("Europe/Madrid"))
        val largo = ventanaDia(LocalDate.of(2026, 10, 25), ZoneId.of("Europe/Madrid"))

        assertEquals(23, corto.marcasHorarias().size)
        assertEquals(25, largo.marcasHorarias().size)
    }

    @Test
    fun `un programa se ubica por fracciones dentro del dia`() {
        val ventana = ventanaDia(LocalDate.of(2026, 1, 1), ZoneOffset.UTC)

        val manana = assertNotNull(ventana.bloqueDe(inicio("2026-01-01T00:00:00Z"), inicio("2026-01-01T12:00:00Z")))
        assertEquals(0f, manana.inicioFraccion)
        assertEquals(0.5f, manana.finFraccion)

        val tarde = assertNotNull(ventana.bloqueDe(inicio("2026-01-01T06:00:00Z"), inicio("2026-01-01T18:00:00Z")))
        assertEquals(0.25f, tarde.inicioFraccion)
        assertEquals(0.75f, tarde.finFraccion)
    }

    @Test
    fun `un programa que cruza el borde del dia se recorta a la ventana`() {
        val ventana = ventanaDia(LocalDate.of(2026, 1, 1), ZoneOffset.UTC)

        val antes = assertNotNull(ventana.bloqueDe(inicio("2025-12-31T23:00:00Z"), inicio("2026-01-01T01:00:00Z")))
        assertEquals(0f, antes.inicioFraccion)
        assertEquals(1f / 24f, antes.finFraccion)

        val despues = assertNotNull(ventana.bloqueDe(inicio("2026-01-01T23:00:00Z"), inicio("2026-01-02T01:00:00Z")))
        assertEquals(23f / 24f, despues.inicioFraccion)
        assertEquals(1f, despues.finFraccion)
    }

    @Test
    fun `un programa fuera de la ventana o sin duracion no tiene bloque`() {
        val ventana = ventanaDia(LocalDate.of(2026, 1, 1), ZoneOffset.UTC)

        assertNull(ventana.bloqueDe(inicio("2025-12-31T20:00:00Z"), inicio("2025-12-31T23:00:00Z")))
        assertNull(ventana.bloqueDe(inicio("2026-01-02T00:00:00Z"), inicio("2026-01-02T01:00:00Z")))
        assertNull(ventana.bloqueDe(inicio("2026-01-01T10:00:00Z"), inicio("2026-01-01T10:00:00Z")))
        assertNull(ventana.bloqueDe(inicio("2026-01-01T12:00:00Z"), inicio("2026-01-01T11:00:00Z")))
    }

    @Test
    fun `la linea de ahora se ubica solo dentro del dia`() {
        val ventana = ventanaDia(LocalDate.of(2026, 1, 1), ZoneOffset.UTC)

        assertEquals(0.5f, ventana.fraccionAhora(inicio("2026-01-01T12:00:00Z")))
        assertEquals(0f, ventana.fraccionAhora(inicio("2026-01-01T00:00:00Z")))
        assertNull(ventana.fraccionAhora(inicio("2026-01-02T00:00:00Z")))
        assertNull(ventana.fraccionAhora(inicio("2025-12-31T23:59:59Z")))
    }

    @Test
    fun `filtra por categoria y favoritos combinados`() {
        val filas =
            listOf(
                fila("Deportes", favorito = true),
                fila("Deportes", favorito = false),
                fila("Noticias", favorito = true),
                fila(null, favorito = true),
            )

        assertEquals(4, filtrarCuadricula(filas, null, false).size)
        assertEquals(listOf("Deportes", "Deportes"), filtrarCuadricula(filas, "Deportes", false).map { it.categoria })
        assertEquals(listOf("Deportes", "Noticias", null), filtrarCuadricula(filas, null, true).map { it.categoria })
        assertEquals(listOf("Deportes"), filtrarCuadricula(filas, "Deportes", true).map { it.categoria })
        assertEquals(4, filtrarCuadricula(filas, "   ", false).size)
        assertTrue(filtrarCuadricula(filas, "Inexistente", false).isEmpty())
    }

    @Test
    fun `las categorias se listan distintas y ordenadas sin distinguir mayusculas`() {
        val filas =
            listOf(
                fila("Deportes", favorito = false),
                fila("noticias", favorito = false),
                fila("Deportes", favorito = true),
                fila(" ", favorito = false),
                fila(null, favorito = false),
                fila("Cine", favorito = false),
            )

        assertEquals(listOf("Cine", "Deportes", "noticias"), categoriasCuadricula(filas))
    }

    private fun inicio(texto: String): Instant = Instant.parse(texto)

    private fun fila(
        categoria: String?,
        favorito: Boolean,
    ): FilaPrueba = FilaPrueba(categoria = categoria, favorito = favorito)

    private data class FilaPrueba(
        override val categoria: String?,
        override val favorito: Boolean,
    ) : FilaConFiltros
}

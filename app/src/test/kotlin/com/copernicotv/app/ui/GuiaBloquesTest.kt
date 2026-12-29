package com.copernicotv.app.ui

import com.copernicotv.app.data.ProgramaGuia
import com.copernicotv.core.epg.ventanaDia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Bloques visibles de la Guía: agrupación de programas repetidos y título fijo (S15). */
class GuiaBloquesTest {
    private val zona = ZoneOffset.UTC
    private val dia = LocalDate.of(2026, 12, 28)
    private val ventana = ventanaDia(dia, zona)
    private val base = dia.atStartOfDay(zona).toInstant()

    private fun programa(
        id: Long,
        titulo: String,
        minutoInicio: Long,
        minutoFin: Long,
    ): ProgramaGuia =
        ProgramaGuia(
            id = id,
            canalId = 1L,
            channelIdTexto = "canal",
            titulo = titulo,
            inicio = base.plusSeconds(minutoInicio * 60),
            fin = base.plusSeconds(minutoFin * 60),
            descripcion = null,
        )

    private fun ahoraEnMinutos(minuto: Long): Instant = base.plusSeconds(minuto * 60)

    @Test
    fun losProgramasConsecutivosDelMismoTituloFormanUnSoloBloque() {
        val programas =
            listOf(
                programa(1, "Hi Hi Puffy Amiyumi", 600, 607),
                programa(2, "Hi Hi Puffy Amiyumi", 607, 614),
                programa(3, "Hi Hi Puffy Amiyumi", 614, 621),
                programa(4, "Otro programa", 621, 680),
            )

        val bloques = agruparBloquesGuia(programas, ventana, ahoraEnMinutos(610))

        assertEquals(2, bloques.size)
        assertEquals("Hi Hi Puffy Amiyumi", bloques.first().ancla.titulo)
        assertEquals(base.plusSeconds(600 * 60), bloques.first().inicio)
        assertEquals(base.plusSeconds(621 * 60), bloques.first().fin)
    }

    @Test
    fun losDuplicadosSuperpuestosSeFusionanSinHueco() {
        val programas =
            listOf(
                programa(1, "Sheep en la Gran Ciudad", 660, 662),
                programa(2, "Sheep en la Gran Ciudad", 660, 663),
                programa(3, "Sheep en la Gran Ciudad", 663, 664),
            )

        val bloques = agruparBloquesGuia(programas, ventana, ahoraEnMinutos(661))

        assertEquals(1, bloques.size)
        assertEquals(base.plusSeconds(664 * 60), bloques.first().fin)
    }

    @Test
    fun unHuecoEntreProgramasDelMismoTituloLosSepara() {
        val programas =
            listOf(
                programa(1, "Sheep en la Gran Ciudad", 660, 670),
                programa(2, "Sheep en la Gran Ciudad", 680, 690),
            )

        val bloques = agruparBloquesGuia(programas, ventana, ahoraEnMinutos(661))

        assertEquals(2, bloques.size)
    }

    @Test
    fun laAgrupacionIgnoraMayusculasYTildes() {
        val programas =
            listOf(
                programa(1, "Ñandú en la ciudad", 600, 610),
                programa(2, "ñandu en la CIUDAD", 610, 620),
            )

        val bloques = agruparBloquesGuia(programas, ventana, ahoraEnMinutos(605))

        assertEquals(1, bloques.size)
    }

    @Test
    fun elAnclaEsElProgramaEnCursoEnAhora() {
        val programas =
            listOf(
                programa(1, "Hi Hi Puffy Amiyumi", 600, 607),
                programa(2, "Hi Hi Puffy Amiyumi", 607, 614),
                programa(3, "Hi Hi Puffy Amiyumi", 614, 621),
            )

        val bloque = agruparBloquesGuia(programas, ventana, ahoraEnMinutos(610)).single()

        assertEquals(2L, bloque.ancla.id)
    }

    @Test
    fun sinProgramaEnCursoElAnclaEsElPrimero() {
        val programas =
            listOf(
                programa(1, "Hi Hi Puffy Amiyumi", 600, 607),
                programa(2, "Hi Hi Puffy Amiyumi", 607, 614),
            )

        val bloque = agruparBloquesGuia(programas, ventana, ahoraEnMinutos(900)).single()

        assertEquals(1L, bloque.ancla.id)
    }

    @Test
    fun elTituloSeCorreSoloCuandoElBloqueCruzaElBordeIzquierdo() {
        // Bloque de 100 a 300 px; viewport desplazado 140 px.
        assertEquals(40f, desplazamientoTituloBloque(100f, 300f, 140), 0.001f)
        // Antes de que el bloque llegue al borde: sin corrimiento.
        assertEquals(0f, desplazamientoTituloBloque(100f, 300f, 60), 0.001f)
        // El bloque ya quedó completamente a la izquierda.
        assertEquals(0f, desplazamientoTituloBloque(100f, 300f, 320), 0.001f)
        assertTrue(desplazamientoTituloBloque(100f, 300f, 140) > 0f)
    }
}

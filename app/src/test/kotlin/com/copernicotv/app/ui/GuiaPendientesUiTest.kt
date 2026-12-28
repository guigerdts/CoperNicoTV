package com.copernicotv.app.ui

import com.copernicotv.app.data.AsociacionVista
import com.copernicotv.core.epg.ClaseCoincidencia
import com.copernicotv.core.epg.EstadoAsociacion
import com.copernicotv.core.epg.OrigenAsociacion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GuiaPendientesUiTest {
    @Test
    fun `separa coincidencias exactas de dudosas`() {
        val exacta = asociacion(1, canalNombre = "Canal Uno", channelId = "c1", tvgId = "c1")
        val dudosa = asociacion(2, canalNombre = "Canal Dos", channelId = "otro", tvgId = "c2")
        val visibles =
            filtrarPendientes(
                pendientes = listOf(exacta, dudosa),
                clases = mapOf(1L to ClaseCoincidencia.EXACTA, 2L to ClaseCoincidencia.DUDOSA),
                consulta = "",
            )

        assertEquals(listOf(1L), visibles.exactas.map { it.id })
        assertEquals(listOf(2L), visibles.dudosas.map { it.id })
    }

    @Test
    fun `consulta vacia devuelve todas las pendientes`() {
        val pendientes =
            listOf(
                asociacion(1, canalNombre = "Canal Uno"),
                asociacion(2, canalNombre = "Canal Dos"),
            )
        val visibles = filtrarPendientes(pendientes, emptyMap(), "")

        assertEquals(2, visibles.exactas.size + visibles.dudosas.size)
    }

    @Test
    fun `filtra por nombre de canal sin distinguir mayusculas`() {
        val pendientes =
            listOf(
                asociacion(1, canalNombre = "Canal Uno"),
                asociacion(2, canalNombre = "Canal Dos"),
            )
        val visibles = filtrarPendientes(pendientes, emptyMap(), "canal uno")

        assertEquals(listOf(1L), (visibles.exactas + visibles.dudosas).map { it.id })
        assertEquals(1, visibles.exactas.size + visibles.dudosas.size)
    }

    @Test
    fun `filtra por nombre de guia, channel id y tvg id`() {
        val porGuia = asociacion(1, canalNombre = "Canal Uno", nombresGuia = listOf("señal alternativa"))
        val porChannelId = asociacion(2, canalNombre = "Canal Dos", channelId = "abc123")
        val porTvgId = asociacion(3, canalNombre = "Canal Tres", tvgId = "tvg-xyz")
        val pendientes = listOf(porGuia, porChannelId, porTvgId)

        fun visibles(texto: String): List<Long> {
            val resultado = filtrarPendientes(pendientes, emptyMap(), texto)
            return (resultado.exactas + resultado.dudosas).map { it.id }
        }

        assertEquals(listOf(1L), visibles("ALTERNATIVA"))
        assertEquals(listOf(2L), visibles("ABC"))
        assertEquals(listOf(3L), visibles("XYZ"))
    }

    @Test
    fun `sin coincidencias devuelve listas vacias`() {
        val visibles =
            filtrarPendientes(
                pendientes = listOf(asociacion(1, canalNombre = "Canal Uno")),
                clases = mapOf(1L to ClaseCoincidencia.EXACTA),
                consulta = "inexistente",
            )

        assertTrue(visibles.exactas.isEmpty())
        assertTrue(visibles.dudosas.isEmpty())
    }

    private fun asociacion(
        id: Long,
        canalNombre: String? = "Canal",
        channelId: String = "c$id",
        tvgId: String? = null,
        nombresGuia: List<String> = emptyList(),
    ): AsociacionVista =
        AsociacionVista(
            id = id,
            canalId = id,
            canalNombre = canalNombre,
            channelIdTexto = channelId,
            fuenteGuiaId = 1L,
            estado = EstadoAsociacion.SOSPECHOSA,
            origen = OrigenAsociacion.HEURISTICA,
            huellaVersion = 2,
            huellaValor = null,
            confirmadaEn = null,
            ultimaObservacion = AHORA,
            canalTvgId = tvgId,
            nombresGuia = nombresGuia,
        )

    private companion object {
        val AHORA: Instant = Instant.parse("2026-01-01T12:00:00Z")
    }
}

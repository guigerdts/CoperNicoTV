package com.copernicotv.core.epg

import kotlin.test.Test
import kotlin.test.assertEquals

class ClasificacionAsociacionesTest {
    @Test
    fun `una coincidencia unica de tvg id es exacta`() {
        val clases = mapaDe("c1" to listOf(10L))
        assertEquals(
            ClaseCoincidencia.EXACTA,
            ClasificadorAsociaciones.clasificar(10L, "c1", "c1", clases),
        )
    }

    @Test
    fun `normaliza espacios y mayusculas en tvg id y channel id`() {
        val clases = mapaDe("c1" to listOf(10L))
        assertEquals(
            ClaseCoincidencia.EXACTA,
            ClasificadorAsociaciones.clasificar(10L, " C1 ", " c1 ", clases),
        )
    }

    @Test
    fun `dudosa cuando el tvg id falta o esta vacio`() {
        val clases = mapaDe("c1" to listOf(10L))
        assertEquals(ClaseCoincidencia.DUDOSA, ClasificadorAsociaciones.clasificar(10L, null, "c1", clases))
        assertEquals(ClaseCoincidencia.DUDOSA, ClasificadorAsociaciones.clasificar(10L, "   ", "c1", clases))
    }

    @Test
    fun `dudosa cuando el tvg id no coincide con el channel id`() {
        val clases = mapaDe("c2" to listOf(10L))
        assertEquals(ClaseCoincidencia.DUDOSA, ClasificadorAsociaciones.clasificar(10L, "c2", "c1", clases))
    }

    @Test
    fun `dudosa cuando otro canal comparte el tvg id`() {
        val clases = mapaDe("c1" to listOf(10L, 20L))
        assertEquals(ClaseCoincidencia.DUDOSA, ClasificadorAsociaciones.clasificar(10L, "c1", "c1", clases))
    }

    @Test
    fun `dudosa cuando el tvg id pertenece a otro canal`() {
        val clases = mapaDe("c1" to listOf(20L))
        assertEquals(ClaseCoincidencia.DUDOSA, ClasificadorAsociaciones.clasificar(10L, "c1", "c1", clases))
    }

    @Test
    fun `agrupa por tvg id normalizado e ignora vacios`() {
        val agrupados =
            ClasificadorAsociaciones.agruparPorTvgId(
                listOf(
                    CanalAsociable(1L, "C1"),
                    CanalAsociable(2L, " c1 "),
                    CanalAsociable(3L, null),
                    CanalAsociable(4L, "  "),
                    CanalAsociable(5L, "c2"),
                ),
            )
        assertEquals(listOf(1L, 2L), agrupados["c1"])
        assertEquals(listOf(5L), agrupados["c2"])
        assertEquals(2, agrupados.size)
    }

    private fun mapaDe(vararg pares: Pair<String, List<Long>>): Map<String, List<Long>> = pares.toMap()
}

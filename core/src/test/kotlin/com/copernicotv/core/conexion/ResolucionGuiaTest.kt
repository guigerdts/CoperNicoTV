package com.copernicotv.core.conexion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** D-03: el campo vacío conserva; solo una acción explícita quita la guía. */
class ResolucionGuiaTest {
    @Test
    fun `campo vacio conserva la url guardada`() {
        assertEquals(GUARDADA, ResolucionGuia.urlEfectiva(nueva = null, guardada = GUARDADA, quitar = false))
    }

    @Test
    fun `campo con valor modifica la url guardada`() {
        assertEquals(NUEVA, ResolucionGuia.urlEfectiva(nueva = NUEVA, guardada = GUARDADA, quitar = false))
    }

    @Test
    fun `accion explicita quita la guia aunque haya url guardada`() {
        assertNull(ResolucionGuia.urlEfectiva(nueva = null, guardada = GUARDADA, quitar = true))
    }

    @Test
    fun `accion explicita prevalece sobre una url escrita`() {
        assertNull(ResolucionGuia.urlEfectiva(nueva = NUEVA, guardada = GUARDADA, quitar = true))
    }

    @Test
    fun `sin guia guardada y campo vacio no crea ninguna guia`() {
        assertNull(ResolucionGuia.urlEfectiva(nueva = null, guardada = null, quitar = false))
    }

    private companion object {
        const val GUARDADA = "https://ejemplo.invalid/guia-anterior.xml"
        const val NUEVA = "https://ejemplo.invalid/guia-nueva.xml"
    }
}

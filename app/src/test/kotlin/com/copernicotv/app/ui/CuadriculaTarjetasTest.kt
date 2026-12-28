package com.copernicotv.app.ui

import com.copernicotv.app.data.CanalBusqueda
import com.copernicotv.core.orden.ModoOrden
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regresión del cierre al buscar: la cuadrícula se arma desde la instantánea vigente (S5). */
class CuadriculaTarjetasTest {
    private fun canal(
        id: Long,
        grupo: String? = null,
    ): CanalBusqueda =
        CanalBusqueda(
            id = id,
            nombre = "Canal $id",
            esFavorito = false,
            estaOculto = false,
            grupoNombre = grupo,
        )

    @Test
    fun unaListaVaciaNoProduceFilasNiCabeceras() {
        assertTrue(filasCuadricula(ModoOrden.GRUPO, emptyList()).isEmpty())
    }

    @Test
    fun enModoGrupoSoloMarcaCabeceraAlIniciarGrupo() {
        val canales = listOf(canal(1, "Deportes"), canal(2, "Deportes"), canal(3, "Noticias"))
        val filas = filasCuadricula(ModoOrden.GRUPO, canales)
        assertEquals(listOf(true, false, true), filas.map { it.mostrarCabecera })
        assertEquals(listOf(0, 1, 2), filas.map { it.indice })
        assertEquals(canales, filas.map { it.canal })
    }

    @Test
    fun enModoGrupoUnGrupoNuloIniciaSuPropiaCabecera() {
        val canales = listOf(canal(1, null), canal(2, null), canal(3, "Deportes"))
        val filas = filasCuadricula(ModoOrden.GRUPO, canales)
        assertEquals(listOf(true, false, true), filas.map { it.mostrarCabecera })
    }

    @Test
    fun enModoOrdenNoHayCabecerasDeGrupo() {
        val canales = listOf(canal(1, "Deportes"), canal(2, "Noticias"))
        val filas = filasCuadricula(ModoOrden.NOMBRE, canales)
        assertTrue(filas.none { it.mostrarCabecera })
    }

    @Test
    fun losIndicesSiguenALaListaAunqueSeEncoja() {
        val canales = listOf(canal(7, "A"), canal(8, "A"), canal(9, "B"))
        val completa = filasCuadricula(ModoOrden.GRUPO, canales)
        val reducida = filasCuadricula(ModoOrden.GRUPO, canales.take(1))
        assertEquals(listOf(0, 1, 2), completa.map { it.indice })
        assertEquals(listOf(0), reducida.map { it.indice })
    }
}

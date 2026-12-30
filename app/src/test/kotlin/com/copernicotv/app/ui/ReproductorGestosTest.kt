package com.copernicotv.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reglas puras de los gestos y los saltos del reproductor (S18). */
class ReproductorGestosTest {
    @Test
    fun laMitadIzquierdaEsVolumenYLaDerechaBrillo() {
        assertEquals(LadoGesto.VOLUMEN, ladoGesto(10f, 400f))
        assertEquals(LadoGesto.VOLUMEN, ladoGesto(199f, 400f))
        assertEquals(LadoGesto.BRILLO, ladoGesto(200f, 400f))
        assertEquals(LadoGesto.BRILLO, ladoGesto(399f, 400f))
    }

    @Test
    fun deslizarHaciaArribaSubeElValor() {
        // Deslizar todo el alto de la pantalla recorre el rango completo.
        assertEquals(1f, valorGesto(0.5f, -500f, 1000f), 0.0001f)
        assertEquals(0.75f, valorGesto(0.5f, -250f, 1000f), 0.0001f)
    }

    @Test
    fun deslizarHaciaAbajoBajaElValor() {
        assertEquals(0f, valorGesto(0.5f, 500f, 1000f), 0.0001f)
        assertEquals(0.25f, valorGesto(0.5f, 250f, 1000f), 0.0001f)
    }

    @Test
    fun elValorQuedaSiempreEntreCeroYUno() {
        assertEquals(1f, valorGesto(0.9f, -10_000f, 1000f), 0.0001f)
        assertEquals(0f, valorGesto(0.1f, 10_000f, 1000f), 0.0001f)
    }

    @Test
    fun unAltoNoValidoConservaLimiteSinInvertir() {
        assertEquals(1f, valorGesto(1.4f, -100f, 0f), 0.0001f)
        assertEquals(0f, valorGesto(-1f, 100f, 0f), 0.0001f)
    }

    @Test
    fun elPorcentajeSeRedondeaParaElIndicador() {
        assertEquals(0, porcentajeGesto(0f))
        assertEquals(55, porcentajeGesto(0.55f))
        assertEquals(100, porcentajeGesto(1f))
    }

    @Test
    fun enVivoNoSeMuestranLosSaltosDeDiezSegundos() {
        assertFalse(mostrarSaltosReproductor(esVivo = true, puedeBuscar = true, secundariosVisibles = true))
    }

    @Test
    fun sinBusquedaOSinSecundariosTampocoSeMuestran() {
        assertFalse(mostrarSaltosReproductor(esVivo = false, puedeBuscar = false, secundariosVisibles = true))
        assertFalse(mostrarSaltosReproductor(esVivo = false, puedeBuscar = true, secundariosVisibles = false))
    }

    @Test
    fun unContenidoGrabableConSecundariosMuestraLosSaltos() {
        assertTrue(mostrarSaltosReproductor(esVivo = false, puedeBuscar = true, secundariosVisibles = true))
    }

    @Test
    fun elBrilloMinimoOscureceYElMaximoNo() {
        assertEquals(0.85f, opacidadBrillo(0f), 0.0001f)
        assertEquals(0f, opacidadBrillo(1f), 0.0001f)
        assertEquals(0.425f, opacidadBrillo(0.5f), 0.0001f)
    }
}

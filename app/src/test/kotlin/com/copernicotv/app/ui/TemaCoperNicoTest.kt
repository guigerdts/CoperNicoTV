package com.copernicotv.app.ui

import androidx.compose.ui.graphics.Color
import com.copernicotv.core.tema.PaletaTema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * S3: los esquemas Material 3 y Compose for TV salen de la misma paleta, tanto
 * en oscuro como en claro; ningún rol queda con el morado por defecto de
 * Material.
 */
class TemaCoperNicoTest {
    @Test
    fun `el esquema oscuro usa los tokens de la paleta oscura`() {
        val paleta = PaletaTema.OSCURO
        val esquema = esquemaM3(paleta, esClaro = false)
        assertEquals(Color(paleta.azul), esquema.primary)
        assertEquals(Color(paleta.sobreAzul), esquema.onPrimary)
        assertEquals(Color(paleta.fondo), esquema.background)
        assertEquals(Color(paleta.superficie), esquema.surface)
        assertEquals(Color(paleta.texto), esquema.onBackground)
        assertEquals(Color(paleta.texto), esquema.onSurface)
        assertEquals(Color(paleta.textoSecundario), esquema.onSurfaceVariant)
        assertEquals(Color(paleta.rojo), esquema.error)
        assertEquals(Color(paleta.superficieVariante), esquema.surfaceContainer)
    }

    @Test
    fun `el esquema claro usa los tokens de la paleta clara`() {
        val paleta = PaletaTema.CLARO
        val esquema = esquemaM3(paleta, esClaro = true)
        assertEquals(Color(paleta.azul), esquema.primary)
        assertEquals(Color(paleta.fondo), esquema.background)
        assertEquals(Color(paleta.superficie), esquema.surface)
        assertEquals(Color(paleta.texto), esquema.onBackground)
        assertEquals(Color(paleta.textoSecundario), esquema.onSurfaceVariant)
        assertEquals(Color(paleta.rojo), esquema.error)
    }

    @Test
    fun `el esquema de tv usa los mismos tokens`() {
        listOf(false to PaletaTema.OSCURO, true to PaletaTema.CLARO).forEach { (claro, paleta) ->
            val esquema = esquemaTv(paleta, esClaro = claro)
            assertEquals(Color(paleta.azul), esquema.primary)
            assertEquals(Color(paleta.fondo), esquema.background)
            assertEquals(Color(paleta.superficie), esquema.surface)
            assertEquals(Color(paleta.texto), esquema.onBackground)
            assertEquals(Color(paleta.textoSecundario), esquema.onSurfaceVariant)
            assertEquals(Color(paleta.rojo), esquema.error)
            assertEquals(Color(paleta.borde), esquema.border)
        }
    }

    @Test
    fun `los colores de compose conservan la paleta y el panel translucido`() {
        val oscuro = coloresDe(PaletaTema.OSCURO, esClaro = false)
        assertFalse(oscuro.esClaro)
        assertEquals(Color(PaletaTema.OSCURO.fondo), oscuro.fondo)
        assertEquals(Color(PaletaTema.OSCURO.azul), oscuro.azul)
        assertEquals(Color(PaletaTema.OSCURO.rojo), oscuro.rojo)
        val alpha = oscuro.panel.alpha
        assertTrue("alpha del panel fuera de rango: $alpha", alpha in 0.70f..0.85f)

        val claro = coloresDe(PaletaTema.CLARO, esClaro = true)
        assertTrue(claro.esClaro)
        assertEquals(Color(PaletaTema.CLARO.fondo), claro.fondo)
        assertEquals(Color(PaletaTema.CLARO.azul), claro.azul)
    }
}

package com.copernicotv.core.tema

import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * S3: la paleta del rediseño tiene una fuente única de tokens, el oscuro es el
 * tema por defecto, el claro conserva los mismos roles con contraste AA y los
 * paneles translúcidos quedan entre 70 % y 85 % de opacidad.
 */
class PaletaTemaTest {
    @Test
    fun `el tema oscuro usa los tokens aprobados`() {
        val oscuro = PaletaTema.OSCURO
        assertEquals(0xFF0A0B14, oscuro.fondo)
        assertEquals(0xFF141627, oscuro.superficie)
        assertEquals(0xFF00A8FF, oscuro.azul)
        assertEquals(0xFFFF1744, oscuro.rojo)
        assertEquals(0xFFFFFFFF, oscuro.texto)
        assertEquals(0xFFA9AEC7, oscuro.textoSecundario)
    }

    @Test
    fun `el tema oscuro es el predeterminado`() {
        assertEquals(TemaUi.OSCURO, TemaUi.POR_DEFECTO)
        assertEquals(PaletaTema.OSCURO, PaletaTema.de(TemaUi.POR_DEFECTO))
        assertEquals(PaletaTema.CLARO, PaletaTema.de(TemaUi.CLARO))
    }

    @Test
    fun `el degradado de fondo va de azul oscuro a negro`() {
        assertEquals(0xFF10213D, PaletaTema.OSCURO.degradadoInicio)
        assertEquals(0xFF000000, PaletaTema.OSCURO.degradadoFin)
        assertEquals(0xFF000000, PaletaTema.OSCURO.velo)
    }

    @Test
    fun `los paneles translucidos quedan entre 70 y 85 por ciento`() {
        listOf(PaletaTema.OSCURO, PaletaTema.CLARO).forEach { paleta ->
            val alpha = ((paleta.panel ushr 24) and 0xFF) / 255.0
            assertTrue(alpha in 0.70..0.85, "alpha de panel fuera de rango: $alpha")
        }
    }

    @Test
    fun `ambos temas mantienen contraste AA en texto y acentos`() {
        listOf("oscuro" to PaletaTema.OSCURO, "claro" to PaletaTema.CLARO).forEach { (nombre, p) ->
            assertTrue(contraste(p.texto, p.fondo) >= 4.5, "$nombre texto/fondo")
            assertTrue(contraste(p.texto, p.superficie) >= 4.5, "$nombre texto/superficie")
            assertTrue(contraste(p.texto, p.superficieVariante) >= 4.5, "$nombre texto/superficieVariante")
            assertTrue(contraste(p.textoSecundario, p.fondo) >= 4.5, "$nombre secundario/fondo")
            assertTrue(contraste(p.textoSecundario, p.superficie) >= 4.5, "$nombre secundario/superficie")
            assertTrue(contraste(p.sobreAzul, p.azul) >= 4.5, "$nombre sobreAzul/azul")
            assertTrue(contraste(p.sobreRojo, p.rojo) >= 4.5, "$nombre sobreRojo/rojo")
            assertTrue(contraste(p.rojo, p.fondo) >= 3.0, "$nombre rojo/fondo")
            assertTrue(contraste(p.azul, p.fondo) >= 3.0, "$nombre azul/fondo")
        }
    }

    private fun contraste(a: Long, b: Long): Double {
        val la = luminancia(a)
        val lb = luminancia(b)
        val claro = maxOf(la, lb)
        val oscuro = minOf(la, lb)
        return (claro + 0.05) / (oscuro + 0.05)
    }

    private fun luminancia(argb: Long): Double {
        fun canal(desplazamiento: Int): Double {
            val c = ((argb shr desplazamiento) and 0xFF) / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * canal(16) + 0.7152 * canal(8) + 0.0722 * canal(0)
    }
}

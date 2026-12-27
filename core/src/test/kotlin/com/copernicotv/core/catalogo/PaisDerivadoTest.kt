package com.copernicotv.core.catalogo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Derivación del país desde `group-title` con formato "País | Categoría"
 * (S4). El prefijo se usa solo cuando falta `tvg-country`.
 */
class PaisDerivadoTest {
    @Test
    fun `extrae el pais normalizado en mayusculas antes del primer separador`() {
        assertEquals("PERÚ", PaisDerivado.derivar("Perú | Deportes"))
        assertEquals("ESTADOS UNIDOS", PaisDerivado.derivar("Estados Unidos | Series"))
        assertEquals("R. U.", PaisDerivado.derivar("R. U. | Deportes"))
        assertEquals("MÉXICO", PaisDerivado.derivar("  méxico  | Cine"))
    }

    @Test
    fun `rechaza prefijos con emoji o simbolos`() {
        assertNull(PaisDerivado.derivar("🎬 | CINE"))
        assertNull(PaisDerivado.derivar("🎬 TV | CINE"))
        assertNull(PaisDerivado.derivar("✅ USA | NBC"))
    }

    @Test
    fun `rechaza prefijos demasiado cortos`() {
        assertNull(PaisDerivado.derivar("TV | Cine"))
        assertNull(PaisDerivado.derivar("A | B"))
    }

    @Test
    fun `rechaza valores nulos vacios o sin separador`() {
        assertNull(PaisDerivado.derivar(null))
        assertNull(PaisDerivado.derivar(""))
        assertNull(PaisDerivado.derivar("   "))
        assertNull(PaisDerivado.derivar("Deportes"))
        assertNull(PaisDerivado.derivar("Perú"))
    }

    @Test
    fun `devuelve el prefijo crudo recortado para el filtro SQL`() {
        assertEquals("Perú", PaisDerivado.prefijo("Perú | Deportes"))
        assertEquals("BRASIL", PaisDerivado.prefijo("BRASIL | ENTRETENIMIENTO "))
        assertNull(PaisDerivado.prefijo("🎬 | CINE"))
    }

    @Test
    fun `prefijosPara encuentra todos los prefijos crudos que derivan al pais`() {
        val titulos =
            listOf(
                "Perú | Deportes",
                "perú | Series",
                "PERÚ | Cine",
                "Estados Unidos | Series",
                "🎬 | CINE",
                "A | B",
            )
        assertEquals(
            listOf("Perú", "perú", "PERÚ"),
            PaisDerivado.prefijosPara("PERÚ", titulos),
        )
        assertEquals(
            listOf("Perú", "perú", "PERÚ"),
            PaisDerivado.prefijosPara("perú", titulos),
        )
        assertEquals(listOf("Estados Unidos"), PaisDerivado.prefijosPara("ESTADOS UNIDOS", titulos))
        assertEquals(emptyList(), PaisDerivado.prefijosPara("AR", titulos))
        assertEquals(emptyList(), PaisDerivado.prefijosPara(null, titulos))
    }
}

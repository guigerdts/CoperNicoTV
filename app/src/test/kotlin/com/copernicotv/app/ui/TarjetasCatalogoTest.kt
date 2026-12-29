package com.copernicotv.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regresión de S16: películas y series usan póster; canales en vivo, tarjeta compacta. */
class TarjetasCatalogoTest {
    @Test
    fun losGruposDePeliculasYSeriesUsanPoster() {
        val esperados =
            listOf(
                "⭐ TELESERIES",
                "⭐ SERIES   NETFLIX",
                "✅ VOD 720p",
                "✅ PELICULAS 480",
                "⭐ DOCUMENTALES",
                "▶️ CINE 2023",
                "Películas",
                "Estrenos",
            )
        esperados.forEach { grupo -> assertTrue(grupo, esGrupoPoster(grupo)) }
    }

    @Test
    fun losGruposEnVivoUsanTarjetaCompacta() {
        val enVivo =
            listOf(
                "🇨🇱 | CHILE EN DIRECTO",
                "🎵 |  MUSICA",
                "🎬 | PLUTO PREMIUM",
                "ALEMANIA",
                "▶️  Power Rangers",
                "✅ SAGA",
                "▶️ REALITY",
                null,
                "",
                "   ",
            )
        enVivo.forEach { grupo -> assertFalse(grupo.orEmpty(), esGrupoPoster(grupo)) }
    }

    @Test
    fun losAcentosYMayusculasNoCambianLaClasificacion() {
        assertTrue(esGrupoPoster("películas y series"))
        assertTrue(esGrupoPoster("Documentales"))
        assertFalse(esGrupoPoster("Música"))
    }
}

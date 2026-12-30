package com.copernicotv.core.progreso

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Parseo de capítulos y agrupación de series (S19). */
class EpisodioSerieTest {
    @Test
    fun `parsea SxxEyy con titulo duplicado delante`() {
        assertEquals(
            MarcaEpisodio(temporada = 1, episodio = 1),
            parsearMarcaEpisodio("Lo Que La Vida Me Robo (2013) S01 Lo Que La Vida Me Robo (2013) - S01E01 - Episodio 1"),
        )
        assertEquals(
            MarcaEpisodio(temporada = 12, episodio = 7),
            parsearMarcaEpisodio("Serie Ejemplo S12E07"),
        )
    }

    @Test
    fun `parsea SxxEyy en minusculas y con separadores`() {
        assertEquals(MarcaEpisodio(2, 3), parsearMarcaEpisodio("Show s02.e03 - Titulo"))
        assertEquals(MarcaEpisodio(2, 3), parsearMarcaEpisodio("Show S02 E03"))
        assertEquals(MarcaEpisodio(2, 3), parsearMarcaEpisodio("Show S02-E03"))
    }

    @Test
    fun `parsea la variante 01x01`() {
        assertEquals(MarcaEpisodio(1, 1), parsearMarcaEpisodio("Los 100 01x01"))
        assertEquals(MarcaEpisodio(3, 14), parsearMarcaEpisodio("Serie 03x14 - Titulo"))
    }

    @Test
    fun `no confunde canales en vivo ni resoluciones con episodios`() {
        assertEquals(MarcaEpisodio(1, 1), parsearMarcaEpisodio("Serie S01E01"))
        assertNull(parsearMarcaEpisodio("⚾ SERIE DEL CARIBE"))
        assertNull(parsearMarcaEpisodio("Canal 24x7"))
        assertNull(parsearMarcaEpisodio("Pelicula 1080x720"))
        assertNull(parsearMarcaEpisodio("Canal 720p"))
        assertNull(parsearMarcaEpisodio(""))
    }

    @Test
    fun `la clave de serie quita el marcador y el titulo duplicado`() {
        val clave =
            claveSerie(
                "Lo Que La Vida Me Robo (2013) S01 Lo Que La Vida Me Robo (2013) - S01E02 - Episodio 2",
            )
        assertEquals("lo que la vida me robo 2013", clave)
        assertEquals("los 100 2014", claveSerie("Los 100 (2014) S01 Los 100 (2014) S01E01"))
        assertEquals("serie ejemplo", claveSerie("Serie Ejemplo S12E07"))
        assertEquals("los 100", claveSerie("Los 100 01x01"))
    }

    @Test
    fun `las variantes de un mismo episodio comparten clave de serie`() {
        val sxx =
            claveSerie(
                "Lo Que La Vida Me Robo (2013) S01 Lo Que La Vida Me Robo (2013) - S01E01 - Episodio 1",
            )
        val xx = claveSerie("Lo Que La Vida Me Robo (2013) 01x01")
        assertNotNull(sxx)
        assertEquals(sxx, xx)
    }

    @Test
    fun `una pelicula o un nombre sin episodio no tiene clave de serie`() {
        assertNull(claveSerie("✅ PELICULAS 480"))
        assertNull(claveSerie("Avengers Endgame 2019"))
        assertNull(claveSerie(""))
        assertNull(claveSerie("   "))
        assertNull(claveSerie("S01E01"))
    }

    @Test
    fun `los capitulos se ordenan por temporada y episodio`() {
        val actual = MarcaEpisodio(1, 2)
        assertTrue(MarcaEpisodio(1, 1) < actual)
        assertTrue(MarcaEpisodio(2, 0) > actual)
        assertEquals(MarcaEpisodio(1, 2), MarcaEpisodio(1, 2))
    }

    @Test
    fun `el siguiente episodio es el menor posterior en la misma serie`() {
        val disponibles =
            listOf(
                MarcaEpisodio(1, 3),
                MarcaEpisodio(1, 1),
                MarcaEpisodio(2, 1),
                MarcaEpisodio(1, 2),
                MarcaEpisodio(1, 10),
            )
        assertEquals(MarcaEpisodio(1, 3), siguienteEpisodio(MarcaEpisodio(1, 2), disponibles))
        assertEquals(MarcaEpisodio(2, 1), siguienteEpisodio(MarcaEpisodio(1, 10), disponibles))
        assertNull(siguienteEpisodio(MarcaEpisodio(2, 1), disponibles))
    }

    @Test
    fun `no hay siguiente episodio sin candidatos`() {
        assertFalse(siguienteEpisodio(MarcaEpisodio(1, 1), emptyList()) != null)
        assertNull(siguienteEpisodio(MarcaEpisodio(1, 1), emptyList()))
    }
}

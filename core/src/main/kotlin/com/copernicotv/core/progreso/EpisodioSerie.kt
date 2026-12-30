package com.copernicotv.core.progreso

import java.text.Normalizer
import java.util.Locale

/**
 * Parseo de marcas de episodio y agrupación de series (S19).
 *
 * Los nombres reales de las listas llegan con variantes: `S01E01`, `s01.e01`,
 * `S01 E01`, `01x01`, y a menudo repiten el título antes del episodio
 * (`Los 100 (2014) S01 Los 100 (2014) S01E01`). La clave de serie corta en la
 * primera marca de temporada o episodio para que todas las variantes de una
 * misma serie compartan agrupación.
 */

/** Temporada y episodio de un canal. */
data class MarcaEpisodio(
    val temporada: Int,
    val episodio: Int,
) : Comparable<MarcaEpisodio> {
    override fun compareTo(other: MarcaEpisodio): Int {
        val porTemporada = temporada.compareTo(other.temporada)
        return if (porTemporada != 0) porTemporada else episodio.compareTo(other.episodio)
    }
}

private val MARCA_EPISODIO_S = Regex("(?i)(?:^|[^A-Z0-9])S(\\d{1,2})[\\s._-]*E(\\d{1,3})(?![0-9])")
private val MARCA_EPISODIO_X = Regex("(?i)(?:^|[^A-Z0-9])(\\d{1,2})X(\\d{2,3})(?![0-9])")
private val MARCA_TEMPORADA = Regex("(?i)(?:^|[^A-Z0-9])S\\d{1,2}(?![0-9])")
private val SEPARADORES = Regex("[^a-z0-9]+")

/** Temporada y episodio si el nombre contiene una marca reconocible. */
fun parsearMarcaEpisodio(nombre: String?): MarcaEpisodio? {
    val texto = nombre?.trim().orEmpty()
    if (texto.isEmpty()) return null
    MARCA_EPISODIO_S.find(texto)?.let { coincidencia ->
        return marca(coincidencia)?.takeIf { it.episodio > 0 }
    }
    MARCA_EPISODIO_X.find(texto)?.let { coincidencia ->
        return marca(coincidencia)?.takeIf { it.episodio > 0 }
    }
    return null
}

/**
 * Clave normalizada de la serie o `null` cuando el nombre no es un episodio.
 *
 * Dos episodios de la misma serie comparten clave aunque cambien el sufijo del
 * título, la variante de marca o el separador.
 */
fun claveSerie(nombre: String?): String? {
    val texto = nombre?.trim().orEmpty()
    if (texto.isEmpty() || parsearMarcaEpisodio(texto) == null) return null
    val cortes =
        listOfNotNull(
            MARCA_EPISODIO_S.find(texto)?.range?.first,
            MARCA_EPISODIO_X.find(texto)?.range?.first,
            MARCA_TEMPORADA.find(texto)?.range?.first,
        )
    val corte = cortes.minOrNull() ?: return null
    return normalizarClave(texto.substring(0, corte)).ifEmpty { null }
}

/** Siguiente episodio de la serie: el menor posterior a [actual], o `null`. */
fun siguienteEpisodio(
    actual: MarcaEpisodio,
    disponibles: List<MarcaEpisodio>,
): MarcaEpisodio? = disponibles.filter { it > actual }.minOrNull()

private fun marca(coincidencia: MatchResult): MarcaEpisodio? {
    val temporada = coincidencia.groupValues[1].toIntOrNull() ?: return null
    val episodio = coincidencia.groupValues[2].toIntOrNull() ?: return null
    return MarcaEpisodio(temporada, episodio)
}

private fun normalizarClave(texto: String): String {
    val sinAcentos =
        Normalizer
            .normalize(texto, Normalizer.Form.NFD)
            .filter { Character.getType(it.code) != Character.NON_SPACING_MARK.toInt() }
    return SEPARADORES
        .replace(sinAcentos.lowercase(Locale.ROOT), " ")
        .trim()
}

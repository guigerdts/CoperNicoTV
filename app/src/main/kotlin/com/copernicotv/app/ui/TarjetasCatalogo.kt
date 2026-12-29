package com.copernicotv.app.ui

import java.text.Normalizer
import java.util.Locale

/**
 * Palabras que identifican grupos de películas y series (S16): sus tarjetas se
 * muestran como póster con imagen grande y título debajo. El resto de grupos
 * corresponde a canales en vivo y usa la tarjeta compacta.
 */
private val PALABRAS_GRUPO_POSTER =
    listOf(
        "SERIE",
        "TELESERIE",
        "PELICULA",
        "VOD",
        "ESTRENO",
        "CINE",
        "DOCUMENTAL",
        "MOVIE",
        "RETRO",
        "ANIME",
        "KARAOKE",
    )

/** `true` cuando el nombre de grupo corresponde a películas o series (S16). */
internal fun esGrupoPoster(grupoNombre: String?): Boolean {
    val normalizado = normalizarGrupo(grupoNombre) ?: return false
    return PALABRAS_GRUPO_POSTER.any { palabra -> normalizado.contains(palabra) }
}

private fun normalizarGrupo(grupoNombre: String?): String? {
    val texto = grupoNombre?.trim().orEmpty()
    if (texto.isEmpty()) return null
    val sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    return sinAcentos.uppercase(Locale.ROOT)
}

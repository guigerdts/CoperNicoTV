package com.copernicotv.app.ui

/**
 * Medidas adaptativas de la cuadrícula de la Guía (S13).
 *
 * Se calculan en dp para mantenerlas puras y comprobables con tests: crecen con
 * la letra grande del sistema hasta un tope y la tableta usa una columna de
 * Canal y una escala horaria más anchas.
 */
internal const val ANCHO_PANTALLA_ANCHA_DP = 600f

internal const val ANCHO_CANAL_GUIA_BASE_DP = 104f
internal const val ANCHO_CANAL_GUIA_ANCHA_DP = 120f
internal const val ANCHO_CANAL_GUIA_MAX_DP = 152f
internal const val ANCHO_HORA_GUIA_BASE_DP = 144f
internal const val ANCHO_HORA_GUIA_ANCHA_DP = 168f
internal const val ALTO_FILA_GUIA_BASE_DP = 68f
internal const val ALTO_FILA_GUIA_MAX_DP = 92f
internal const val ANCHO_TEXTO_BLOQUE_GUIA_BASE_DP = 72f
internal const val ANCHO_TEXTO_BLOQUE_GUIA_MAX_DP = 108f
internal const val ESCALA_FUENTE_GUIA_MAX = 1.5f

internal fun anchoCanalGuia(
    anchoPantallaDp: Float,
    escalaFuente: Float,
): Float {
    val base =
        if (anchoPantallaDp >= ANCHO_PANTALLA_ANCHA_DP) {
            ANCHO_CANAL_GUIA_ANCHA_DP
        } else {
            ANCHO_CANAL_GUIA_BASE_DP
        }
    val escala = escalaFuente.coerceIn(1f, ESCALA_FUENTE_GUIA_MAX)
    return (base * escala).coerceIn(base, ANCHO_CANAL_GUIA_MAX_DP)
}

internal fun anchoHoraGuia(anchoPantallaDp: Float): Float =
    if (anchoPantallaDp >= ANCHO_PANTALLA_ANCHA_DP) {
        ANCHO_HORA_GUIA_ANCHA_DP
    } else {
        ANCHO_HORA_GUIA_BASE_DP
    }

internal fun altoFilaGuia(escalaFuente: Float): Float =
    (ALTO_FILA_GUIA_BASE_DP * escalaFuente.coerceIn(1f, ESCALA_FUENTE_GUIA_MAX))
        .coerceIn(ALTO_FILA_GUIA_BASE_DP, ALTO_FILA_GUIA_MAX_DP)

internal fun anchoMinimoTextoBloqueGuia(escalaFuente: Float): Float =
    (ANCHO_TEXTO_BLOQUE_GUIA_BASE_DP * escalaFuente.coerceIn(1f, ESCALA_FUENTE_GUIA_MAX))
        .coerceIn(ANCHO_TEXTO_BLOQUE_GUIA_BASE_DP, ANCHO_TEXTO_BLOQUE_GUIA_MAX_DP)

/** True si el bloque es lo bastante ancho para mostrar su texto legible. */
internal fun mostrarTextoBloqueGuia(
    anchoBloqueDp: Float,
    escalaFuente: Float,
): Boolean = anchoBloqueDp >= anchoMinimoTextoBloqueGuia(escalaFuente)

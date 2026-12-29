package com.copernicotv.app.ui

import java.util.Locale

/**
 * Iniciales visibles de un Canal sin logo (S5/S15): solo cuentan las letras, así
 * que números, paréntesis, guiones y otros signos del nombre no producen
 * iniciales como «(C». Las dos primeras palabras con letras usan su primera
 * letra; una sola palabra con letras usa sus dos primeras letras.
 */
internal fun inicialesCanal(nombre: String?): String {
    val palabras =
        nombre
            ?.trim()
            ?.split(Regex("\\s+"))
            .orEmpty()
            .map { palabra -> palabra.filter { it.isLetter() } }
            .filter { it.isNotEmpty() }
    if (palabras.isEmpty()) return "?"
    val iniciales =
        if (palabras.size == 1) {
            palabras.first().take(2)
        } else {
            palabras.take(2).map { palabra -> palabra.first() }.joinToString("")
        }
    return iniciales.uppercase(Locale.ROOT)
}

/** Progreso del programa actual entre 0 y 1; sin duración válida queda en 0. */
internal fun progresoPrograma(
    inicioMs: Long,
    finMs: Long,
    ahoraMs: Long,
): Float {
    val duracion = finMs - inicioMs
    if (duracion <= 0L) return 0f
    return ((ahoraMs - inicioMs).toDouble() / duracion.toDouble()).coerceIn(0.0, 1.0).toFloat()
}

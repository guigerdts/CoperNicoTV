package com.copernicotv.core.progreso

/**
 * Reglas puras de progreso de reproducción (S19).
 *
 * Una duración positiva identifica contenido bajo demanda (película o
 * episodio); el vivo no tiene duración conocida y queda fuera del progreso.
 */

/** Fracción reproducida a partir de la cual el contenido se considera visto. */
const val FRACCION_VISTO: Double = 0.9

/** Posición mínima para ofrecer «Continuar desde …» en lugar de empezar de cero. */
const val UMBRAL_REANUDACION_MS: Long = 10_000L

/** `true` cuando la duración permite tratar el contenido como bajo demanda. */
fun esVod(duracionMs: Long): Boolean = duracionMs > 0L

/** Avance en el rango 0..1; sin duración conocida no hay avance. */
fun fraccionAvance(
    posicionMs: Long,
    duracionMs: Long,
): Float {
    if (duracionMs <= 0L) return 0f
    val acotada = posicionMs.coerceIn(0L, duracionMs)
    return (acotada.toDouble() / duracionMs.toDouble()).toFloat().coerceIn(0f, 1f)
}

/** `true` cuando la posición alcanzó el [FRACCION_VISTO] de la duración. */
fun esVisto(
    posicionMs: Long,
    duracionMs: Long,
): Boolean = duracionMs > 0L && posicionMs * 10L >= duracionMs * 9L

/**
 * `true` cuando al volver al contenido corresponde ofrecer «Continuar desde …».
 *
 * Exige contenido bajo demanda, una posición por encima del umbral mínimo y que
 * el contenido todavía no esté visto.
 */
fun esReanudable(
    posicionMs: Long,
    duracionMs: Long,
): Boolean =
    esVod(duracionMs) &&
        posicionMs >= UMBRAL_REANUDACION_MS &&
        posicionMs < duracionMs &&
        !esVisto(posicionMs, duracionMs)

/** Posición inicial a aplicar: la guardada si se ofrece reanudar, cero si no. */
fun posicionDeReanudacion(
    posicionMs: Long,
    duracionMs: Long,
): Long = if (esReanudable(posicionMs, duracionMs)) posicionMs else 0L

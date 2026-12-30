package com.copernicotv.app.ui

import kotlin.math.roundToInt

/** Mitad de la superficie que controla cada gesto vertical (S18). */
internal enum class LadoGesto { VOLUMEN, BRILLO }

/** Lado del gesto según la coordenada horizontal [x] y el ancho disponible. */
internal fun ladoGesto(
    x: Float,
    ancho: Float,
): LadoGesto = if (x < ancho / 2f) LadoGesto.VOLUMEN else LadoGesto.BRILLO

/**
 * Valor 0..1 resultante de deslizar [deltaY] píxeles sobre [alto] píxeles.
 *
 * Deslizar hacia arriba (delta negativo) sube el valor; recorrer todo el alto
 * recorre el rango completo. Un alto no válido conserva el valor inicial
 * acotado, sin invertir el sentido.
 */
internal fun valorGesto(
    inicial: Float,
    deltaY: Float,
    alto: Float,
): Float {
    val base = inicial.coerceIn(0f, 1f)
    if (alto <= 0f) return base
    return (base - deltaY / alto).coerceIn(0f, 1f)
}

/** Porcentaje 0..100 redondeado que muestra el indicador del gesto. */
internal fun porcentajeGesto(valor: Float): Int = (valor.coerceIn(0f, 1f) * 100f).roundToInt()

/** Opacidad 0..0.85 del velo que simula el brillo solo dentro del reproductor. */
internal fun opacidadBrillo(brillo: Float): Float = (1f - brillo.coerceIn(0f, 1f)) * 0.85f

/**
 * True si el reproductor muestra los saltos de ±10 s (S18): nunca en vivo, solo
 * con búsqueda disponible y con los controles secundarios visibles.
 */
internal fun mostrarSaltosReproductor(
    esVivo: Boolean,
    puedeBuscar: Boolean,
    secundariosVisibles: Boolean,
): Boolean = !esVivo && puedeBuscar && secundariosVisibles

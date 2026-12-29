package com.copernicotv.core.epg

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Ventana horaria local de un día para la cuadrícula de la Guía (S6).
 *
 * [inicio] es la medianoche local del día y [fin] la medianoche del día
 * siguiente; la duración real puede ser 23, 24 o 25 horas según el horario de
 * verano de la zona.
 */
data class VentanaDia(
    val dia: LocalDate,
    val inicio: Instant,
    val fin: Instant,
) {
    /** Duración real de la ventana en milisegundos. */
    val duracionMs: Long
        get() = Duration.between(inicio, fin).toMillis()

    /** Marcas horarias de la ventana, una por cada hora desde [inicio]. */
    fun marcasHorarias(): List<Instant> {
        val marcas = mutableListOf<Instant>()
        var marca = inicio
        while (marca.isBefore(fin)) {
            marcas += marca
            marca = marca.plus(1, ChronoUnit.HOURS)
        }
        return marcas
    }

    /**
     * Fracción [0,1] de [instante] dentro de la ventana, o `null` si cae fuera.
     * El extremo [fin] pertenece al día siguiente y no se dibuja en este.
     */
    fun fraccionDe(instante: Instant): Float? {
        val total = duracionMs
        if (total <= 0L) return null
        val desde = Duration.between(inicio, instante).toMillis()
        if (desde < 0L || desde >= total) return null
        return (desde.toDouble() / total.toDouble()).toFloat()
    }

    /**
     * Bloque visible de un programa recortado a la ventana, o `null` si no la
     * solapa o no tiene duración positiva.
     */
    fun bloqueDe(
        inicioPrograma: Instant,
        finPrograma: Instant,
    ): BloquePrograma? {
        if (!finPrograma.isAfter(inicioPrograma)) return null
        if (!finPrograma.isAfter(inicio) || !inicioPrograma.isBefore(fin)) return null
        val total = duracionMs
        if (total <= 0L) return null
        val desde = maxOf(inicioPrograma, inicio)
        val hasta = minOf(finPrograma, fin)
        val fraccionInicio = Duration.between(inicio, desde).toMillis().toDouble() / total.toDouble()
        val fraccionFin = Duration.between(inicio, hasta).toMillis().toDouble() / total.toDouble()
        if (fraccionFin <= fraccionInicio) return null
        return BloquePrograma(
            inicioFraccion = fraccionInicio.coerceIn(0.0, 1.0).toFloat(),
            finFraccion = fraccionFin.coerceIn(0.0, 1.0).toFloat(),
        )
    }

    /** Fracción de la línea roja de «ahora», o `null` si ahora no está en el día. */
    fun fraccionAhora(ahora: Instant): Float? = fraccionDe(ahora)
}

/** Bloque de un programa ubicado dentro de la ventana visible (S6). */
data class BloquePrograma(
    val inicioFraccion: Float,
    val finFraccion: Float,
)

/** Fila filtrable de la cuadrícula horaria (S6): categoría del Canal y si es favorito. */
interface FilaConFiltros {
    val categoria: String?
    val favorito: Boolean
}

/** Ventana local de [dia] en [zona], de medianoche a medianoche. */
fun ventanaDia(
    dia: LocalDate,
    zona: ZoneId,
): VentanaDia =
    VentanaDia(
        dia = dia,
        inicio = dia.atStartOfDay(zona).toInstant(),
        fin = dia.plusDays(1).atStartOfDay(zona).toInstant(),
    )

/**
 * Filtra las filas de la cuadrícula por categoría y favoritos (S6).
 *
 * Una categoría nula o en blanco no filtra; [soloFavoritos] exige que la fila
 * sea favorita. Ambos filtros se combinan.
 */
fun <T : FilaConFiltros> filtrarCuadricula(
    filas: List<T>,
    categoriaSeleccionada: String?,
    soloFavoritos: Boolean,
): List<T> {
    val categoria = categoriaSeleccionada?.takeIf { it.isNotBlank() }
    return filas.filter { fila ->
        val coincideCategoria = categoria == null || fila.categoria == categoria
        val coincideFavorito = !soloFavoritos || fila.favorito
        coincideCategoria && coincideFavorito
    }
}

/** Categorías distintas no vacías de las filas, ordenadas sin distinguir mayúsculas (S6). */
fun <T : FilaConFiltros> categoriasCuadricula(filas: List<T>): List<String> =
    filas
        .mapNotNull { it.categoria?.takeIf(String::isNotBlank) }
        .distinct()
        .sortedWith(compareBy({ it.lowercase(Locale.ROOT) }, { it }))

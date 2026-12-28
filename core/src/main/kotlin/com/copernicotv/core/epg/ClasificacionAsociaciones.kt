package com.copernicotv.core.epg

import java.util.Locale

/** Tipo de coincidencia de una Asociación pendiente para resolución en lote (S10). */
enum class ClaseCoincidencia {
    /** El `tvg-id` del Canal coincide exactamente con el `channel id` y es único. */
    EXACTA,

    /** Cualquier otra pendiente: sin `tvg-id`, distinto o ambiguo. */
    DUDOSA,
}

/**
 * Clasificación pura de Asociaciones pendientes (S10).
 *
 * Una coincidencia es exacta cuando el `tvg-id` del Canal coincide con el
 * `channel id` de la guía (normalizados con trim y minúsculas) y ese `tvg-id`
 * identifica a un único Canal del catálogo: el mismo de la Asociación. Es la
 * misma regla de unicidad que usa [HeuristicaAsociacionEpg], de modo que
 * «Confirmar todas» solo incluye coincidencias inequívocas.
 */
object ClasificadorAsociaciones {
    /** Normaliza un `tvg-id` o `channel id` como lo hace la heurística. */
    fun normalizarTvgId(valor: String?): String? =
        valor?.trim()?.takeIf { it.isNotEmpty() }?.lowercase(Locale.ROOT)

    /** Agrupa los Canales del catálogo por `tvg-id` normalizado, ignorando vacíos. */
    fun agruparPorTvgId(canales: List<CanalAsociable>): Map<String, List<Long>> =
        canales
            .mapNotNull { canal -> normalizarTvgId(canal.tvgId)?.let { clave -> clave to canal.id } }
            .groupBy({ it.first }, { it.second })

    /** Clasifica una Asociación pendiente a partir de los Canales agrupados por `tvg-id`. */
    fun clasificar(
        canalId: Long,
        canalTvgId: String?,
        channelIdTexto: String,
        canalesPorTvgId: Map<String, List<Long>>,
    ): ClaseCoincidencia {
        val claveCanal = normalizarTvgId(canalTvgId) ?: return ClaseCoincidencia.DUDOSA
        val claveGuia = normalizarTvgId(channelIdTexto) ?: return ClaseCoincidencia.DUDOSA
        if (claveCanal != claveGuia) return ClaseCoincidencia.DUDOSA
        val duenos = canalesPorTvgId[claveCanal] ?: return ClaseCoincidencia.DUDOSA
        return if (duenos.size == 1 && duenos.single() == canalId) {
            ClaseCoincidencia.EXACTA
        } else {
            ClaseCoincidencia.DUDOSA
        }
    }
}

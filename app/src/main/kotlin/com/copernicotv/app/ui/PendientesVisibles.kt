package com.copernicotv.app.ui

import com.copernicotv.app.data.AsociacionVista
import com.copernicotv.core.epg.ClaseCoincidencia
import java.util.Locale

/** Pendientes visibles ya separadas en coincidencias exactas y dudosas (S10). */
data class PendientesVisibles(
    val exactas: List<AsociacionVista>,
    val dudosas: List<AsociacionVista>,
)

/**
 * Filtra las pendientes por texto y las separa por tipo de coincidencia.
 *
 * Una pendiente sin clasificación se trata como dudosa: así nunca entra por
 * accidente en «Confirmar todas», que solo considera coincidencias exactas.
 */
internal fun filtrarPendientes(
    pendientes: List<AsociacionVista>,
    clases: Map<Long, ClaseCoincidencia>,
    consulta: String,
): PendientesVisibles {
    val aguja = consulta.trim().lowercase(Locale.ROOT)
    val visibles = pendientes.filter { asociacion -> coincide(asociacion, aguja) }
    val (exactas, dudosas) = visibles.partition { clases[it.id] == ClaseCoincidencia.EXACTA }
    return PendientesVisibles(exactas = exactas, dudosas = dudosas)
}

private fun coincide(
    asociacion: AsociacionVista,
    aguja: String,
): Boolean {
    if (aguja.isEmpty()) return true
    val campos =
        listOfNotNull(asociacion.canalNombre, asociacion.channelIdTexto, asociacion.canalTvgId) +
            asociacion.nombresGuia
    return campos.any { valor -> valor.lowercase(Locale.ROOT).contains(aguja) }
}

/** Nombre de guía legible: las señales persistidas están normalizadas en minúsculas. */
internal fun nombreGuiaVisible(nombre: String): String =
    nombre
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .joinToString(" ") { palabra -> palabra.replaceFirstChar { letra -> letra.titlecase(Locale.ROOT) } }

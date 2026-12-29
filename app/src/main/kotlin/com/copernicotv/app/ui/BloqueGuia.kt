package com.copernicotv.app.ui

import com.copernicotv.app.data.ProgramaGuia
import com.copernicotv.core.epg.BloquePrograma
import com.copernicotv.core.epg.VentanaDia
import java.text.Normalizer
import java.time.Instant
import java.util.Locale

/**
 * Bloque visible de la cuadrícula de la Guía (S15).
 *
 * Agrupa programas consecutivos con el mismo título para que los microprogramas
 * repetidos de una fuente (1-13 min cada uno) no dejen la fila llena de bloques
 * vacíos. El ancla conserva el programa real que se abre al tocar el bloque.
 */
internal data class BloqueGuia(
    val ancla: ProgramaGuia,
    val inicio: Instant,
    val fin: Instant,
    val bloque: BloquePrograma,
)

/** Título comparable: sin tildes, sin mayúsculas y sin espacios sobrantes. */
internal fun normalizarTituloGuia(titulo: String): String {
    val descompuesto = Normalizer.normalize(titulo.trim(), Normalizer.Form.NFD)
    return descompuesto.replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
}

/**
 * Agrupa programas por título normalizado cuando son consecutivos o se solapan
 * (la fuente emite a veces filas duplicadas), y recorta cada grupo a la ventana
 * del día.
 *
 * El ancla es el programa en curso en `ahora`; si ninguno lo está, el primero
 * del grupo. Así la ficha abierta al tocar coincide con el programa vigente.
 */
internal fun agruparBloquesGuia(
    programas: List<ProgramaGuia>,
    ventana: VentanaDia,
    ahora: Instant,
): List<BloqueGuia> {
    val ordenados = programas.sortedWith(compareBy({ it.inicio }, { it.fin }))
    val grupos = mutableListOf<MutableList<ProgramaGuia>>()
    for (programa in ordenados) {
        val grupo = grupos.lastOrNull()
        if (grupo != null && continuaGrupoGuia(grupo.last(), programa)) {
            grupo.add(programa)
        } else {
            grupos.add(mutableListOf(programa))
        }
    }
    return grupos.mapNotNull { grupo ->
        val inicio = grupo.minOf { it.inicio }
        val fin = grupo.maxOf { it.fin }
        val bloque = ventana.bloqueDe(inicio, fin) ?: return@mapNotNull null
        val ancla =
            grupo.firstOrNull { !it.inicio.isAfter(ahora) && ahora.isBefore(it.fin) }
                ?: grupo.first()
        BloqueGuia(ancla = ancla, inicio = inicio, fin = fin, bloque = bloque)
    }
}

private fun mismoTituloGuia(
    uno: ProgramaGuia,
    otro: ProgramaGuia,
): Boolean = normalizarTituloGuia(uno.titulo) == normalizarTituloGuia(otro.titulo)

/** Un programa continúa el grupo si repite título y es consecutivo o se solapa. */
private fun continuaGrupoGuia(
    ultimo: ProgramaGuia,
    programa: ProgramaGuia,
): Boolean = mismoTituloGuia(ultimo, programa) && !programa.inicio.isAfter(ultimo.fin)

/**
 * Corrimiento en px del texto dentro de un bloque para que su título siga
 * visible cuando el inicio del bloque quedó a la izquierda del viewport (S15).
 *
 * Sin bloque bajo el borde izquierdo visible devuelve 0.
 */
internal fun desplazamientoTituloBloque(
    inicioBloquePx: Float,
    finBloquePx: Float,
    scrollPx: Int,
): Float {
    val visible = scrollPx.toFloat()
    if (visible <= inicioBloquePx || visible >= finBloquePx) return 0f
    return visible - inicioBloquePx
}

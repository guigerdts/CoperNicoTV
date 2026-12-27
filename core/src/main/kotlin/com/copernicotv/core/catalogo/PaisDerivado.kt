package com.copernicotv.core.catalogo

/**
 * Deriva el país de un `group-title` con formato "País | Categoría" (S4).
 *
 * Se usa solo cuando el Canal no tiene `tvg-country`. El prefijo debe tener al
 * menos tres caracteres y contener únicamente letras, espacios o puntos; la
 * lista de países y el filtro usan la misma derivación para no divergir.
 */
object PaisDerivado {
    private const val SEPARADOR = '|'
    private const val LONGITUD_MINIMA = 3

    /** País normalizado en mayúsculas, o nulo si el título no lo declara. */
    fun derivar(groupTitle: String?): String? = prefijo(groupTitle)?.uppercase()

    /** Prefijo crudo del país (recortado) si cumple la regla de formato. */
    fun prefijo(groupTitle: String?): String? {
        if (groupTitle.isNullOrBlank() || !groupTitle.contains(SEPARADOR)) return null
        val prefijo = groupTitle.substringBefore(SEPARADOR).trim()
        return prefijo.takeIf(::esPrefijoValido)
    }

    /**
     * Prefijos crudos de los `group-title` que derivan al país indicado.
     *
     * El filtro SQL compara estos prefijos textualmente, sin depender de
     * `lower()` para caracteres acentuados.
     */
    fun prefijosPara(
        pais: String?,
        groupTitles: Iterable<String>,
    ): List<String> {
        val objetivo = pais?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        return groupTitles
            .mapNotNull { groupTitle ->
                val prefijo = prefijo(groupTitle) ?: return@mapNotNull null
                if (derivar(groupTitle).equals(objetivo, ignoreCase = true)) prefijo else null
            }
            .distinct()
    }

    /** True si el prefijo cumple la regla de país. */
    fun esPrefijoValido(prefijo: String): Boolean =
        prefijo.length >= LONGITUD_MINIMA && prefijo.all(::esCaracterPermitido)

    private fun esCaracterPermitido(caracter: Char): Boolean =
        caracter in 'A'..'Z' ||
            caracter in 'a'..'z' ||
            caracter in 'À'..'ÿ' ||
            caracter in 'Ā'..'ž' ||
            caracter == ' ' ||
            caracter == '.'
}

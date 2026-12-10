package com.copernicotv.core.conexion

/**
 * Decide la URL EPG efectiva al editar una conexión (D-03).
 *
 * Un campo vacío significa «conservar», nunca «borrar». La eliminación solo
 * ocurre cuando la UI lo pide explícitamente [quitar].
 */
object ResolucionGuia {
    fun urlEfectiva(
        nueva: String?,
        guardada: String?,
        quitar: Boolean,
    ): String? =
        when {
            quitar -> null
            nueva != null -> nueva
            else -> guardada
        }
}

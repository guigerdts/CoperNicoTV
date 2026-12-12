package com.copernicotv.app.data

import com.copernicotv.core.conexion.ConexionXtream
import java.net.URI
import java.net.URISyntaxException

/**
 * Política común de redirecciones para la sonda y el importador M3U.
 *
 * `HttpURLConnection` sigue redirecciones automáticamente hacia cualquier
 * destino, incluido uno con credenciales en la autoridad. La sonda ya lo
 * impedía; el importador debe aplicar la misma validación para que probar y
 * descargar no puedan terminar en destinos distintos.
 */
object RedireccionesHttp {
    const val MAX_REDIRECCIONES: Int = 3

    /** Resuelve `Location` contra [origen] y devuelve el destino seguro, o null. */
    fun destinoSeguro(
        origen: String,
        ubicacion: String?,
    ): String? {
        if (ubicacion.isNullOrBlank()) return null
        val resuelta =
            try {
                URI(origen).resolve(ubicacion).toString()
            } catch (_: IllegalArgumentException) {
                return null
            } catch (_: URISyntaxException) {
                return null
            }
        return ConexionXtream.validarDestinoHttp(resuelta)
    }
}

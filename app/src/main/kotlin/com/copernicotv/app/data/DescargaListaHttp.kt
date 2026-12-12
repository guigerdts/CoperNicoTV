package com.copernicotv.app.data

import com.copernicotv.core.m3u.ImportadorM3U
import com.copernicotv.core.m3u.LimitesParserM3U
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** Códigos de error de la descarga HTTP (compartidos con el diagnóstico). */
internal const val ERROR_SIN_CONEXION = "sin_conexion"
internal const val ERROR_TIMEOUT = "timeout"
internal const val ERROR_HTTP_4XX = "http_4xx"
internal const val ERROR_DNS = "dns_no_resuelto"
internal const val ERROR_CONEXION_RECHAZADA = "conexion_rechazada"
internal const val ERROR_BLOQUEO_HTTP = "bloqueo_http"
internal const val ERROR_HTTP_5XX = "http_5xx"

/**
 * Descarga HTTP de una Lista M3U. Mantiene la misma política de redirecciones
 * que [SondaConexion]: no las sigue automáticamente y valida cada destino antes
 * de continuar, para que probar y descargar no puedan terminar en sitios
 * distintos.
 */
internal class DescargaListaHttp(
    private val tiempos: TiemposHttp = TiemposHttp(),
    private val verificaCleartext: VerificacionCleartext = VerificacionCleartext(::politicaCleartextPermitida),
    private val abrirConexion: (String) -> HttpURLConnection? = {
        URL(it).openConnection() as? HttpURLConnection
    },
) {
    fun descargar(
        url: String,
        alFase: (FaseImportacion) -> Unit,
        avance: AvanceImportacion,
        activo: () -> Unit,
    ): Descarga {
        val inicio = System.currentTimeMillis()
        alFase(FaseImportacion.CONECTANDO)
        var destino = url
        for (salto in 0..RedireccionesHttp.MAX_REDIRECCIONES) {
            when (val intento = intentar(destino, salto, inicio, alFase, avance, activo)) {
                is Intento.Final -> return intento.descarga
                is Intento.Seguir -> destino = intento.url
            }
        }
        return fallo(ERROR_SIN_CONEXION)
    }

    private fun intentar(
        destino: String,
        salto: Int,
        inicio: Long,
        alFase: (FaseImportacion) -> Unit,
        avance: AvanceImportacion,
        activo: () -> Unit,
    ): Intento {
        if (destino.startsWith("http://", ignoreCase = true) &&
            !verificaCleartext.permitido(URL(destino).host)
        ) {
            return Intento.Final(fallo(ERROR_BLOQUEO_HTTP))
        }
        val conexion = abrirConexion(destino) ?: return Intento.Final(fallo(ERROR_SIN_CONEXION))
        conexion.connectTimeout = tiempos.conexionMs
        conexion.readTimeout = tiempos.lecturaMs
        conexion.requestMethod = "GET"
        conexion.instanceFollowRedirects = false
        return try {
            when (val codigo = conexion.responseCode) {
                in 200..299 -> descargarCuerpo(conexion, codigo, inicio, alFase, avance, activo)
                in 300..399 -> seguir(destino, salto, conexion)
                in 400..499 -> Intento.Final(fallo(ERROR_HTTP_4XX, codigo))
                in 500..599 -> Intento.Final(fallo(ERROR_HTTP_5XX, codigo))
                else -> Intento.Final(fallo(ERROR_SIN_CONEXION))
            }
        } catch (_: SocketTimeoutException) {
            Intento.Final(
                Descarga.Fallo(
                    ERROR_TIMEOUT,
                    DiagnosticoImportacion(
                        tiempoDescargaMs = System.currentTimeMillis() - inicio,
                        motivo = ERROR_TIMEOUT,
                    ),
                ),
            )
        } catch (_: UnknownHostException) {
            Intento.Final(fallo(ERROR_DNS))
        } catch (_: ConnectException) {
            Intento.Final(fallo(ERROR_CONEXION_RECHAZADA))
        } catch (_: IOException) {
            Intento.Final(fallo(ERROR_SIN_CONEXION))
        } finally {
            conexion.disconnect()
        }
    }

    private fun descargarCuerpo(
        conexion: HttpURLConnection,
        codigo: Int,
        inicio: Long,
        alFase: (FaseImportacion) -> Unit,
        avance: AvanceImportacion,
        activo: () -> Unit,
    ): Intento {
        alFase(FaseImportacion.DESCARGANDO)
        val tipoContenido = conexion.contentType
        conexion.inputStream.use { entrada ->
            val contada = InputStreamContado(entrada)
            avance.bytesProveedor = { contada.contados }
            val lectura =
                ImportadorM3U.leerDeclaraciones(
                    contada,
                    LimitesParserM3U(),
                ) { total ->
                    activo()
                    avance.ticEntrada(total)
                }
            return Intento.Final(
                Descarga.Ok(
                    lectura,
                    DiagnosticoImportacion(
                        codigoHttp = codigo,
                        tipoContenido = tipoContenido,
                        bytesDescargados = contada.contados,
                        tiempoDescargaMs = System.currentTimeMillis() - inicio,
                    ),
                ),
            )
        }
    }

    private fun seguir(
        destino: String,
        salto: Int,
        conexion: HttpURLConnection,
    ): Intento {
        val seguro = RedireccionesHttp.destinoSeguro(destino, conexion.getHeaderField("Location"))
        return if (seguro == null || salto == RedireccionesHttp.MAX_REDIRECCIONES) {
            Intento.Final(fallo(ERROR_SIN_CONEXION))
        } else {
            Intento.Seguir(seguro)
        }
    }

    private fun fallo(
        codigo: String,
        codigoHttp: Int? = null,
    ): Descarga.Fallo = Descarga.Fallo(codigo, DiagnosticoImportacion(codigoHttp = codigoHttp, motivo = codigo))

    private sealed interface Intento {
        data class Final(val descarga: Descarga) : Intento

        data class Seguir(val url: String) : Intento
    }
}

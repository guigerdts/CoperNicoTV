package com.copernicotv.core.reconstruccion

import com.copernicotv.core.conexion.DatosConexionXtream

/** Formato detectado de un registro de entrada. */
enum class FormatoRegistro {
    PANEL,
    URL,
    M3U,
    XMLTV,
    LOG,
    DESCONOCIDO,
}

/** Procedencia trazable de cada resultado. */
data class ProcedenciaReconstruccion(
    val archivo: String,
    val linea: Int,
    val registro: Int,
) {
    fun describir(): String = "$archivo:$linea#$registro"
}

/** Registro crudo leído de un TXT, con su procedencia y formato detectado. */
data class RegistroCrudo(
    val texto: String,
    val procedencia: ProcedenciaReconstruccion,
    val formato: FormatoRegistro,
)

/** Candidato de conexión reconstruido. Los secretos se redactan en `toString`. */
data class CandidatoReconstruido(
    val nombre: String,
    val servidor: String,
    val puerto: Int?,
    val protocolo: com.copernicotv.core.conexion.ProtocoloConexion,
    val usuario: String,
    val contrasena: String,
    val formatoSalida: com.copernicotv.core.conexion.FormatoSalidaXtream,
    val urlGuia: String? = null,
    val procedencia: ProcedenciaReconstruccion? = null,
    val completo: Boolean = true,
    val problemas: List<String> = emptyList(),
) {
    override fun toString(): String =
        "CandidatoReconstruido(nombre=$nombre, servidor=$servidor, puerto=$puerto, " +
            "protocolo=$protocolo, usuario=${redactar(usuario)}, contrasena=***, " +
            "formatoSalida=$formatoSalida, completo=$completo, problemas=$problemas)"

    fun aDatos(): DatosConexionXtream =
        DatosConexionXtream(
            nombre = nombre,
            servidor = servidor,
            puerto = puerto,
            protocolo = protocolo,
            usuario = usuario,
            contrasena = contrasena,
            formatoSalida = formatoSalida,
            urlGuia = urlGuia,
        )

    private fun redactar(valor: String): String = if (valor.isEmpty()) "" else valor.take(1) + "***"
}

/** Plan resultante del análisis, sin tocar ninguna conexión existente. */
data class PlanReconstruccion(
    val registros: Int,
    val formatos: Map<String, Int>,
    val candidatos: List<CandidatoReconstruido>,
    val duplicados: List<String>,
    val correlaciones: List<String>,
)

/**
 * Fuente preparada para el flujo de importación existente.
 *
 * `requiereConfirmacion` es siempre `true`: el módulo nunca incorpora una
 * conexión al catálogo de producción por sí mismo.
 */
data class PreparacionImportable(
    val datos: DatosConexionXtream,
    val urlPlayerApi: String?,
    val urlLista: String?,
    val urlGuia: String?,
    val requiereConfirmacion: Boolean = true,
    val errores: List<String> = emptyList(),
) {
    override fun toString(): String =
        "PreparacionImportable(datos=$datos, urlPlayerApi=${urlPlayerApi?.let { "presente" } ?: "ausente"}, " +
            "urlLista=${urlLista?.let { "presente" } ?: "ausente"}, " +
            "urlGuia=${urlGuia?.let { "presente" } ?: "ausente"}, " +
            "requiereConfirmacion=$requiereConfirmacion, errores=$errores)"
}

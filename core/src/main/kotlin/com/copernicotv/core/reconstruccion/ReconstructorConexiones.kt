package com.copernicotv.core.reconstruccion

import com.copernicotv.core.conexion.ConexionXtream
import com.copernicotv.core.conexion.DatosConexionXtream
import com.copernicotv.core.conexion.FormatoSalidaXtream
import com.copernicotv.core.conexion.ProtocoloConexion
import java.net.URI
import java.net.URLDecoder

/**
 * Reconstruye candidatos de conexión a partir de registros desorganizados.
 *
 * Reglas deliberadas:
 * - Los campos solo se combinan dentro del MISMO registro. Nunca se fusionan
 *   credenciales de registros distintos aunque compartan dominio.
 * - No se inventan canales ni endpoints: solo se usan las rutas estándar de
 *   [ConexionXtream].
 * - El resultado es un plan. Ninguna conexión se persiste ni se activa.
 */
object ReconstructorConexiones {
    private val ETIQUETA_SERVIDOR = listOf("servidor", "dns", "host", "dominio", "portal")
    private val ETIQUETA_PUERTO = listOf("puerto", "port")
    private val ETIQUETA_PROTOCOLO = listOf("protocolo", "scheme", "http")
    private val ETIQUETA_USUARIO = listOf("usuario", "user", "username")
    private val ETIQUETA_CONTRASENA = listOf("contrase", "password", "pass")
    private val ETIQUETA_FORMATO = listOf("formato", "format", "output", "salida")
    private val ETIQUETA_GUIA = listOf("xmltv", "guia", "epg")

    fun reconstruir(
        registros: List<RegistroCrudo>,
        nombreBase: String = "Reconstruida",
    ): PlanReconstruccion {
        val formatos = HashMap<String, Int>()
        registros.forEach { formatos[it.formato.name] = (formatos[it.formato.name] ?: 0) + 1 }

        val vistos = HashSet<String>()
        val candidatos = ArrayList<CandidatoReconstruido>()
        val duplicados = ArrayList<String>()
        registros.forEachIndexed { indice, registro ->
            val candidato =
                when (registro.formato) {
                    FormatoRegistro.PANEL -> desdePanel(registro, nombreBase, indice)
                    FormatoRegistro.URL -> desdeUrl(registro, nombreBase, indice)
                    else -> null
                } ?: return@forEachIndexed
            // La contraseña distingue variantes de un mismo servidor/usuario:
            // dos registros con distinta clave no son duplicados, y jamás se
            // fusionan. Incluirla evita descartar variantes reales.
            val clave =
                listOf(
                    candidato.servidor,
                    candidato.puerto?.toString().orEmpty(),
                    candidato.usuario,
                    candidato.contrasena,
                    candidato.formatoSalida.valor,
                ).joinToString("|")
            if (!vistos.add(clave)) {
                duplicados += "duplicado de ${candidato.procedencia?.describir() ?: "?"}"
                return@forEachIndexed
            }
            candidatos += candidato
        }
        return PlanReconstruccion(
            registros = registros.size,
            formatos = formatos,
            candidatos = candidatos,
            duplicados = duplicados,
            correlaciones = correlaciones(candidatos),
        )
    }

    @Suppress("CyclomaticComplexMethod") // mapeo explícito de etiquetas: legibilidad sobre compactación
    private fun desdePanel(
        registro: RegistroCrudo,
        nombreBase: String,
        indice: Int,
    ): CandidatoReconstruido? {
        var servidor: String? = null
        var puerto: Int? = null
        var protocolo = ProtocoloConexion.HTTP
        var usuario: String? = null
        var contrasena: String? = null
        var formato = FormatoSalidaXtream.M3U8
        var guia: String? = null
        registro.texto.lineSequence().forEach { linea ->
            val partes = linea.split("→", limit = 2)
            if (partes.size != 2) return@forEach
            val etiqueta = partes[0].trim(' ', '┋', '│', '·', '-').lowercase()
            val valor = partes[1].trim()
            if (valor.isEmpty() || valor.startsWith("***")) return@forEach
            when {
                etiqueta.containsAny(ETIQUETA_SERVIDOR) && servidor == null -> servidor = valor.substringBefore("/")
                etiqueta.containsAny(ETIQUETA_PUERTO) && puerto == null -> valor.filter { it.isDigit() }.toIntOrNull()?.let { puerto = it }
                etiqueta.containsAny(ETIQUETA_PROTOCOLO) ->
                    protocolo =
                        if ("https" in valor) ProtocoloConexion.HTTPS else ProtocoloConexion.HTTP
                etiqueta.containsAny(ETIQUETA_USUARIO) && usuario == null -> usuario = valor
                etiqueta.containsAny(ETIQUETA_CONTRASENA) && contrasena == null -> contrasena = valor
                etiqueta.containsAny(ETIQUETA_FORMATO) -> FormatoSalidaXtream.desdeValor(valor)?.let { formato = it }
                etiqueta.containsAny(ETIQUETA_GUIA) && guia == null -> guia = valor
            }
        }
        return construir(
            nombre = "$nombreBase ${indice + 1}",
            servidor = servidor,
            puerto = puerto,
            protocolo = protocolo,
            usuario = usuario,
            contrasena = contrasena,
            formato = formato,
            guia = guia,
            procedencia = registro.procedencia,
        )
    }

    private fun desdeUrl(
        registro: RegistroCrudo,
        nombreBase: String,
        indice: Int,
    ): CandidatoReconstruido? {
        val uri = runCatching { URI.create(registro.texto.trim()) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        val parametros = HashMap<String, String>()
        uri.rawQuery?.split("&")?.forEach { par ->
            val partes = par.split("=", limit = 2)
            if (partes.size != 2) return@forEach
            val clave = runCatching { URLDecoder.decode(partes[0], "UTF-8") }.getOrDefault(partes[0]).lowercase()
            val valor = runCatching { URLDecoder.decode(partes[1], "UTF-8") }.getOrDefault(partes[1])
            parametros[clave] = valor
        }
        val guia = uri.path?.takeIf { it.contains("xmltv.php") }?.let { registro.texto.trim() }
        return construir(
            nombre = "$nombreBase URL ${indice + 1}",
            servidor = host,
            puerto = if (uri.port > 0) uri.port else null,
            protocolo = ProtocoloConexion.desdeEsquema(uri.scheme) ?: ProtocoloConexion.HTTP,
            usuario = parametros["username"] ?: parametros["usuario"],
            contrasena = parametros["password"] ?: parametros["pass"],
            formato = FormatoSalidaXtream.desdeValor(parametros["output"]) ?: FormatoSalidaXtream.M3U8,
            guia = guia,
            procedencia = registro.procedencia,
        )
    }

    private fun construir(
        nombre: String,
        servidor: String?,
        puerto: Int?,
        protocolo: ProtocoloConexion,
        usuario: String?,
        contrasena: String?,
        formato: FormatoSalidaXtream,
        guia: String?,
        procedencia: ProcedenciaReconstruccion?,
    ): CandidatoReconstruido? {
        if (servidor.isNullOrBlank() || usuario.isNullOrBlank() || contrasena.isNullOrBlank()) return null
        val datos =
            DatosConexionXtream(
                nombre = nombre,
                servidor = servidor,
                puerto = puerto,
                protocolo = protocolo,
                usuario = usuario,
                contrasena = contrasena,
                formatoSalida = formato,
                urlGuia = guia,
            )
        val errores = ConexionXtream.validar(datos).map { it.codigo.codigo }
        return CandidatoReconstruido(
            nombre = nombre,
            servidor = servidor,
            puerto = puerto,
            protocolo = protocolo,
            usuario = usuario,
            contrasena = contrasena,
            formatoSalida = formato,
            urlGuia = guia,
            procedencia = procedencia,
            completo = errores.isEmpty(),
            problemas = errores,
        )
    }

    private fun correlaciones(candidatos: List<CandidatoReconstruido>): List<String> {
        val porServidor = candidatos.groupBy { it.servidor }
        return porServidor.filter { it.value.size > 1 }.map { (servidor, grupo) ->
            "$servidor: ${grupo.size} registros comparten servidor; credenciales NO fusionadas (procedencia distinta)"
        }
    }

    private fun String.containsAny(etiquetas: List<String>): Boolean = etiquetas.any { contains(it) }
}

/** Prepara una fuente para el importador existente, exigiendo confirmación. */
object PreparadorImportable {
    fun preparar(candidato: CandidatoReconstruido): PreparacionImportable {
        val datos = candidato.aDatos()
        val errores = ArrayList(candidato.problemas)
        if (errores.isNotEmpty()) {
            return PreparacionImportable(datos, null, null, null, true, errores)
        }
        val api = ConexionXtream.urlPlayerApi(datos)
        val lista = ConexionXtream.urlLista(datos)
        val guia = ConexionXtream.urlGuiaEfectiva(datos)
        if (api == null || lista == null) errores += "conexion_url_no_construible"
        return PreparacionImportable(datos, api, lista, guia, true, errores)
    }
}

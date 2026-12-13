package com.copernicotv.core.reconstruccion

import java.net.URI

/** Analizador tolerante de TXT desorganizados, sin modificar el original. */
object AnalizadorTxt {
    private const val URL_HTTP = "http://"
    private const val URL_HTTPS = "https://"

    fun detectar(texto: String): FormatoRegistro {
        val cabeza = texto.take(8192)
        if (cabeza.contains("#EXTM3U") || cabeza.contains("#EXTINF")) return FormatoRegistro.M3U
        val recortado = cabeza.trimStart()
        if (recortado.startsWith("<?xml") || recortado.take(512).contains("<tv")) return FormatoRegistro.XMLTV
        if (texto.contains('╭') || texto.contains('→')) return FormatoRegistro.PANEL
        if (texto.contains(URL_HTTP) || texto.contains(URL_HTTPS)) return FormatoRegistro.URL
        if (texto.contains("logcat", ignoreCase = true)) return FormatoRegistro.LOG
        return FormatoRegistro.DESCONOCIDO
    }

    /** Extrae bloques `╭ … ╰` y líneas con URL, con procedencia línea/registro. */
    fun analizar(
        texto: String,
        archivo: String,
    ): List<RegistroCrudo> {
        val formato = detectar(texto)
        if (formato == FormatoRegistro.M3U || formato == FormatoRegistro.XMLTV) {
            return listOf(
                RegistroCrudo(
                    texto = texto,
                    procedencia = ProcedenciaReconstruccion(archivo, 1, 1),
                    formato = formato,
                ),
            )
        }
        val bloques = extraerBloques(texto, archivo)
        if (bloques.isNotEmpty()) return bloques
        val urls = extraerUrls(texto, archivo)
        if (urls.isNotEmpty()) return urls
        return listOf(
            RegistroCrudo(
                texto = texto.take(4000),
                procedencia = ProcedenciaReconstruccion(archivo, 1, 1),
                formato = formato,
            ),
        )
    }

    private fun extraerBloques(
        texto: String,
        archivo: String,
    ): List<RegistroCrudo> {
        val salida = ArrayList<RegistroCrudo>()
        val actual = StringBuilder()
        var inicio = 1
        var registro = 0
        texto.lineSequence().forEachIndexed { indice, linea ->
            when {
                linea.contains('╭') -> {
                    actual.setLength(0)
                    actual.appendLine(linea)
                    inicio = indice + 1
                }
                actual.isNotEmpty() -> {
                    actual.appendLine(linea)
                    if (linea.contains('╰')) {
                        registro++
                        salida +=
                            RegistroCrudo(
                                texto = actual.toString(),
                                procedencia = ProcedenciaReconstruccion(archivo, inicio, registro),
                                formato = FormatoRegistro.PANEL,
                            )
                        actual.setLength(0)
                    }
                }
            }
        }
        return salida
    }

    private fun extraerUrls(
        texto: String,
        archivo: String,
    ): List<RegistroCrudo> {
        val salida = ArrayList<RegistroCrudo>()
        texto.lineSequence().forEachIndexed { indice, linea ->
            linea.split(Regex("\\s+"))
                .map { it.trim(',', ';', ')', '(', '"', '\'') }
                .filter { it.startsWith(URL_HTTP, ignoreCase = true) || it.startsWith(URL_HTTPS, ignoreCase = true) }
                .forEach { token ->
                    val uri = runCatching { URI.create(token) }.getOrNull()
                    if (uri?.host.isNullOrBlank()) return@forEach
                    salida +=
                        RegistroCrudo(
                            texto = token,
                            procedencia = ProcedenciaReconstruccion(archivo, indice + 1, salida.size + 1),
                            formato = FormatoRegistro.URL,
                        )
                }
        }
        return salida
    }
}

package com.copernicotv.app.data

import android.util.LruCache
import com.copernicotv.app.crypto.ClavesApp
import com.copernicotv.app.crypto.ClavesDatos
import com.copernicotv.core.crypto.CifradoAes
import com.copernicotv.core.crypto.ResultadoDescifrado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Carrega bajo demanda el logo de un Canal (S4/S5).
 *
 * La URL vive cifrada en la base; se descifra en memoria, se descarga una sola
 * vez por URL y se cachea. Nunca se registra la URL ni el contenido. Cualquier
 * fallo devuelve `null` para que la tarjeta muestre las iniciales sobre el
 * degradado.
 */
class CargadorLogo(
    private val leerLogo: suspend (Long) -> ByteArray?,
    private val descifrarUrl: (ByteArray) -> String?,
    private val descargar: suspend (String) -> ByteArray?,
) {
    private val cache =
        object : LruCache<String, ByteArray>(TAMANO_CACHE_BYTES) {
            override fun sizeOf(
                key: String,
                value: ByteArray,
            ): Int = value.size.coerceAtLeast(1)
        }

    suspend fun cargar(canalId: Long): ByteArray? {
        val cifrado = leerLogo(canalId) ?: return null
        val url = descifrarUrl(cifrado) ?: return null
        cache.get(url)?.let { return it.takeIf { bytes -> bytes.isNotEmpty() } }
        val bytes = descargar(url)?.takeIf { datos -> datos.isNotEmpty() }
        // El arreglo vacío marca el fallo para no repetir la descarga.
        cache.put(url, bytes ?: ByteArray(0))
        return bytes
    }

    private companion object {
        const val TAMANO_CACHE_BYTES = 8 * 1024 * 1024
    }
}

/** Descifra la URL del logo de un Canal; `null` si no es http/https. */
internal fun descifrarUrlLogo(
    cifrado: ByteArray,
    claves: ClavesApp,
    clavesDatos: ClavesDatos,
): String? {
    val resultado =
        CifradoAes.descifrarSobre(
            claves.claveAes,
            clavesDatos.clave(),
            CifradoAes.aad("Canal", "logo_url_cifrada"),
            cifrado,
        )
    val url = (resultado as? ResultadoDescifrado.Ok)?.bytes?.toString(Charsets.UTF_8)?.trim() ?: return null
    return url.takeIf { it.startsWith("http://") || it.startsWith("https://") }
}

/** Descarga acotada de un logo por HTTP/HTTPS; cualquier fallo es `null`. */
internal suspend fun descargarLogoHttp(url: String): ByteArray? =
    withContext(Dispatchers.IO) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return@withContext null
        val conexion =
            try {
                URL(url).openConnection() as? HttpURLConnection
            } catch (_: IOException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } ?: return@withContext null
        try {
            conexion.connectTimeout = TIMEOUT_CONEXION_MS
            conexion.readTimeout = TIMEOUT_LECTURA_MS
            conexion.instanceFollowRedirects = true
            if (conexion.responseCode !in 200..299) return@withContext null
            conexion.inputStream.use { entrada -> leerAcotado(entrada) }
        } catch (_: IOException) {
            null
        } finally {
            conexion.disconnect()
        }
    }

private fun leerAcotado(entrada: java.io.InputStream): ByteArray? {
    val salida = ByteArrayOutputStream()
    val buffer = ByteArray(BUFFER_BYTES)
    var total = 0
    while (true) {
        val leidos = entrada.read(buffer)
        if (leidos < 0) break
        total += leidos
        if (total > TAMANO_MAXIMO_BYTES) return null
        salida.write(buffer, 0, leidos)
    }
    return salida.toByteArray()
}

private const val TIMEOUT_CONEXION_MS = 8_000
private const val TIMEOUT_LECTURA_MS = 8_000
private const val BUFFER_BYTES = 16 * 1024
private const val TAMANO_MAXIMO_BYTES = 1024 * 1024

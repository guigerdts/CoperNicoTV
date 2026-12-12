package com.copernicotv.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** La descarga termina en el primer resultado final; no reintenta ni repite fases. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DescargaListaHttpTest {
    @Test
    fun `un resultado 404 termina la descarga en un solo intento`() {
        var peticiones = 0
        val descarga =
            DescargaListaHttp(
                verificaCleartext = VerificacionCleartext { true },
                abrirConexion = {
                    peticiones++
                    ConexionFalsa(codigo = 404)
                },
            )
        val resultado =
            descarga.descargar(
                "http://proveedor.test/lista.m3u",
                {},
                AvanceImportacion(),
            ) {}
        assertTrue(resultado is Descarga.Fallo)
        assertEquals(ERROR_HTTP_4XX, (resultado as Descarga.Fallo).codigo)
        assertEquals(1, peticiones)
    }

    @Test
    fun `una redireccion valida se sigue una sola vez`() {
        val cola =
            ArrayDeque(
                listOf(
                    ConexionFalsa(codigo = 302, ubicacion = "http://proveedor.test/final"),
                    ConexionFalsa(
                        codigo = 200,
                        cuerpo = "#EXTM3U\n#EXTINF:-1 tvg-id=\"c1\",Canal\nhttp://stream.test/c1.m3u8\n",
                    ),
                ),
            )
        var peticiones = 0
        val descarga =
            DescargaListaHttp(
                verificaCleartext = VerificacionCleartext { true },
                abrirConexion = {
                    peticiones++
                    cola.removeFirst()
                },
            )
        val resultado =
            descarga.descargar(
                "http://proveedor.test/inicio",
                {},
                AvanceImportacion(),
            ) {}
        assertTrue(resultado is Descarga.Ok)
        assertEquals(2, peticiones)
        assertEquals(1, (resultado as Descarga.Ok).lectura.declaraciones.size)
    }

    private class ConexionFalsa(
        private val codigo: Int,
        private val ubicacion: String? = null,
        cuerpo: String = "",
    ) : HttpURLConnection(URL("http://proveedor.test/")) {
        private val cuerpoBytes = cuerpo.toByteArray(Charsets.UTF_8)

        override fun connect() = Unit

        override fun disconnect() = Unit

        override fun usingProxy(): Boolean = false

        override fun getResponseCode(): Int = codigo

        override fun getHeaderField(name: String?): String? = if (name == "Location") ubicacion else null

        override fun getContentType(): String? = "audio/x-mpegurl"

        override fun getInputStream(): InputStream = ByteArrayInputStream(cuerpoBytes)
    }
}

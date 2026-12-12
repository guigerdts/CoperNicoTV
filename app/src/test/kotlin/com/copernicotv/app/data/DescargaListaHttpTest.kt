package com.copernicotv.app.data

import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress

/** La descarga termina en el primer resultado final; no reintenta ni repite fases. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DescargaListaHttpTest {
    @Test
    fun `un resultado 404 termina la descarga en un solo intento`() {
        var peticiones = 0
        val servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/") { intercambio ->
            peticiones++
            intercambio.sendResponseHeaders(404, -1)
            intercambio.close()
        }
        servidor.start()
        try {
            val puerto = servidor.address.port
            val resultado =
                DescargaListaHttp().descargar(
                    "http://127.0.0.1:$puerto/lista.m3u",
                    {},
                    AvanceImportacion(),
                ) {}
            assertTrue(resultado is Descarga.Fallo)
            assertEquals(ERROR_HTTP_4XX, (resultado as Descarga.Fallo).codigo)
            assertEquals(1, peticiones)
        } finally {
            servidor.stop(0)
        }
    }

    @Test
    fun `una redireccion valida se sigue una sola vez`() {
        var peticiones = 0
        val servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/inicio") { intercambio ->
            peticiones++
            intercambio.responseHeaders.set("Location", "/final")
            intercambio.sendResponseHeaders(302, -1)
            intercambio.close()
        }
        servidor.createContext("/final") { intercambio ->
            peticiones++
            intercambio.responseHeaders.set("Content-Type", "audio/x-mpegurl")
            val cuerpo = "#EXTM3U\n#EXTINF:-1 tvg-id=\"c1\",Canal\nhttp://stream.test/c1.m3u8\n".toByteArray()
            intercambio.sendResponseHeaders(200, cuerpo.size.toLong())
            intercambio.responseBody.use { it.write(cuerpo) }
        }
        servidor.start()
        try {
            val puerto = servidor.address.port
            val resultado =
                DescargaListaHttp().descargar(
                    "http://127.0.0.1:$puerto/inicio",
                    {},
                    AvanceImportacion(),
                ) {}
            assertTrue(resultado is Descarga.Ok)
            assertEquals(2, peticiones)
        } finally {
            servidor.stop(0)
        }
    }
}

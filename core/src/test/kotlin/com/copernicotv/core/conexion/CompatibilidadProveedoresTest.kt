package com.copernicotv.core.conexion

import com.copernicotv.core.m3u.ParserM3U
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Fixtures sintéticos que reproducen la estructura de los archivos del usuario:
 * Xtream con `get.php`/`xmltv.php` y M3U con `#EXTM3U`/`#EXTINF`.
 */
class CompatibilidadProveedoresTest {
    @Test
    fun `url de lista xtream usa get php con type y output codificados`() {
        val datos =
            DatosConexionXtream(
                nombre = "Proveedor",
                servidor = "proveedor.test:8080",
                puerto = null,
                protocolo = ProtocoloConexion.HTTP,
                usuario = "user+one",
                contrasena = "p@ss word",
                formatoSalida = FormatoSalidaXtream.M3U8,
            )
        val url = checkNotNull(ConexionXtream.urlLista(datos))
        assertTrue(url.startsWith("http://proveedor.test:8080/get.php?"))
        assertTrue("username=user%2Bone" in url)
        assertTrue("password=p%40ss+word" in url)
        assertTrue("type=m3u_plus" in url)
        assertTrue("output=m3u8" in url)
    }

    @Test
    fun `url de guia xtream usa xmltv php`() {
        val datos =
            DatosConexionXtream(
                nombre = "Proveedor",
                servidor = "proveedor.test",
                puerto = 8080,
                protocolo = ProtocoloConexion.HTTP,
                usuario = "user",
                contrasena = "pass",
                formatoSalida = FormatoSalidaXtream.TS,
            )
        val url = checkNotNull(ConexionXtream.urlGuia(datos))
        assertTrue(url.startsWith("http://proveedor.test:8080/xmltv.php?username=user&password=pass"))
        assertTrue(checkNotNull(ConexionXtream.urlLista(datos)).endsWith("output=ts"))
    }

    @Test
    fun `parser admite cabecera con url-tvg y multiples extinf con atributos`() {
        val m3u =
            """
            #EXTM3U url-tvg="http://guia.test/xmltv.php"
            #EXTINF:-1 tvg-id="canal.uno" tvg-name="Canal Uno" tvg-logo="" group-title="Noticias",Canal Uno
            http://stream.test/uno.m3u8
            #EXTINF:-1 tvg-id="canal.dos" group-title="Deportes",Canal Dos
            http://stream.test/dos.ts
            """.trimIndent()
        val resultado = ParserM3U.parsear(m3u)
        assertEquals(2, resultado.entradas.size)
        assertEquals("canal.uno", resultado.entradas[0].tvgId)
        assertEquals("Noticias", resultado.entradas[0].groupTitle)
        assertEquals("Canal Dos", resultado.entradas[1].nombre)
        assertEquals("http://guia.test/xmltv.php", resultado.urlGuia)
    }

    @Test
    fun `respuesta html de error no produce entradas ni guia`() {
        val html = "<html><body>404 Not Found</body></html>"
        val resultado = ParserM3U.parsear(html)
        assertTrue(resultado.entradas.isEmpty())
        assertEquals(null, resultado.urlGuia)
        assertNotNull(resultado.diagnosticos)
    }
}

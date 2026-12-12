package com.copernicotv.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Política común de redirecciones entre sonda e importador. */
class RedireccionesHttpTest {
    @Test
    fun `acepta redireccion relativa dentro del mismo host`() {
        val destino = RedireccionesHttp.destinoSeguro("http://proveedor.test:8080/get.php?token=abc", "/lista.m3u8")
        assertEquals("http://proveedor.test:8080/lista.m3u8", destino)
    }

    @Test
    fun `acepta redireccion absoluta http`() {
        val destino = RedireccionesHttp.destinoSeguro("http://proveedor.test/lista", "http://cdn.test/lista.m3u8")
        assertEquals("http://cdn.test/lista.m3u8", destino)
    }

    @Test
    fun `rechaza credenciales embebidas en la autoridad`() {
        val destino = RedireccionesHttp.destinoSeguro("http://proveedor.test/lista", "http://user:pass@cdn.test/lista")
        assertNull(destino)
    }

    @Test
    fun `rechaza esquema distinto de http o https`() {
        assertNull(RedireccionesHttp.destinoSeguro("http://proveedor.test/lista", "ftp://cdn.test/lista"))
    }

    @Test
    fun `rechaza ubicacion ausente`() {
        assertNull(RedireccionesHttp.destinoSeguro("http://proveedor.test/lista", null))
    }

    @Test
    fun `un origen malformado no lanza excepcion`() {
        assertNull(RedireccionesHttp.destinoSeguro("http://exa mple.test/lista", "/lista.m3u8"))
    }
}

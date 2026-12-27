package com.copernicotv.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Los códigos de error de la guía son estables para diagnóstico, pero la UI
 * debe mostrar una causa clara en español, nunca el código crudo ni una URL.
 */
class MensajesErrorGuiaTest {
    private val codigos =
        listOf(
            "timeout",
            "sin_conexion",
            "dns_no_resuelto",
            "conexion_rechazada",
            "http_4xx",
            "http_5xx",
            "bloqueo_http",
            "esquema_no_admitido",
            "sin_url",
            "guia_vacia",
            "sin_programas",
            "raiz_invalida",
            "xml_malformado",
            "eof_abrupto",
            "encoding_invalido",
            "lectura",
            "configuracion",
            "importacion_fallida",
            "guia_carga_fallida",
            "guia_asociacion_fallida",
            "codigo_desconocido",
        )

    @Test
    fun `cada codigo conocido y desconocido produce un mensaje claro en espanol`() {
        for (codigo in codigos) {
            val mensaje = MensajesErrorGuia.mensaje(codigo)
            assertTrue("El mensaje de $codigo no debe estar vacío", mensaje.isNotBlank())
            assertNotEquals("No debe mostrar el código crudo de $codigo", codigo, mensaje)
            assertFalse("El mensaje de $codigo no debe contener una URL", mensaje.contains("http://"))
            assertFalse("El mensaje de $codigo no debe contener una URL", mensaje.contains("https://"))
        }
    }

    @Test
    fun `los errores frecuentes explican la causa concreta`() {
        assertTrue(MensajesErrorGuia.mensaje("timeout").contains("no respondió a tiempo"))
        assertTrue(MensajesErrorGuia.mensaje("sin_conexion").contains("conexión"))
        assertTrue(MensajesErrorGuia.mensaje("http_4xx").contains("HTTP 4xx"))
        assertTrue(MensajesErrorGuia.mensaje("bloqueo_http").contains("HTTPS"))
        assertTrue(MensajesErrorGuia.mensaje("esquema_no_admitido").contains("http"))
        assertTrue(MensajesErrorGuia.mensaje("raiz_invalida").contains("XMLTV"))
        assertTrue(MensajesErrorGuia.mensaje("sin_programas").contains("programas"))
        assertTrue(MensajesErrorGuia.mensaje("importacion_fallida").contains("guía"))
    }
}

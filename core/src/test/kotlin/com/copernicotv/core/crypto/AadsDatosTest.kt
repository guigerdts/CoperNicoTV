package com.copernicotv.core.crypto

import java.nio.charset.StandardCharsets
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Convención única de AAD y compatibilidad con los BLOB ya escritos por beta.5. */
class AadsDatosTest {
    private val clave = SecretKeySpec(ByteArray(32) { (it + 1).toByte() }, "AES")

    @Test
    fun `la ubicacion de lista materializada desde una conexion se lee con su aad real`() {
        val sobre = CifradoAes.cifrarDatos(clave, AadsDatos.CONEXION_URL_LISTA, URL_LISTA.toByteArray(StandardCharsets.UTF_8))

        val resultado = CifradoAes.descifrarSobreConAads(clave, clave, AadsDatos.LECTURA_UBICACION_LISTA, sobre)

        assertEquals(URL_LISTA, texto(resultado))
    }

    @Test
    fun `la ubicacion de una lista manual sigue legible con el aad historico`() {
        val sobre = CifradoAes.cifrarDatos(clave, AadsDatos.LISTA_UBICACION, URL_LISTA.toByteArray(StandardCharsets.UTF_8))

        val resultado = CifradoAes.descifrarSobreConAads(clave, clave, AadsDatos.LECTURA_UBICACION_LISTA, sobre)

        assertEquals(URL_LISTA, texto(resultado))
    }

    @Test
    fun `la url de guia materializada desde una conexion se lee con su aad real`() {
        val sobre = CifradoAes.cifrarDatos(clave, AadsDatos.CONEXION_URL_GUIA, URL_GUIA.toByteArray(StandardCharsets.UTF_8))

        val resultado = CifradoAes.descifrarSobreConAads(clave, clave, AadsDatos.LECTURA_URL_FUENTE_GUIA, sobre)

        assertEquals(URL_GUIA, texto(resultado))
    }

    @Test
    fun `la url de una guia manual sigue legible con el aad historico`() {
        val sobre = CifradoAes.cifrarDatos(clave, AadsDatos.FUENTE_GUIA_URL, URL_GUIA.toByteArray(StandardCharsets.UTF_8))

        val resultado = CifradoAes.descifrarSobreConAads(clave, clave, AadsDatos.LECTURA_URL_FUENTE_GUIA, sobre)

        assertEquals(URL_GUIA, texto(resultado))
    }

    @Test
    fun `un sobre sellado con otro aad no se abre por la lista de candidatos`() {
        val sobre = CifradoAes.cifrarDatos(clave, AadsDatos.CONEXION_PASSWORD, URL_LISTA.toByteArray(StandardCharsets.UTF_8))

        val resultado = CifradoAes.descifrarSobreConAads(clave, clave, AadsDatos.LECTURA_UBICACION_LISTA, sobre)

        assertTrue(resultado is ResultadoDescifrado.Fallo)
    }

    @Test
    fun `la convencion centralizada conserva los valores historicos`() {
        assertEquals("Conexion.url_lista_cifrada", AadsDatos.CONEXION_URL_LISTA)
        assertEquals("Conexion.url_guia_cifrada", AadsDatos.CONEXION_URL_GUIA)
        assertEquals("Conexion.password_cifrada", AadsDatos.CONEXION_PASSWORD)
        assertEquals("Lista.ubicacion_cifrada", AadsDatos.LISTA_UBICACION)
        assertEquals("FuenteGuia.urlCifrada", AadsDatos.FUENTE_GUIA_URL)
        assertTrue(AadsDatos.CONEXION_URL_LISTA in AadsDatos.LECTURA_UBICACION_LISTA)
        assertTrue(AadsDatos.LISTA_UBICACION in AadsDatos.LECTURA_UBICACION_LISTA)
        assertTrue(AadsDatos.CONEXION_URL_GUIA in AadsDatos.LECTURA_URL_FUENTE_GUIA)
        assertTrue(AadsDatos.FUENTE_GUIA_URL in AadsDatos.LECTURA_URL_FUENTE_GUIA)
    }

    private fun texto(resultado: ResultadoDescifrado): String = (resultado as ResultadoDescifrado.Ok).bytes.toString(StandardCharsets.UTF_8)

    private companion object {
        const val URL_LISTA = "https://ejemplo.invalid/lista.m3u8"
        const val URL_GUIA = "https://ejemplo.invalid/guia.xml"
    }
}

package com.copernicotv.app.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * S4/S5: logos del catálogo bajo demanda. La URL descifrada se cachea por
 * canal/URL; un fallo de descifrado o descarga devuelve nulo para que la
 * tarjeta muestre las iniciales, y las descargas de una misma URL se reutilizan.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CargadorLogoTest {
    @Test
    fun `descarga una vez por URL y reutiliza la cache entre canales`() {
        runBlocking {
            var descargas = 0
            val cargador =
                CargadorLogo(
                    leerLogo = { id -> byteArrayOf(id.toByte()) },
                    descifrarUrl = { bytes -> "https://cdn.ejemplo/${bytes[0]}" },
                    descargar = { url ->
                        descargas++
                        "imagen:$url".encodeToByteArray()
                    },
                )
            val primera = cargador.cargar(1)
            val segunda = cargador.cargar(1)
            val tercero = cargador.cargar(2)
            assertArrayEquals("imagen:https://cdn.ejemplo/1".encodeToByteArray(), primera)
            assertArrayEquals(primera, segunda)
            assertArrayEquals("imagen:https://cdn.ejemplo/2".encodeToByteArray(), tercero)
            assertEquals(2, descargas)
        }
    }

    @Test
    fun `canal sin logo cifrado o con url ilegible devuelve nulo sin descargar`() {
        runBlocking {
            var descargas = 0
            val sinLogo =
                CargadorLogo(
                    leerLogo = { null },
                    descifrarUrl = { "https://cdn.ejemplo" },
                    descargar = {
                        descargas++
                        byteArrayOf(1)
                    },
                )
            val urlIlegible =
                CargadorLogo(
                    leerLogo = { byteArrayOf(1) },
                    descifrarUrl = { null },
                    descargar = {
                        descargas++
                        byteArrayOf(1)
                    },
                )
            assertNull(sinLogo.cargar(1))
            assertNull(urlIlegible.cargar(1))
            assertEquals(0, descargas)
        }
    }

    @Test
    fun `un fallo de descarga devuelve nulo y no se reintenta en cada tarjeta`() {
        runBlocking {
            var descargas = 0
            val cargador =
                CargadorLogo(
                    leerLogo = { byteArrayOf(1) },
                    descifrarUrl = { "https://cdn.ejemplo/rota" },
                    descargar = {
                        descargas++
                        null
                    },
                )
            assertNull(cargador.cargar(1))
            assertNull(cargador.cargar(1))
            assertEquals(1, descargas)
        }
    }

    @Test
    fun `una descarga vacia se trata como logo ausente`() {
        runBlocking {
            val cargador =
                CargadorLogo(
                    leerLogo = { byteArrayOf(1) },
                    descifrarUrl = { "https://cdn.ejemplo/vacia" },
                    descargar = { ByteArray(0) },
                )
            assertNull(cargador.cargar(1))
        }
    }
}

package com.copernicotv.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.copernicotv.app.crypto.AlmacenClaveDatos
import com.copernicotv.app.crypto.ClavesApp
import com.copernicotv.app.crypto.ClavesDatos
import com.copernicotv.app.crypto.ClavesOperativas
import com.copernicotv.app.data.GuardiaArranqueIndiceHmac
import com.copernicotv.app.data.IndiceHmacRepositorio
import com.copernicotv.app.data.ReconstructorIndiceHmac
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.CanalEntity
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.core.crypto.CifradoAes
import com.copernicotv.core.crypto.HmacUrl
import com.copernicotv.core.crypto.ResultadoDescifrado
import com.copernicotv.core.hmac.FaseIndiceHmac
import com.copernicotv.core.hmac.ResultadoTransicion
import com.copernicotv.core.identity.CampoUrl
import com.copernicotv.core.identity.CanonicalizadorUrl
import com.copernicotv.core.identity.ResultadoCanonizacion
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * Cierre físico de H-01 en un entorno AISLADO.
 *
 * Se ejecuta en un paquetedistinto (`applicationIdSuffix = .h01isolated`),
 * por lo que Keystore, directorio de archivos y base de datos son exclusivos:
 * beta.8 y su alias oficial no se tocan. Los datos son sintéticos y las
 * credenciales, ficticias. Se recorre la misma guardia y el mismo
 * reconstructor que usa `CoperNicoApplication.onCreate`.
 */
@RunWith(AndroidJUnit4::class)
class H01AisladoFisicoTest {
    private val ahora: Instant = Instant.parse("2026-01-01T00:00:00Z")
    private val url = "http://h01.ejemplo.test/stream/canal.m3u8"

    /** Doble de claves: permite provocar la ausencia sin tocar Keystore real. */
    private class ClavesPruebaH01 : ClavesApp {
        override val claveAes: SecretKey = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
        private val candado = Any()
        private val hmac = HashMap<Int, SecretKey>()

        override fun contieneClaveHmac(g: Int): Boolean = synchronized(candado) { hmac.containsKey(g) }

        override fun claveHmac(g: Int): SecretKey? = synchronized(candado) { hmac[g] }

        override fun crearClaveHmac(g: Int): SecretKey =
            synchronized(candado) {
                hmac.getOrPut(g) { SecretKeySpec(ByteArray(32) { (it * 3 + g).toByte() }, "HmacSHA256") }
            }

        fun ausentar(g: Int) {
            synchronized(candado) { hmac.remove(g) }
        }
    }

    private class AlmacenPruebaH01 : AlmacenClaveDatos {
        private var sobre: ByteArray? = null

        override fun leer(): ByteArray? = sobre?.copyOf()

        override fun guardar(sobre: ByteArray) {
            this.sobre = sobre.copyOf()
        }
    }

    private fun abrir(contexto: Context): AppDatabase =
        Room
            .databaseBuilder(contexto, AppDatabase::class.java, "h01-aislado.db")
            .allowMainThreadQueries()
            .build()

    @Test
    fun `perdida de clave detectable recuperacion y persistencia sin tocar datos`() =
        runBlocking {
            val contexto = ApplicationProvider.getApplicationContext<Context>()
            val claves = ClavesPruebaH01()
            val clavesDatos = ClavesDatos(claves, AlmacenPruebaH01())
            val operativas = ClavesOperativas()

            // 1 y 2: creación y lectura normal con clave de prueba.
            var db = abrir(contexto)
            var indice = IndiceHmacRepositorio(db, claves, operativas)
            val sello = indice.inicializarLegitimamente(ahora)
            assertTrue(sello is com.copernicotv.core.hmac.SelloIndiceHmac.Disponible)
            val canonica = CanonicalizadorUrl.canonizar(url, CampoUrl.CANAL_URL_STREAM) as ResultadoCanonizacion.Ok
            val sobreV1 =
                HmacUrl.calcularSobre(
                    clave = operativas.hmacOperativa(claves.crearClaveHmac(1)),
                    generacion = 1,
                    campo = CampoUrl.CANAL_URL_STREAM,
                    clase = canonica.clase,
                    urlCanonica = canonica.urlCanonica,
                    versionCanonica = 1,
                ).toByteArray(Charsets.UTF_8)
            val cifrado =
                CifradoAes.cifrar(
                    claves.claveAes,
                    CifradoAes.aad("Canal", "url_stream_cifrada"),
                    url.toByteArray(Charsets.UTF_8),
                )
            val fuenteId =
                db.fuenteDao().insertar(
                    FuenteEntity(
                        nombre = "H01 sintética",
                        estado = "activa",
                        usarIntervaloGlobal = true,
                        creadoEn = ahora,
                        actualizadoEn = ahora,
                    ),
                )
            val canalId =
                db.canalDao().insertar(
                    CanalEntity(
                        fuenteId = fuenteId,
                        nombre = "Canal sintético H01",
                        urlStreamCifrada = cifrado,
                        urlStreamHmac = sobreV1,
                        claveDerivable = true,
                        creadoEn = ahora,
                        actualizadoEn = ahora,
                    ),
                )
            val descifrado =
                CifradoAes.descifrar(
                    clavesDatos.clave(),
                    CifradoAes.aad("Canal", "url_stream_cifrada"),
                    requireNotNull(db.canalDao().porId(canalId)) { "el canal sembrado debe existir" }.urlStreamCifrada,
                )
            assertTrue(descifrado is ResultadoDescifrado.Ok)
            assertEquals(url, String((descifrado as ResultadoDescifrado.Ok).bytes, Charsets.UTF_8))

            // 3 y 4: indisponibilidad controlada y detección por la guardia real.
            claves.ausentar(1)
            val guardia = GuardiaArranqueIndiceHmac(indice)
            assertEquals(
                GuardiaArranqueIndiceHmac.ResultadoArranque.PerdidaDetectada,
                guardia.evaluar(ahora),
            )
            assertEquals(FaseIndiceHmac.RECUPERACION_PENDIENTE, indice.estado(ahora).fase)

            // 6, 7 y 8: los datos cifrados siguen ahí; no se fabrican URLs vacías
            // ni se eliminan registros.
            val fila = requireNotNull(db.canalDao().porId(canalId)) { "el canal sembrado debe existir" }
            assertEquals(canalId, fila.id)
            assertTrue(fila.urlStreamCifrada.isNotEmpty())
            assertArrayEquals(sobreV1, fila.urlStreamHmac)

            // 5: transición y reconstrucción con la ruta productiva.
            assertTrue(indice.iniciarReconstruccion(2, ahora) is ResultadoTransicion.Ok)
            val reconstructor =
                ReconstructorIndiceHmac(
                    db,
                    indice,
                    claves,
                    clavesDatos,
                    operativas,
                    com.copernicotv.app.data.ReconstruccionValorHmac(indice, claves, clavesDatos),
                )
            val resultado = reconstructor.reconstruir(ahora)
            assertTrue(resultado is com.copernicotv.app.data.ResultadoReconstruccion.Ok)
            val estado = (resultado as com.copernicotv.app.data.ResultadoReconstruccion.Ok).estado
            assertEquals(FaseIndiceHmac.OPERATIVO, estado.fase)
            assertEquals("hmac:v2", estado.versionActiva)
            assertEquals(0L, estado.filasPendientes)
            val reconstruida = requireNotNull(db.canalDao().porId(canalId)) { "el canal reconstruido debe existir" }
            assertFalse(reconstruida.urlStreamHmac.contentEquals(sobreV1))

            // 9: reintento controlado: una segunda pasada se rechaza sin escribir.
            assertTrue(reconstructor.reconstruir(ahora) is com.copernicotv.app.data.ResultadoReconstruccion.Rechazada)

            // 10 y 11: persistencia tras cerrar y reabrir la BD aislada.
            db.close()
            db = abrir(contexto)
            indice = IndiceHmacRepositorio(db, claves, operativas)
            assertEquals(FaseIndiceHmac.OPERATIVO, indice.estado(ahora).fase)
            assertEquals("hmac:v2", indice.estado(ahora).versionActiva)
            val persistida = requireNotNull(db.canalDao().porId(canalId)) { "el canal debe persistir tras reabrir" }
            assertTrue(persistida.urlStreamCifrada.isNotEmpty())
            val despues =
                CifradoAes.descifrar(
                    clavesDatos.clave(),
                    CifradoAes.aad("Canal", "url_stream_cifrada"),
                    persistida.urlStreamCifrada,
                )
            assertTrue(despues is ResultadoDescifrado.Ok)
            assertEquals(url, String((despues as ResultadoDescifrado.Ok).bytes, Charsets.UTF_8))
            db.close()
        }
}

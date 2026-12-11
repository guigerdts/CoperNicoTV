package com.copernicotv.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.copernicotv.app.AlmacenClaveDatosEnMemoria
import com.copernicotv.app.ClavesEnMemoria
import com.copernicotv.app.crypto.ClavesDatos
import com.copernicotv.app.crypto.ClavesOperativas
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.app.data.db.entities.FuenteGuiaEntity
import com.copernicotv.app.data.db.entities.ListaEntity
import com.copernicotv.core.crypto.AadsDatos
import com.copernicotv.core.crypto.CifradoAes
import com.copernicotv.core.crypto.HmacUrl
import com.copernicotv.core.hmac.FaseIndiceHmac
import com.copernicotv.core.hmac.GeneracionHmac
import com.copernicotv.core.hmac.MotivoHmacPendiente
import com.copernicotv.core.hmac.ResultadoTransicion
import com.copernicotv.core.identity.CampoUrl
import com.copernicotv.core.identity.CanonicalizadorUrl
import com.copernicotv.core.identity.ResultadoCanonizacion
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * H-01 y M-01 sobre la reconstrucción del índice HMAC.
 *
 * Los BLOB se sellan con los AAD reales de cada entidad, incluidos los que
 * produce una conexión (`Conexion.*`) y los históricos de `Lista`/`FuenteGuia`.
 * Ningún fallo de descifrado se convierte en URL vacía: la fila queda pendiente
 * y su sobre persistido permanece intacto.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReconstructorIndiceHmacGuiaTest {
    private lateinit var db: AppDatabase
    private lateinit var indice: IndiceHmacRepositorio
    private lateinit var reconstructor: ReconstructorIndiceHmac
    private val claves = ClavesEnMemoria()
    private val clavesDatos = ClavesDatos(claves, AlmacenClaveDatosEnMemoria())
    private val operativas = ClavesOperativas()
    private val ahora: Instant = Instant.parse("2026-01-01T00:00:00Z")

    @Before
    fun abrir() {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        indice = IndiceHmacRepositorio(db, claves, operativas)
        reconstructor =
            ReconstructorIndiceHmac(
                db,
                indice,
                claves,
                clavesDatos,
                operativas,
                ReconstruccionValorHmac(indice, claves, clavesDatos),
            )
    }

    @After
    fun cerrar() {
        db.close()
    }

    @Test
    fun `el disparador de arranque reconstruye tras detectar perdida de clave`() =
        runBlocking {
            val fuenteId = insertarFuente()
            val listaId =
                insertarLista(
                    fuenteId,
                    URL_LISTA,
                    cifrado = cifrarConAad(AadsDatos.CONEXION_URL_LISTA, URL_LISTA),
                )
            val guiaId =
                insertarFuenteGuia(
                    URL_GUIA,
                    cifrado = cifrarConAad(AadsDatos.CONEXION_URL_GUIA, URL_GUIA),
                )

            indice.detectarPerdidaClave(ahora)
            assertEquals(FaseIndiceHmac.RECUPERACION_PENDIENTE, indice.estado().fase)
            val activa = checkNotNull(GeneracionHmac.parsear(indice.estado().versionActiva))
            assertTrue(indice.iniciarReconstruccion(activa + 1) is ResultadoTransicion.Ok)

            reconstructor.reconstruir(ahora)

            assertEquals(FaseIndiceHmac.OPERATIVO, indice.estado().fase)
            assertArrayEquals(sobreDe(activa + 1, CampoUrl.LISTA_UBICACION, URL_LISTA), hmacLista(listaId))
            assertArrayEquals(sobreDe(activa + 1, CampoUrl.FUENTE_GUIA_URL, URL_GUIA), hmacGuia(guiaId))
            assertEquals(0, indice.pendientes().size)
        }

    @Test
    fun `reconstruye la ubicacion de lista sellada con el aad de Conexion`() =
        runBlocking {
            val fuenteId = insertarFuente()
            val listaId =
                insertarLista(
                    fuenteId,
                    URL_LISTA,
                    cifrado = cifrarConAad(AadsDatos.CONEXION_URL_LISTA, URL_LISTA),
                )
            enReconstruccion(2)

            val resultado = reconstructor.reconstruir(ahora)

            assertTrue(resultado is ResultadoReconstruccion.Ok)
            assertArrayEquals(sobreDe(2, CampoUrl.LISTA_UBICACION, URL_LISTA), hmacLista(listaId))
            assertEquals(0, indice.pendientes().size)
        }

    @Test
    fun `reconstruye la url de guia sellada con el aad de Conexion`() =
        runBlocking {
            val guiaId =
                insertarFuenteGuia(
                    URL_GUIA,
                    cifrado = cifrarConAad(AadsDatos.CONEXION_URL_GUIA, URL_GUIA),
                )
            enReconstruccion(2)

            reconstructor.reconstruir(ahora)

            assertArrayEquals(sobreDe(2, CampoUrl.FUENTE_GUIA_URL, URL_GUIA), hmacGuia(guiaId))
            assertEquals(0, indice.pendientes().size)
        }

    @Test
    fun `un aad ajeno deja la fila pendiente sin escribir una url vacia`() =
        runBlocking {
            val guiaId =
                insertarFuenteGuia(
                    URL_GUIA,
                    cifrado = cifrarConAad(AadsDatos.CONEXION_PASSWORD, URL_GUIA),
                )
            enReconstruccion(2)

            reconstructor.reconstruir(ahora)

            assertEquals(MotivoHmacPendiente.CIPHERTEXT_CORRUPTO, indice.pendientes().single().motivo)
            assertArrayEquals(sobreDe(1, CampoUrl.FUENTE_GUIA_URL, URL_GUIA), hmacGuia(guiaId))
        }

    @Test
    fun `un sobre corrupto queda pendiente y conserva su hmac`() =
        runBlocking {
            val cifrado = cifrarConAad(AadsDatos.LISTA_UBICACION, URL_LISTA).copyOf()
            cifrado[cifrado.lastIndex] = (cifrado[cifrado.lastIndex].toInt() xor 0x01).toByte()
            val listaId = insertarLista(insertarFuente(), URL_LISTA, cifrado = cifrado)
            enReconstruccion(2)

            reconstructor.reconstruir(ahora)

            assertEquals(MotivoHmacPendiente.CIPHERTEXT_CORRUPTO, indice.pendientes().single().motivo)
            assertArrayEquals(sobreDe(1, CampoUrl.LISTA_UBICACION, URL_LISTA), hmacLista(listaId))
        }

    @Test
    fun `un valor cifrado ausente queda pendiente y conserva su hmac`() =
        runBlocking {
            val guiaId = insertarFuenteGuia(URL_GUIA, cifrado = null)
            enReconstruccion(2)

            reconstructor.reconstruir(ahora)

            assertEquals(MotivoHmacPendiente.VALOR_ORIGINAL_AUSENTE, indice.pendientes().single().motivo)
            assertArrayEquals(sobreDe(1, CampoUrl.FUENTE_GUIA_URL, URL_GUIA), hmacGuia(guiaId))
        }

    @Test
    fun `reconstruir una guia no toca el hmac de otra guia`() =
        runBlocking {
            val pendienteId = insertarFuenteGuia(URL_GUIA)
            val actualizadaId =
                insertarFuenteGuia(
                    "$URL_GUIA?otra=1",
                    hmac = sobreDe(2, CampoUrl.FUENTE_GUIA_URL, "$URL_GUIA?otra=1"),
                )
            val hmacAntes = hmacGuia(actualizadaId)
            enReconstruccion(2)

            reconstructor.reconstruir(ahora)

            assertArrayEquals(sobreDe(2, CampoUrl.FUENTE_GUIA_URL, URL_GUIA), hmacGuia(pendienteId))
            assertArrayEquals(hmacAntes, hmacGuia(actualizadaId))
        }

    @Test
    fun `dos guias con urls distintas mantienen hmac independientes`() =
        runBlocking {
            val primera = insertarFuenteGuia(URL_GUIA)
            val segunda = insertarFuenteGuia("$URL_GUIA?segunda=1")
            enReconstruccion(2)

            reconstructor.reconstruir(ahora)

            val hmacPrimera = hmacGuia(primera)
            val hmacSegunda = hmacGuia(segunda)
            assertTrue(!hmacPrimera.contentEquals(hmacSegunda))
            assertArrayEquals(sobreDe(2, CampoUrl.FUENTE_GUIA_URL, URL_GUIA), hmacPrimera)
            assertArrayEquals(sobreDe(2, CampoUrl.FUENTE_GUIA_URL, "$URL_GUIA?segunda=1"), hmacSegunda)
        }

    @Test
    fun `la reconstruccion repetida no modifica los hmac`() =
        runBlocking {
            val guiaId = insertarFuenteGuia(URL_GUIA)
            enReconstruccion(2)

            reconstructor.reconstruir(ahora)
            val hmacReconstruido = hmacGuia(guiaId)
            reconstructor.reconstruir(ahora)

            assertArrayEquals(hmacReconstruido, hmacGuia(guiaId))
            assertEquals(0, indice.pendientes().size)
        }

    private suspend fun enReconstruccion(generacion: Int) {
        indice.detectarPerdidaClave(ahora)
        indice.iniciarReconstruccion(generacion, ahora)
    }

    private suspend fun insertarFuente(): Long =
        db.fuenteDao().insertar(
            FuenteEntity(
                nombre = "Fuente de prueba",
                estado = "activa",
                usarIntervaloGlobal = true,
                creadoEn = ahora,
                actualizadoEn = ahora,
            ),
        )

    private suspend fun insertarLista(
        fuenteId: Long,
        url: String,
        cifrado: ByteArray = cifrarConAad(AadsDatos.LISTA_UBICACION, url),
        hmac: ByteArray = sobreDe(1, CampoUrl.LISTA_UBICACION, url),
    ): Long =
        db.listaDao().insertar(
            ListaEntity(
                fuenteId = fuenteId,
                nombre = "Lista de prueba",
                ubicacionCifrada = cifrado,
                ubicacionHmac = hmac,
                esquema = "m3u",
                orden = 0,
                estado = "activa",
                creadoEn = ahora,
                actualizadoEn = ahora,
            ),
        )

    private suspend fun insertarFuenteGuia(
        url: String,
        cifrado: ByteArray? = cifrarConAad(AadsDatos.FUENTE_GUIA_URL, url),
        hmac: ByteArray = sobreDe(1, CampoUrl.FUENTE_GUIA_URL, url),
    ): Long =
        db.fuenteGuiaDao().insertar(
            FuenteGuiaEntity(
                nombre = "Guia de prueba",
                urlCifrada = cifrado,
                urlHmac = hmac,
                usarRetencionGlobal = true,
                creadoEn = ahora,
                actualizadoEn = ahora,
            ),
        )

    private fun sobreDe(
        generacion: Int,
        campo: CampoUrl,
        url: String,
        cv: Int = 1,
    ): ByteArray {
        val canonica = CanonicalizadorUrl.canonizar(url, campo) as ResultadoCanonizacion.Ok
        return HmacUrl
            .calcularSobre(
                clave = operativas.hmacOperativa(claves.crearClaveHmac(generacion)),
                generacion = generacion,
                campo = campo,
                clase = canonica.clase,
                urlCanonica = canonica.urlCanonica,
                versionCanonica = cv,
            ).toByteArray(Charsets.UTF_8)
    }

    private fun cifrarConAad(
        aad: String,
        url: String,
    ): ByteArray =
        CifradoAes.cifrar(
            claves.claveAes,
            aad,
            url.toByteArray(Charsets.UTF_8),
        )

    private suspend fun hmacLista(id: Long): ByteArray =
        db.reconstruccionHmacDao().loteListas(0, Long.MAX_VALUE, 10).first { it.id == id }.ubicacionHmac

    private suspend fun hmacGuia(id: Long): ByteArray =
        checkNotNull(db.reconstruccionHmacDao().loteFuentesGuia(0, Long.MAX_VALUE, 10).first { it.id == id }.urlHmac)

    private companion object {
        const val URL_LISTA = "https://example.com/lista.m3u"
        const val URL_GUIA = "https://example.com/guia.xml"
    }
}

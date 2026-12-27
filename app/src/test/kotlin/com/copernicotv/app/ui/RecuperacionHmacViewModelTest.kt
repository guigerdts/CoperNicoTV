package com.copernicotv.app.ui

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.copernicotv.app.AlmacenClaveDatosEnMemoria
import com.copernicotv.app.ClavesEnMemoria
import com.copernicotv.app.crypto.ClavesDatos
import com.copernicotv.app.crypto.ClavesOperativas
import com.copernicotv.app.data.AbrirDocumento
import com.copernicotv.app.data.ActualizacionRepositorio
import com.copernicotv.app.data.CoordinadorRecuperacionHmac
import com.copernicotv.app.data.DiagnosticoRecuperacionHmac
import com.copernicotv.app.data.GuardiaArranqueIndiceHmac
import com.copernicotv.app.data.IndiceHmacRepositorio
import com.copernicotv.app.data.ReconstruccionValorHmac
import com.copernicotv.app.data.ReconstructorIndiceHmac
import com.copernicotv.app.data.ReimportacionListasRepositorio
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.app.data.db.entities.ListaEntity
import com.copernicotv.core.crypto.AadsDatos
import com.copernicotv.core.crypto.CifradoAes
import com.copernicotv.core.crypto.HmacUrl
import com.copernicotv.core.hmac.FaseIndiceHmac
import com.copernicotv.core.identity.CampoUrl
import com.copernicotv.core.identity.CanonicalizadorUrl
import com.copernicotv.core.identity.ResultadoCanonizacion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.InputStream
import java.time.Instant

/**
 * ViewModel y pantalla de recuperación (mejora #9, S7).
 *
 * Toda acción que modifica estado, claves o catálogo exige un paso explícito
 * de confirmación en el estado; las lecturas de situación y listas no crean
 * claves ni tocan el índice.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecuperacionHmacViewModelTest {
    private lateinit var db: AppDatabase
    private val contexto: Context = ApplicationProvider.getApplicationContext()
    private val claves = ClavesEnMemoria()
    private val almacen = AlmacenClaveDatosEnMemoria()
    private val operativas = ClavesOperativas()
    private lateinit var clavesDatos: ClavesDatos
    private lateinit var indice: IndiceHmacRepositorio
    private lateinit var coordinador: CoordinadorRecuperacionHmac
    private lateinit var lector: LectorFijo

    private val ahora: Instant = Instant.parse("2026-01-01T00:00:00Z")
    private val uri = Uri.parse("content://prueba/lista.m3u")

    @Before
    fun abrir() {
        Dispatchers.setMain(Dispatchers.Default)
        db =
            Room
                .inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        indice = IndiceHmacRepositorio(db, claves, operativas)
        lector = LectorFijo(TEXTO_UNO)
        conectar()
    }

    @After
    fun cerrar() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun conectar() {
        clavesDatos = ClavesDatos(claves, almacen)
        val reconstructor =
            ReconstructorIndiceHmac(
                db,
                indice,
                claves,
                clavesDatos,
                operativas,
                ReconstruccionValorHmac(indice, claves, clavesDatos),
            )
        val diagnostico = DiagnosticoRecuperacionHmac(claves, almacen)
        val actualizacion = ActualizacionRepositorio(db, claves, clavesDatos, indice, contexto)
        coordinador =
            CoordinadorRecuperacionHmac(
                indice,
                reconstructor,
                diagnostico,
                claves,
                operativas,
                actualizacion,
            )
    }

    private fun nuevoViewModel() =
        RecuperacionHmacViewModel(
            coordinador = coordinador,
            listas = ReimportacionListasRepositorio(db),
            archivos = lector,
        )

    @Test
    fun `la carga inicial lee situacion y listas sin crear claves`() =
        runBlocking {
            iniciarOperativo()
            sembrarLista()

            val vm = nuevoViewModel()
            esperar { !vm.estado.value.cargando }

            val estado = vm.estado.value
            assertEquals(FaseIndiceHmac.OPERATIVO, estado.fase)
            assertEquals(1, estado.listas.size)
            assertEquals("Lista de prueba", estado.listas.single().nombre)
            assertEquals("Fuente de prueba", estado.listas.single().fuente)
            assertFalse(estado.puedePreparar)
            assertFalse(estado.puedeReimportar)
            assertNull(estado.aviso)
            assertEquals(1, claves.creacionesHmacTotal())
            assertEquals(0, claves.rotacionesClaveAes())
        }

    @Test
    fun `sin confirmacion preparar no inicia la reconstruccion`() =
        runBlocking {
            iniciarOperativo()
            sembrarLista()
            perderClaveHmac()

            val vm = nuevoViewModel()
            esperar { !vm.estado.value.cargando }
            vm.solicitarPreparacion()
            assertTrue(vm.estado.value.confirmacionPreparacion)
            assertEquals(FaseIndiceHmac.RECUPERACION_PENDIENTE, indice.estado(ahora).fase)

            vm.cancelarConfirmacion()
            assertFalse(vm.estado.value.confirmacionPreparacion)
            assertEquals(FaseIndiceHmac.RECUPERACION_PENDIENTE, indice.estado(ahora).fase)
            assertEquals("hmac:v1", indice.estado(ahora).versionActiva)
        }

    @Test
    fun `confirmar preparacion ejecuta la recuperacion del indice`() =
        runBlocking {
            iniciarOperativo()
            sembrarLista()
            perderClaveHmac()

            val vm = nuevoViewModel()
            esperar { !vm.estado.value.cargando }
            assertTrue(vm.estado.value.puedePreparar)
            vm.solicitarPreparacion()
            vm.confirmarPreparacion()
            esperar { vm.estado.value.aviso is AvisoRecuperacion.RecuperacionCompletada }

            val estado = vm.estado.value
            assertEquals(FaseIndiceHmac.OPERATIVO, estado.fase)
            assertFalse(estado.confirmacionPreparacion)
            assertFalse(estado.trabajando)
        }

    @Test
    fun `sin la raiz AES la pantalla avisa y ofrece reimportar sin preparar`() =
        runBlocking {
            iniciarOperativo()
            sembrarLista()
            perderClaveHmac()
            claves.borrarClaveAes()
            conectar()

            val vm = nuevoViewModel()
            esperar { !vm.estado.value.cargando }

            val estado = vm.estado.value
            assertTrue(estado.requiereReimportacion)
            assertTrue(estado.enRecuperacion)
            assertFalse(estado.puedePreparar)
            assertTrue(estado.puedeReimportar)
            assertEquals(0, claves.rotacionesClaveAes())
        }

    @Test
    fun `elegir archivo deja la reimportacion pendiente y solo confirmar la ejecuta`() =
        runBlocking {
            iniciarOperativo()
            val listaId = sembrarLista()
            perderClaveHmac()
            claves.borrarClaveAes()
            conectar()

            val vm = nuevoViewModel()
            esperar { !vm.estado.value.cargando }
            vm.elegirArchivoParaLista(listaId, uri)
            esperar { vm.estado.value.reimportacionPendiente != null }

            val pendiente = vm.estado.value.reimportacionPendiente
            assertNotNull(pendiente)
            assertEquals(listaId, pendiente?.lista?.id)
            assertEquals(
                "sin confirmación no se toca el índice",
                FaseIndiceHmac.RECUPERACION_PENDIENTE,
                indice.estado(ahora).fase,
            )

            vm.confirmarReimportacion()
            esperar { vm.estado.value.aviso is AvisoRecuperacion.ReimportacionAplicada }
            assertEquals(FaseIndiceHmac.RECUPERACION_EN_CURSO, vm.estado.value.fase)
            assertNull(vm.estado.value.reimportacionPendiente)
            val aplicada = vm.estado.value.aviso as AvisoRecuperacion.ReimportacionAplicada
            assertEquals("Lista de prueba", aplicada.lista)
            assertEquals(1, aplicada.nuevas)
            assertEquals(0, aplicada.actualizadas)
        }

    @Test
    fun `archivo vacio no deja reimportacion pendiente y avisa`() =
        runBlocking {
            iniciarOperativo()
            val listaId = sembrarLista()
            perderClaveHmac()
            claves.borrarClaveAes()
            conectar()
            lector.texto = "   "

            val vm = nuevoViewModel()
            esperar { !vm.estado.value.cargando }
            vm.elegirArchivoParaLista(listaId, uri)
            esperar { vm.estado.value.aviso == AvisoRecuperacion.ArchivoIlegible }

            assertNull(vm.estado.value.reimportacionPendiente)
            assertEquals(FaseIndiceHmac.RECUPERACION_PENDIENTE, indice.estado(ahora).fase)
        }

    private class LectorFijo(
        var texto: String,
    ) : AbrirDocumento {
        override suspend fun abrir(uri: Uri): InputStream? = texto.byteInputStream()
    }

    private suspend fun esperar(condicion: () -> Boolean) {
        withTimeout(20_000) {
            while (!condicion()) delay(10)
        }
    }

    private suspend fun iniciarOperativo() {
        val guardia = GuardiaArranqueIndiceHmac(indice)
        assertEquals(GuardiaArranqueIndiceHmac.ResultadoArranque.Inicializado, guardia.evaluar(ahora))
        clavesDatos.clave()
    }

    private suspend fun perderClaveHmac() {
        val guardia = GuardiaArranqueIndiceHmac(indice)
        claves.borrarClaveHmac(1)
        assertEquals(GuardiaArranqueIndiceHmac.ResultadoArranque.PerdidaDetectada, guardia.evaluar(ahora))
        assertEquals(FaseIndiceHmac.RECUPERACION_PENDIENTE, indice.estado(ahora).fase)
    }

    private suspend fun sembrarLista(): Long {
        val fuenteId =
            db.fuenteDao().insertar(
                FuenteEntity(
                    nombre = "Fuente de prueba",
                    estado = "activa",
                    usarIntervaloGlobal = true,
                    creadoEn = ahora,
                    actualizadoEn = ahora,
                ),
            )
        val url = "https://example.com/lista.m3u"
        val raiz = requireNotNull(claves.claveHmac(1))
        val canonica = CanonicalizadorUrl.canonizar(url, CampoUrl.LISTA_UBICACION) as ResultadoCanonizacion.Ok
        val sobre =
            HmacUrl
                .calcularSobre(
                    clave = operativas.hmacOperativa(raiz),
                    generacion = 1,
                    campo = CampoUrl.LISTA_UBICACION,
                    clase = canonica.clase,
                    urlCanonica = canonica.urlCanonica,
                    versionCanonica = 1,
                ).toByteArray(Charsets.UTF_8)
        return db.listaDao().insertar(
            ListaEntity(
                fuenteId = fuenteId,
                nombre = "Lista de prueba",
                ubicacionCifrada =
                    CifradoAes.cifrar(
                        claves.claveAes,
                        AadsDatos.LISTA_UBICACION,
                        url.toByteArray(Charsets.UTF_8),
                    ),
                ubicacionHmac = sobre,
                esquema = "m3u",
                orden = 0,
                estado = "activa",
                creadoEn = ahora,
                actualizadoEn = ahora,
            ),
        )
    }

    private fun ClavesEnMemoria.creacionesHmacTotal(): Int = (1..3).sumOf { creacionesHmac(it) }

    private companion object {
        const val TEXTO_UNO = "#EXTM3U\n#EXTINF:-1 tvg-id=\"uno\" group-title=\"G\",Uno\nhttps://example.com/uno\n"
    }
}

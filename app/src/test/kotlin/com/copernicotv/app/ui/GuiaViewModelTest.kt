package com.copernicotv.app.ui

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.copernicotv.app.ClavesEnMemoria
import com.copernicotv.app.data.AsociacionRepositorio
import com.copernicotv.app.data.EpgRepositorio
import com.copernicotv.app.data.GuiaRepositorio
import com.copernicotv.app.data.IndiceHmacRepositorio
import com.copernicotv.app.data.PreferenciasRetencion
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.CanalEntity
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.app.data.db.entities.FuenteGuiaEntity
import com.copernicotv.core.epg.EstadoAsociacion
import com.copernicotv.core.epg.LimitesRetencion
import com.copernicotv.core.epg.OrigenAsociacion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.time.Instant

/**
 * S2/S4/S5/S6/S7: el flujo de resolución de una Asociación desde el estado que
 * consume la pantalla, no desde una llamada directa al repositorio.
 *
 * La propuesta nace del camino real de importación XMLTV; el ViewModel la
 * publica en `pendientes`, y confirmar/editar/revocar cambia lo que la Guía
 * muestra. Room es real y en memoria; no se siembra la Asociación.
 *
 * Las consultas suspendidas de Room corren en sus propios hilos, así que cada
 * paso espera el estado observable en lugar de avanzar un reloj virtual.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GuiaViewModelTest {
    private val contexto: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase
    private lateinit var epg: EpgRepositorio
    private lateinit var guia: GuiaRepositorio

    @Before
    fun preparar() {
        Dispatchers.setMain(Dispatchers.Default)
        db =
            Room
                .inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        epg = EpgRepositorio(db, IndiceHmacRepositorio(db, ClavesEnMemoria()), FakePreferenciasRetencion())
        epg.reloj = { AHORA }
        guia = GuiaRepositorio(db)
    }

    @After
    fun limpiar() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `la propuesta se muestra y confirmarla publica actual siguiente y programas`() =
        runBlocking {
            val datos = sembrar()
            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 1 }

            val pendiente = viewModel.estado.value.pendientes.single()
            assertEquals("La propuesta debe llegar a la pantalla", EstadoAsociacion.PROPUESTA, pendiente.estado)
            assertTrue("Sin confirmar no hay canal publicado", viewModel.estado.value.canales.isEmpty())

            viewModel.confirmarAsociacion(pendiente.id)
            esperar { viewModel.estado.value.pendientes.isEmpty() && viewModel.estado.value.canales.size == 1 }

            val fila = viewModel.estado.value.canales.single()
            assertEquals(datos.canalUnoId, fila.canal.canalId)
            assertEquals("Actual", fila.actual?.titulo)
            assertEquals("Siguiente", fila.siguiente?.titulo)
            assertEquals(
                "La ventana publicada conserva los dos programas",
                2,
                guia.programas(
                    canalId = datos.canalUnoId,
                    desde = AHORA.minusSeconds(3600),
                    hasta = AHORA.plusSeconds(7200),
                    fuenteGuiaId = datos.fuenteGuiaId,
                ).size,
            )
        }

    @Test
    fun `revocar la propuesta la quita y no publica el canal`() =
        runBlocking {
            val datos = sembrar()
            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 1 }

            viewModel.revocarAsociacion(viewModel.estado.value.pendientes.single().id)
            esperar { viewModel.estado.value.pendientes.isEmpty() }

            assertTrue(viewModel.estado.value.canales.isEmpty())
            assertEquals(EstadoAsociacion.REVOCADA, AsociacionRepositorio(db).porId(datos.asociacionId)?.estado)
        }

    @Test
    fun `editar resuelve la propuesta al canal elegido y deja de publicar el anterior`() =
        runBlocking {
            val datos = sembrar()
            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 1 }

            viewModel.editarAsociacion(viewModel.estado.value.pendientes.single().id, datos.canalDosId)
            esperar { viewModel.estado.value.canales.singleOrNull()?.canal?.canalId == datos.canalDosId }

            assertNull(guia.actualYSiguiente(datos.canalUnoId, datos.fuenteGuiaId, AHORA))
            assertNotNull(guia.actualYSiguiente(datos.canalDosId, datos.fuenteGuiaId, AHORA))
        }

    @Test
    fun `una importacion posterior conserva la confirmacion manual`() =
        runBlocking {
            val datos = sembrar()
            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 1 }
            val id = viewModel.estado.value.pendientes.single().id

            viewModel.confirmarAsociacion(id)
            esperar { viewModel.estado.value.pendientes.isEmpty() }
            viewModel.editarAsociacion(id, datos.canalDosId)
            esperar { viewModel.estado.value.canales.singleOrNull()?.canal?.canalId == datos.canalDosId }

            epg.importar(datos.fuenteGuiaId, ByteArrayInputStream(xml().toByteArray()))

            val vista = AsociacionRepositorio(db).porId(id)
            assertEquals(EstadoAsociacion.CONFIRMADA, vista?.estado)
            assertEquals(OrigenAsociacion.MANUAL, vista?.origen)
            assertEquals(datos.canalDosId, vista?.canalId)

            val recargado = crearViewModel()
            esperar { recargado.estado.value.fuentes.isNotEmpty() }
            assertTrue(recargado.estado.value.pendientes.isEmpty())
            assertEquals(datos.canalDosId, recargado.estado.value.canales.single().canal.canalId)
        }

    @Test
    fun `una revocada no se recrea al volver a importar`() =
        runBlocking {
            val datos = sembrar()
            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 1 }

            viewModel.revocarAsociacion(viewModel.estado.value.pendientes.single().id)
            esperar { viewModel.estado.value.pendientes.isEmpty() }

            epg.importar(datos.fuenteGuiaId, ByteArrayInputStream(xml().toByteArray()))

            assertEquals(EstadoAsociacion.REVOCADA, AsociacionRepositorio(db).porId(datos.asociacionId)?.estado)
            val recargado = crearViewModel()
            esperar { recargado.estado.value.fuentes.isNotEmpty() }
            assertTrue(recargado.estado.value.pendientes.isEmpty())
            assertTrue(recargado.estado.value.canales.isEmpty())
        }

    private fun crearViewModel(): GuiaViewModel {
        val asociaciones = AsociacionRepositorio(db).also { it.reloj = { AHORA } }
        return GuiaViewModel(guia, asociaciones, db.fuenteGuiaDao()).also { it.reloj = { AHORA } }
    }

    /** Espera real: Room consulta en hilos propios y no depende del reloj virtual. */
    private suspend fun esperar(condicion: () -> Boolean) {
        withTimeout(20_000) {
            while (!condicion()) delay(10)
        }
    }

    private suspend fun sembrar(): Datos {
        val fuenteId =
            db.fuenteDao().insertar(
                FuenteEntity(
                    nombre = "Fuente",
                    estado = "activa",
                    usarIntervaloGlobal = true,
                    creadoEn = AHORA,
                    actualizadoEn = AHORA,
                ),
            )
        val canalUnoId = sembrarCanal(fuenteId, "c1", "Canal Uno")
        val canalDosId = sembrarCanal(fuenteId, "c2", "Canal Dos")
        val fuenteGuiaId =
            db.fuenteGuiaDao().insertar(
                FuenteGuiaEntity(
                    nombre = "Guía",
                    usarRetencionGlobal = true,
                    creadoEn = AHORA,
                    actualizadoEn = AHORA,
                ),
            )
        epg.importar(fuenteGuiaId, ByteArrayInputStream(xml().toByteArray()))
        val asociacion = db.asociacionDao().porFuente(fuenteGuiaId).single()
        assertEquals("El camino de importación crea la propuesta", EstadoAsociacion.PROPUESTA.valor, asociacion.estado)
        return Datos(
            fuenteGuiaId = fuenteGuiaId,
            canalUnoId = canalUnoId,
            canalDosId = canalDosId,
            asociacionId = asociacion.id,
        )
    }

    private suspend fun sembrarCanal(
        fuenteId: Long,
        tvgId: String,
        nombre: String,
    ): Long =
        db.canalDao().insertar(
            CanalEntity(
                fuenteId = fuenteId,
                nombre = nombre,
                urlStreamCifrada = byteArrayOf(1),
                urlStreamHmac = byteArrayOf(2),
                tvgId = tvgId,
                claveDerivable = false,
                creadoEn = AHORA,
                actualizadoEn = AHORA,
            ),
        )

    private fun xml(): String {
        val channelId = "c1"
        val actualInicio = AHORA.minusSeconds(1800)
        val actualFin = AHORA.plusSeconds(1800)
        val siguienteFin = AHORA.plusSeconds(5400)
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <channel id="$channelId"><display-name>Canal Uno</display-name></channel>
              <programme channel="$channelId" start="${texto(actualInicio)}" stop="${texto(actualFin)}">
                <title>Actual</title>
              </programme>
              <programme channel="$channelId" start="${texto(actualFin)}" stop="${texto(siguienteFin)}">
                <title>Siguiente</title>
              </programme>
            </tv>
            """.trimIndent()
    }

    private fun texto(instante: Instant): String =
        instante.toString().replace("-", "").replace(":", "").replace("T", "").replace("Z", " +0000")

    private data class Datos(
        val fuenteGuiaId: Long,
        val canalUnoId: Long,
        val canalDosId: Long,
        val asociacionId: Long,
    )

    private class FakePreferenciasRetencion : PreferenciasRetencion {
        private val estado = MutableStateFlow(LimitesRetencion.GLOBAL)

        override fun limites(): Flow<LimitesRetencion> = estado

        override suspend fun actuales(): LimitesRetencion = estado.value

        override suspend fun guardar(limites: LimitesRetencion) {
            estado.value = limites
        }

        override suspend fun restablecer() {
            estado.value = LimitesRetencion.GLOBAL
        }
    }

    private companion object {
        val AHORA: Instant = Instant.parse("2026-01-01T12:00:00Z")
    }
}

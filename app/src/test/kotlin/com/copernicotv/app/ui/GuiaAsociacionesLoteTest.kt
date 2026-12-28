package com.copernicotv.app.ui

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.copernicotv.app.ClavesEnMemoria
import com.copernicotv.app.data.AsociacionRepositorio
import com.copernicotv.app.data.CargadorLogo
import com.copernicotv.app.data.EpgRepositorio
import com.copernicotv.app.data.GuiaRepositorio
import com.copernicotv.app.data.IndiceHmacRepositorio
import com.copernicotv.app.data.PreferenciasRetencion
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.AsociacionEntity
import com.copernicotv.app.data.db.entities.CanalEntity
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.app.data.db.entities.FuenteGuiaEntity
import com.copernicotv.core.epg.ClaseCoincidencia
import com.copernicotv.core.epg.EstadoAsociacion
import com.copernicotv.core.epg.LimitesRetencion
import com.copernicotv.core.epg.OrigenAsociacion
import com.copernicotv.core.epg.SenalesFuertes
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
 * S10: resolución de Asociaciones por resolver en lote.
 *
 * Room es real y en memoria. Los tests esperan el estado observable de la
 * pantalla en lugar de avanzar un reloj virtual, igual que [GuiaViewModelTest].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GuiaAsociacionesLoteTest {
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
    fun `cargar separa coincidencias exactas de dudosas y muestra los nombres para comparar`() =
        runBlocking {
            val datos = sembrarPendientes()
            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 2 && !viewModel.estado.value.cargando }

            val estado = viewModel.estado.value
            assertEquals(2, estado.pendientes.size)
            assertEquals(ClaseCoincidencia.EXACTA, estado.clasePendientes[datos.asociacionExactaId])
            assertEquals(ClaseCoincidencia.DUDOSA, estado.clasePendientes[datos.asociacionDudosaId])
            val exacta = estado.pendientes.first { it.id == datos.asociacionExactaId }
            assertEquals("c1", exacta.canalTvgId)
            assertTrue(
                "La fila debe mostrar el nombre del canal de la guía",
                exacta.nombresGuia.contains("canal uno"),
            )
        }

    @Test
    fun `buscar pendientes conserva la consulta en el estado`() =
        runBlocking {
            sembrarPendientes()
            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 2 }

            viewModel.buscarPendientes("canal dos")

            assertEquals("canal dos", viewModel.estado.value.consultaPendientes)
        }

    @Test
    fun `alternar seleccion marca y desmarca solo pendientes`() =
        runBlocking {
            val datos = sembrarPendientes()
            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 2 }

            viewModel.alternarSeleccion(datos.asociacionExactaId)
            assertEquals(setOf(datos.asociacionExactaId), viewModel.estado.value.seleccionadas)
            viewModel.alternarSeleccion(datos.asociacionExactaId)
            assertTrue(viewModel.estado.value.seleccionadas.isEmpty())
            viewModel.alternarSeleccion(999_999L)
            assertTrue(viewModel.estado.value.seleccionadas.isEmpty())
        }

    @Test
    fun `confirmar todas muestra la cantidad de exactas y actualiza la guia sola`() =
        runBlocking {
            val datos = sembrarPendientes()
            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 2 && !viewModel.estado.value.cargando }

            viewModel.solicitarConfirmarTodas()
            val lote = viewModel.estado.value.lotePendiente
            assertNotNull("Debe pedir confirmación antes de confirmar en lote", lote)
            assertEquals(AccionLote.CONFIRMAR_TODAS, lote?.accion)
            assertEquals(listOf(datos.asociacionExactaId), lote?.ids)
            assertEquals("La cantidad se conoce antes de confirmar", 1, lote?.cantidad)

            viewModel.confirmarLotePendiente()
            esperar {
                viewModel.estado.value.resultadoLote != null &&
                    viewModel.estado.value.pendientes.size == 1 &&
                    !viewModel.estado.value.cargando
            }

            val estado = viewModel.estado.value
            assertEquals("La guía se actualiza sola", 1, estado.canales.size)
            assertEquals(datos.canalExactoId, estado.canales.single().canal.canalId)
            assertEquals(datos.asociacionDudosaId, estado.pendientes.single().id)
            assertEquals(
                EstadoAsociacion.CONFIRMADA,
                AsociacionRepositorio(db).porId(datos.asociacionExactaId)?.estado,
            )
            assertTrue(estado.resultadoLote?.afectadas == 1)
            assertTrue(estado.resultadoLote?.puedeDeshacer == true)
            assertNull(estado.progresoLote)
        }

    @Test
    fun `confirmar todas no propone nada si no hay coincidencias exactas`() =
        runBlocking {
            val datos = sembrarPendientes()
            val exacta = db.asociacionDao().porId(datos.asociacionExactaId)
            requireNotNull(exacta)
            db.asociacionDao().actualizar(exacta.copy(estado = EstadoAsociacion.REVOCADA.valor))

            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 1 && !viewModel.estado.value.cargando }

            viewModel.solicitarConfirmarTodas()
            assertNull(viewModel.estado.value.lotePendiente)
        }

    @Test
    fun `deshacer devuelve la asociacion a pendiente y actualiza la guia`() =
        runBlocking {
            val datos = sembrarPendientes()
            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 2 && !viewModel.estado.value.cargando }
            viewModel.solicitarConfirmarTodas()
            viewModel.confirmarLotePendiente()
            esperar { viewModel.estado.value.resultadoLote != null && viewModel.estado.value.canales.size == 1 }
            assertTrue(viewModel.estado.value.resultadoLote?.puedeDeshacer == true)

            viewModel.deshacerLote()
            esperar {
                viewModel.estado.value.resultadoLote == null &&
                    viewModel.estado.value.pendientes.size == 2 &&
                    !viewModel.estado.value.cargando
            }

            val estado = viewModel.estado.value
            assertTrue("Al deshacer, la guía deja de publicar el canal", estado.canales.isEmpty())
            assertEquals(
                EstadoAsociacion.SOSPECHOSA,
                AsociacionRepositorio(db).porId(datos.asociacionExactaId)?.estado,
            )
            assertEquals(ClaseCoincidencia.EXACTA, estado.clasePendientes[datos.asociacionExactaId])
        }

    @Test
    fun `confirmar seleccionadas confirma solo las elegidas y se puede deshacer`() =
        runBlocking {
            val datos = sembrarPendientes()
            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 2 && !viewModel.estado.value.cargando }

            viewModel.alternarSeleccion(datos.asociacionDudosaId)
            viewModel.solicitarConfirmarSeleccionadas()
            val lote = viewModel.estado.value.lotePendiente
            assertEquals(AccionLote.CONFIRMAR_SELECCIONADAS, lote?.accion)
            assertEquals(listOf(datos.asociacionDudosaId), lote?.ids)

            viewModel.confirmarLotePendiente()
            esperar {
                viewModel.estado.value.resultadoLote != null &&
                    viewModel.estado.value.pendientes.size == 1 &&
                    !viewModel.estado.value.cargando
            }

            val estado = viewModel.estado.value
            assertEquals(datos.asociacionExactaId, estado.pendientes.single().id)
            assertEquals(
                EstadoAsociacion.CONFIRMADA,
                AsociacionRepositorio(db).porId(datos.asociacionDudosaId)?.estado,
            )
            assertTrue("La selección confirmada deja de estar marcada", estado.seleccionadas.isEmpty())

            viewModel.deshacerLote()
            esperar {
                viewModel.estado.value.resultadoLote == null &&
                    viewModel.estado.value.pendientes.size == 2 &&
                    !viewModel.estado.value.cargando
            }
            assertEquals(
                EstadoAsociacion.PROPUESTA,
                AsociacionRepositorio(db).porId(datos.asociacionDudosaId)?.estado,
            )
        }

    @Test
    fun `revocar seleccionadas las quita y deshacer las restaura`() =
        runBlocking {
            val datos = sembrarPendientes()
            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 2 && !viewModel.estado.value.cargando }

            viewModel.alternarSeleccion(datos.asociacionExactaId)
            viewModel.alternarSeleccion(datos.asociacionDudosaId)
            viewModel.solicitarRevocarSeleccionadas()
            val lote = viewModel.estado.value.lotePendiente
            assertEquals(AccionLote.REVOCAR_SELECCIONADAS, lote?.accion)
            assertEquals(2, lote?.cantidad)

            viewModel.confirmarLotePendiente()
            esperar {
                viewModel.estado.value.resultadoLote != null &&
                    viewModel.estado.value.pendientes.isEmpty() &&
                    !viewModel.estado.value.cargando
            }
            assertEquals(
                EstadoAsociacion.REVOCADA,
                AsociacionRepositorio(db).porId(datos.asociacionExactaId)?.estado,
            )
            assertTrue(viewModel.estado.value.resultadoLote?.afectadas == 2)

            viewModel.deshacerLote()
            esperar {
                viewModel.estado.value.resultadoLote == null &&
                    viewModel.estado.value.pendientes.size == 2 &&
                    !viewModel.estado.value.cargando
            }
            assertEquals(
                EstadoAsociacion.SOSPECHOSA,
                AsociacionRepositorio(db).porId(datos.asociacionExactaId)?.estado,
            )
            assertEquals(
                EstadoAsociacion.PROPUESTA,
                AsociacionRepositorio(db).porId(datos.asociacionDudosaId)?.estado,
            )
        }

    @Test
    fun `cancelar el dialogo de lote no cambia las asociaciones`() =
        runBlocking {
            val datos = sembrarPendientes()
            val viewModel = crearViewModel()
            esperar { viewModel.estado.value.pendientes.size == 2 && !viewModel.estado.value.cargando }

            viewModel.solicitarConfirmarTodas()
            assertNotNull(viewModel.estado.value.lotePendiente)
            viewModel.cancelarLotePendiente()

            assertNull(viewModel.estado.value.lotePendiente)
            assertNull(viewModel.estado.value.resultadoLote)
            assertEquals(2, viewModel.estado.value.pendientes.size)
            assertEquals(
                EstadoAsociacion.SOSPECHOSA,
                AsociacionRepositorio(db).porId(datos.asociacionExactaId)?.estado,
            )
        }

    @Test
    fun `confirma mil asociaciones con progreso y permite restaurarlas`() =
        runBlocking {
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
            val canalId = sembrarCanal(fuenteId, "c1", "Canal Uno")
            val fuenteGuiaId =
                db.fuenteGuiaDao().insertar(
                    FuenteGuiaEntity(
                        nombre = "Guía",
                        usarRetencionGlobal = true,
                        creadoEn = AHORA,
                        actualizadoEn = AHORA,
                    ),
                )
            val filas =
                (0 until 1000).map { indice ->
                    AsociacionEntity(
                        canalId = canalId,
                        fuenteGuiaId = fuenteGuiaId,
                        channelIdTexto = "lote-$indice",
                        estado = EstadoAsociacion.PROPUESTA.valor,
                        origen = OrigenAsociacion.HEURISTICA.valor,
                        huellaVersion = 2,
                        senalesFuertes = "{}",
                        ultimaObservacion = AHORA,
                        actualizadaEn = AHORA,
                    )
                }
            val ids = db.asociacionDao().insertarTodos(filas)
            val repositorio = AsociacionRepositorio(db).also { it.reloj = { AHORA } }
            val eventos = mutableListOf<Pair<Int, Int>>()

            val resultado = repositorio.confirmarLote(ids) { hechos, total -> eventos += hechos to total }

            assertEquals(1000, resultado.afectadas)
            assertEquals(0 to 1000, eventos.first())
            assertEquals(1000 to 1000, eventos.last())
            assertTrue("El lote se procesa por partes con progreso intermedio", eventos.size > 2)
            assertTrue("El progreso nunca retrocede", eventos.zipWithNext().all { (a, b) -> b.first >= a.first })
            assertEquals(
                1000,
                db.asociacionDao().contarPorEstado(fuenteGuiaId, EstadoAsociacion.CONFIRMADA.valor),
            )

            repositorio.restaurarLote(resultado)

            assertEquals(
                1000,
                db.asociacionDao().contarPorEstado(fuenteGuiaId, EstadoAsociacion.PROPUESTA.valor),
            )
            assertEquals(
                0,
                db.asociacionDao().contarPorEstado(fuenteGuiaId, EstadoAsociacion.CONFIRMADA.valor),
            )
        }

    private fun crearViewModel(): GuiaViewModel {
        val asociaciones = AsociacionRepositorio(db).also { it.reloj = { AHORA } }
        val logo = CargadorLogo(leerLogo = { null }, descifrarUrl = { null }, descargar = { null })
        return GuiaViewModel(guia, asociaciones, logo).also { it.reloj = { AHORA } }
    }

    /** Espera real: Room consulta en hilos propios y no depende del reloj virtual. */
    private suspend fun esperar(condicion: () -> Boolean) {
        withTimeout(20_000) {
            while (!condicion()) delay(10)
        }
    }

    private suspend fun sembrarPendientes(): Datos {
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
        val canalExactoId = sembrarCanal(fuenteId, "c1", "Canal Uno")
        val canalDudosoId = sembrarCanal(fuenteId, "c2", "Canal Dos")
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
        val importada = db.asociacionDao().porFuente(fuenteGuiaId).single { it.channelIdTexto == "c1" }
        assertEquals(EstadoAsociacion.CONFIRMADA.valor, importada.estado)
        db.asociacionDao().actualizar(
            importada.copy(estado = EstadoAsociacion.SOSPECHOSA.valor, confirmadaEn = null),
        )
        val dudosaId =
            db.asociacionDao().insertar(
                AsociacionEntity(
                    canalId = canalDudosoId,
                    fuenteGuiaId = fuenteGuiaId,
                    channelIdTexto = "dudoso",
                    estado = EstadoAsociacion.PROPUESTA.valor,
                    origen = OrigenAsociacion.HEURISTICA.valor,
                    huellaVersion = 2,
                    senalesFuertes = SenalesFuertes(nombres = listOf("canal dudoso")).aJson(),
                    ultimaObservacion = AHORA,
                    actualizadaEn = AHORA,
                ),
            )
        return Datos(
            fuenteGuiaId = fuenteGuiaId,
            canalExactoId = canalExactoId,
            canalDudosoId = canalDudosoId,
            asociacionExactaId = importada.id,
            asociacionDudosaId = dudosaId,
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
        val canalExactoId: Long,
        val canalDudosoId: Long,
        val asociacionExactaId: Long,
        val asociacionDudosaId: Long,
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

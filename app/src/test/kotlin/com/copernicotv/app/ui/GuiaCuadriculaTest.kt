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
import com.copernicotv.app.data.db.entities.AparienciaEntity
import com.copernicotv.app.data.db.entities.CanalEntity
import com.copernicotv.app.data.db.entities.FavoritoEntity
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.app.data.db.entities.FuenteGuiaEntity
import com.copernicotv.app.data.db.entities.GrupoEntity
import com.copernicotv.app.data.db.entities.ListaEntity
import com.copernicotv.core.epg.EstadoAsociacion
import com.copernicotv.core.epg.LimitesRetencion
import com.copernicotv.core.epg.ventanaDia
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * S6: cuadrícula horaria por día sobre la guía publicada.
 *
 * Cubre el repositorio (Canales confirmados, Canales sin programas, elección de
 * Asociación cuando hay dos Fuentes, categoría y favorito) y el ViewModel
 * (cambio de día, «Ir a ahora» y filtros).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GuiaCuadriculaTest {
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
    fun `la cuadricula lista confirmados y deja vacio el canal sin programas`() =
        runBlocking {
            val fuenteId = fuente()
            val canalUno = canal(fuenteId, "c1", "Canal Uno")
            val canalDos = canal(fuenteId, "c2", "Canal Dos")
            val fuenteGuiaId = fuenteGuia()
            importar(
                fuenteGuiaId,
                canales = listOf("c1" to "Canal Uno", "c2" to "Canal Dos"),
                programas =
                    listOf(
                        ProgramaSemilla("c1", "Actual", AHORA.minusSeconds(1800), AHORA.plusSeconds(1800)),
                        ProgramaSemilla("c1", "Siguiente", AHORA.plusSeconds(1800), AHORA.plusSeconds(5400)),
                    ),
            )

            val filas = cuadriculaDe(fuenteGuiaId)

            assertEquals(2, filas.size)
            val uno = filas.single { it.canal.canalId == canalUno }
            assertEquals(listOf("Actual", "Siguiente"), uno.programas.map { it.titulo })
            val dos = filas.single { it.canal.canalId == canalDos }
            assertTrue("Un Canal sin guía queda en la cuadrícula sin programas", dos.programas.isEmpty())
        }

    @Test
    fun `cambiar de dia carga otro dia e ir a ahora vuelve a hoy`() =
        runBlocking {
            val fuenteId = fuente()
            canal(fuenteId, "c1", "Canal Uno")
            val fuenteGuiaId = fuenteGuia()
            importar(
                fuenteGuiaId,
                canales = listOf("c1" to "Canal Uno"),
                programas =
                    listOf(
                        ProgramaSemilla("c1", "Actual", AHORA.minusSeconds(1800), AHORA.plusSeconds(1800)),
                        ProgramaSemilla("c1", "Siguiente", AHORA.plusSeconds(1800), AHORA.plusSeconds(5400)),
                        ProgramaSemilla("c1", "Mañana", AHORA.plusSeconds(86_400), AHORA.plusSeconds(90_000)),
                    ),
            )
            val viewModel = crearViewModel()
            esperar {
                viewModel.estado.value.diaSeleccionado == HOY &&
                    viewModel.estado.value.cuadricula.singleOrNull()?.programas?.isNotEmpty() == true
            }
            assertEquals(listOf("Actual", "Siguiente"), titulos(viewModel))

            viewModel.seleccionarDia(DIA_SIGUIENTE)
            esperar { viewModel.estado.value.diaSeleccionado == DIA_SIGUIENTE && titulos(viewModel) == listOf("Mañana") }

            viewModel.irAhora()
            esperar {
                viewModel.estado.value.diaSeleccionado == HOY &&
                    titulos(viewModel) == listOf("Actual", "Siguiente")
            }
            assertEquals(1, viewModel.estado.value.irAhoraSolicitado)
        }

    @Test
    fun `con dos fuentes confirmadas la cuadricula elige la de menor fuenteGuiaId`() =
        runBlocking {
            val fuenteId = fuente()
            val canalUno = canal(fuenteId, "c1", "Canal Uno")
            val fuenteUno = fuenteGuia("Guía Uno")
            val fuenteDos = fuenteGuia("Guía Dos")
            assertTrue(fuenteUno < fuenteDos)
            importar(
                fuenteUno,
                canales = listOf("c1" to "Canal Uno"),
                programas =
                    listOf(
                        ProgramaSemilla("c1", "De Uno", AHORA.minusSeconds(1800), AHORA.plusSeconds(1800)),
                    ),
            )
            importar(
                fuenteDos,
                canales = listOf("c1" to "Canal Uno"),
                programas =
                    listOf(
                        ProgramaSemilla("c1", "De Dos", AHORA.minusSeconds(1800), AHORA.plusSeconds(1800)),
                    ),
            )

            val fila = cuadriculaDe(fuenteGuiaId = null).single { it.canal.canalId == canalUno }

            assertEquals(fuenteUno, fila.canal.fuenteGuiaId)
            assertEquals(listOf("De Uno"), fila.programas.map { it.titulo })
        }

    @Test
    fun `la cuadricula resuelve la categoria de la lista activa y el favorito`() =
        runBlocking {
            val fuenteId = fuente()
            val canalUno = canal(fuenteId, "c1", "Canal Uno")
            val fuenteGuiaId = fuenteGuia()
            importar(
                fuenteGuiaId,
                canales = listOf("c1" to "Canal Uno"),
                programas =
                    listOf(
                        ProgramaSemilla("c1", "Actual", AHORA.minusSeconds(1800), AHORA.plusSeconds(1800)),
                    ),
            )
            val listaId =
                db.listaDao().insertar(
                    ListaEntity(
                        fuenteId = fuenteId,
                        nombre = "Lista activa",
                        ubicacionCifrada = byteArrayOf(0x01),
                        ubicacionHmac = byteArrayOf(0x02),
                        esquema = "content",
                        orden = 0,
                        estado = "activa",
                        creadoEn = AHORA,
                        actualizadoEn = AHORA,
                    ),
                )
            val grupoId = db.grupoDao().insertar(GrupoEntity(listaId = listaId, nombre = "Deportes"))
            db.aparienciaDao().insertar(
                AparienciaEntity(
                    listaId = listaId,
                    canalId = canalUno,
                    grupoId = grupoId,
                    orden = 0,
                    clavePresentacion = "v2:c1",
                    repeticiones = 1,
                    creadoEn = AHORA,
                    actualizadoEn = AHORA,
                ),
            )
            db.favoritoDao().insertar(FavoritoEntity(canalId = canalUno, creadoEn = AHORA))

            val fila = cuadriculaDe(fuenteGuiaId).single { it.canal.canalId == canalUno }

            assertEquals("Deportes", fila.categoria)
            assertTrue(fila.favorito)
        }

    @Test
    fun `elegir la misma categoria la desactiva y favoritos alterna`() =
        runBlocking {
            val fuenteId = fuente()
            canal(fuenteId, "c1", "Canal Uno")
            val fuenteGuiaId = fuenteGuia()
            importar(
                fuenteGuiaId,
                canales = listOf("c1" to "Canal Uno"),
                programas =
                    listOf(
                        ProgramaSemilla("c1", "Actual", AHORA.minusSeconds(1800), AHORA.plusSeconds(1800)),
                    ),
            )
            val viewModel = crearViewModel()
            esperar { !viewModel.estado.value.cargando && viewModel.estado.value.diaSeleccionado == HOY }

            viewModel.seleccionarCategoria("Deportes")
            assertEquals("Deportes", viewModel.estado.value.categoriaFiltro)
            viewModel.seleccionarCategoria("Deportes")
            assertNull(viewModel.estado.value.categoriaFiltro)

            viewModel.seleccionarCategoria("Deportes")
            viewModel.seleccionarCategoria(null)
            assertNull(viewModel.estado.value.categoriaFiltro)

            viewModel.alternarSoloFavoritos()
            assertTrue(viewModel.estado.value.soloFavoritos)
            viewModel.alternarSoloFavoritos()
            assertFalse(viewModel.estado.value.soloFavoritos)
        }

    private suspend fun cuadriculaDe(fuenteGuiaId: Long?) =
        ventanaDia(HOY, ZoneOffset.UTC).let { ventana ->
            guia.cuadricula(fuenteGuiaId, ventana.inicio, ventana.fin)
        }

    private fun titulos(viewModel: GuiaViewModel): List<String> =
        viewModel.estado.value.cuadricula.singleOrNull()?.programas?.map { it.titulo }.orEmpty()

    private fun crearViewModel(): GuiaViewModel {
        val asociaciones = AsociacionRepositorio(db).also { it.reloj = { AHORA } }
        val logo = CargadorLogo(leerLogo = { null }, descifrarUrl = { null }, descargar = { null })
        return GuiaViewModel(guia, asociaciones, logo).also {
            it.reloj = { AHORA }
            it.zona = ZoneOffset.UTC
        }
    }

    private suspend fun importar(
        fuenteGuiaId: Long,
        canales: List<Pair<String, String>>,
        programas: List<ProgramaSemilla>,
    ) {
        epg.importar(fuenteGuiaId, ByteArrayInputStream(xml(canales, programas).toByteArray()))
        val asociaciones = db.asociacionDao().porFuente(fuenteGuiaId)
        assertEquals(canales.size, asociaciones.size)
        assertTrue(asociaciones.all { it.estado == EstadoAsociacion.CONFIRMADA.valor })
    }

    private suspend fun fuente(): Long =
        db.fuenteDao().insertar(
            FuenteEntity(
                nombre = "Fuente",
                estado = "activa",
                usarIntervaloGlobal = true,
                creadoEn = AHORA,
                actualizadoEn = AHORA,
            ),
        )

    private suspend fun canal(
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

    private suspend fun fuenteGuia(nombre: String = "Guía"): Long =
        db.fuenteGuiaDao().insertar(
            FuenteGuiaEntity(
                nombre = nombre,
                usarRetencionGlobal = true,
                creadoEn = AHORA,
                actualizadoEn = AHORA,
            ),
        )

    private fun xml(
        canales: List<Pair<String, String>>,
        programas: List<ProgramaSemilla>,
    ): String {
        val canalesXml =
            canales.joinToString("\n") { (id, nombre) ->
                """  <channel id="$id"><display-name>$nombre</display-name></channel>"""
            }
        val programasXml =
            programas.joinToString("\n") { programa ->
                """  <programme channel="${programa.canal}" start="${texto(programa.inicio)}" """ +
                    """stop="${texto(programa.fin)}"><title>${programa.titulo}</title></programme>"""
            }
        return """<?xml version="1.0" encoding="UTF-8"?><tv>$canalesXml$programasXml</tv>"""
    }

    private fun texto(instante: Instant): String =
        instante.toString().replace("-", "").replace(":", "").replace("T", "").replace("Z", " +0000")

    /** Espera real: Room consulta en hilos propios y no depende del reloj virtual. */
    private suspend fun esperar(condicion: () -> Boolean) {
        withTimeout(20_000) {
            while (!condicion()) delay(10)
        }
    }

    private data class ProgramaSemilla(
        val canal: String,
        val titulo: String,
        val inicio: Instant,
        val fin: Instant,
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
        val HOY: LocalDate = LocalDate.of(2026, 1, 1)
        val DIA_SIGUIENTE: LocalDate = LocalDate.of(2026, 1, 2)
    }
}

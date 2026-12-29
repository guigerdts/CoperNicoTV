package com.copernicotv.app.data

import android.content.Context
import androidx.paging.PagingSource
import androidx.paging.PagingSource.LoadResult
import androidx.paging.PagingState
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.AsociacionEntity
import com.copernicotv.app.data.db.entities.CanalEntity
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.app.data.db.entities.FuenteGuiaEntity
import com.copernicotv.app.data.db.entities.GeneracionGuiaEntity
import com.copernicotv.app.data.db.entities.ProgramaEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * S5: programa actual del catálogo. La consulta por lote trae solo programas
 * vigentes de Asociaciones confirmadas con generación publicada, y el
 * `PagingSource` envuelto enriquece cada página sin N+1.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProgramaActualCatalogoTest {
    private lateinit var db: AppDatabase
    private lateinit var repositorio: BusquedaCatalogoRepositorio
    private val canales = mutableMapOf<String, Long>()
    private val ahora: Instant = Instant.parse("2026-06-01T12:00:00Z")

    @Before
    fun abrir() {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repositorio = BusquedaCatalogoRepositorio(db)
        runBlocking { sembrar() }
    }

    @After
    fun cerrar() {
        db.close()
    }

    @Test
    fun `programasActuales trae solo confirmados con generacion publicada y vigentes`() {
        runBlocking {
            val programas = db.asociacionDao().programasActuales(canales.values.toList(), ahora)
            assertEquals(listOf("A", "B"), programas.mapNotNull { nombre(it.canalId) }.sorted())
            assertEquals(listOf("Actual A", "Actual B"), programas.map { it.titulo }.sorted())
            assertEquals(ahora.minusSeconds(1800), programas.first { it.titulo == "Actual A" }.inicio)
            assertEquals(ahora.plusSeconds(1800), programas.first { it.titulo == "Actual A" }.fin)
        }
    }

    @Test
    fun `el mapa de programas actuales se indexa por canal y descarta duplicados`() {
        runBlocking {
            val mapa = repositorio.programasActuales(canales.values.toList(), ahora)
            assertEquals(setOf(canales.getValue("A"), canales.getValue("B")), mapa.keys)
            assertEquals("Actual A", mapa.getValue(canales.getValue("A")).titulo)
            assertEquals("Actual B", mapa.getValue(canales.getValue("B")).titulo)
        }
    }

    @Test
    fun `programasSiguientes trae el proximo programa vigente por canal confirmado y publicado`() {
        runBlocking {
            val programas = db.asociacionDao().programasSiguientes(canales.values.toList(), ahora)
            assertEquals(listOf("Futuro A"), programas.map { it.titulo })
            assertEquals(canales.getValue("A"), programas.single().canalId)
            assertEquals(ahora.plusSeconds(1800), programas.single().inicio)
            assertEquals(ahora.plusSeconds(5400), programas.single().fin)
        }
    }

    @Test
    fun `el mapa de programas siguientes se indexa por canal y omite canales sin futuro`() {
        runBlocking {
            val mapa = repositorio.programasSiguientes(canales.values.toList(), ahora)
            assertEquals(setOf(canales.getValue("A")), mapa.keys)
            assertEquals("Futuro A", mapa.getValue(canales.getValue("A")).titulo)
        }
    }

    @Test
    fun `el paging source enriquecido completa la pagina con una sola consulta por lote`() {
        runBlocking {
            val base =
                FakeBasePagingSource(
                    LoadResult.Page(
                        data = listOf(canal(1), canal(2)),
                        prevKey = null,
                        nextKey = 2,
                    ),
                )
            var lotes = 0
            val fuente =
                EnriquecidoPagingSource(base) { ids ->
                    lotes++
                    assertEquals(listOf(1L, 2L), ids)
                    mapOf(1L to ProgramaActual("Actual", ahora, ahora.plusSeconds(3600)))
                }
            val resultado =
                fuente.load(
                    PagingSource.LoadParams.Refresh<Int>(key = 0, loadSize = 50, placeholdersEnabled = false),
                ) as PagingSource.LoadResult.Page
            assertEquals(1, lotes)
            assertEquals("Actual", resultado.data[0].programaActual?.titulo)
            assertNull(resultado.data[1].programaActual)
            assertEquals(2, resultado.nextKey)
        }
    }

    @Test
    fun `la invalidacion se propaga en ambos sentidos`() {
        val base = FakeBasePagingSource(LoadResult.Page(data = listOf(canal(1)), prevKey = null, nextKey = null))
        val fuente = EnriquecidoPagingSource(base) { emptyMap() }
        var fuenteInvalidada = false
        fuente.registerInvalidatedCallback { fuenteInvalidada = true }
        base.invalidate()
        assertTrue(fuenteInvalidada)

        val baseDos = FakeBasePagingSource(LoadResult.Page(data = listOf(canal(1)), prevKey = null, nextKey = null))
        val fuenteDos = EnriquecidoPagingSource(baseDos) { emptyMap() }
        var baseInvalidada = false
        baseDos.registerInvalidatedCallback { baseInvalidada = true }
        fuenteDos.invalidate()
        assertTrue(baseInvalidada)
    }

    @Test
    fun `si falla la consulta de programas la pagina se reporta como error`() {
        runBlocking {
            val base = FakeBasePagingSource(LoadResult.Page(data = listOf(canal(1)), prevKey = null, nextKey = null))
            val fuente =
                EnriquecidoPagingSource(base) { error("fallo controlado") }
            val resultado =
                fuente.load(
                    PagingSource.LoadParams.Refresh<Int>(key = 0, loadSize = 50, placeholdersEnabled = false),
                )
            assertTrue(resultado is PagingSource.LoadResult.Error)
        }
    }

    private fun canal(id: Long): CanalBusqueda = CanalBusqueda(id = id, nombre = "Canal $id", esFavorito = false, estaOculto = false)

    private fun nombre(canalId: Long): String? = canales.entries.firstOrNull { it.value == canalId }?.key

    private class FakeBasePagingSource(
        private val pagina: PagingSource.LoadResult.Page<Int, CanalBusqueda>,
    ) : PagingSource<Int, CanalBusqueda>() {
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, CanalBusqueda> = pagina

        override fun getRefreshKey(state: PagingState<Int, CanalBusqueda>): Int? = null
    }

    private suspend fun sembrar() {
        val fuenteId =
            db.fuenteDao().insertar(
                FuenteEntity(
                    nombre = "Fuente",
                    estado = "activa",
                    usarIntervaloGlobal = true,
                    creadoEn = ahora,
                    actualizadoEn = ahora,
                ),
            )
        listOf("A", "B", "C", "D").forEach { letra ->
            canales[letra] =
                db.canalDao().insertar(
                    CanalEntity(
                        fuenteId = fuenteId,
                        nombre = "Canal $letra",
                        urlStreamCifrada = byteArrayOf(0x01),
                        urlStreamHmac = byteArrayOf(0x02),
                        claveCanonica = "canon:$letra",
                        claveUnicidad = "canal:$letra",
                        claveDerivable = true,
                        creadoEn = ahora,
                        actualizadoEn = ahora,
                    ),
                )
        }

        val guiaPublicada =
            db.fuenteGuiaDao().insertar(
                FuenteGuiaEntity(
                    nombre = "Guía publicada",
                    generacionPublicadaId = 10,
                    usarRetencionGlobal = true,
                    creadoEn = ahora,
                    actualizadoEn = ahora,
                ),
            )
        val guiaSinPublicar =
            db.fuenteGuiaDao().insertar(
                FuenteGuiaEntity(
                    nombre = "Guía sin publicar",
                    generacionPublicadaId = null,
                    usarRetencionGlobal = true,
                    creadoEn = ahora,
                    actualizadoEn = ahora,
                ),
            )

        db.generacionGuiaDao().insertar(
            GeneracionGuiaEntity(
                id = GENERACION_PUBLICADA,
                fuenteGuiaId = guiaPublicada,
                version = "v1",
                estado = "publicada",
                creadoEn = ahora,
                publicadaEn = ahora,
            ),
        )
        db.generacionGuiaDao().insertar(
            GeneracionGuiaEntity(
                id = GENERACION_SIN_PUBLICAR,
                fuenteGuiaId = guiaSinPublicar,
                version = "v1",
                estado = "publicada",
                creadoEn = ahora,
                publicadaEn = ahora,
            ),
        )
        asociar(canales.getValue("A"), guiaPublicada, "guia-a", "confirmada")
        asociar(canales.getValue("B"), guiaPublicada, "guia-b", "confirmada")
        asociar(canales.getValue("C"), guiaPublicada, "guia-c", "sospechosa")
        asociar(canales.getValue("D"), guiaSinPublicar, "guia-d", "confirmada")

        db.programaDao().insertarTodos(
            listOf(
                programa(GENERACION_PUBLICADA, guiaPublicada, "guia-a", "Pasado A", -7200, -3600),
                programa(GENERACION_PUBLICADA, guiaPublicada, "guia-a", "Actual A", -1800, 1800),
                programa(GENERACION_PUBLICADA, guiaPublicada, "guia-a", "Futuro A", 1800, 5400),
                programa(GENERACION_PUBLICADA, guiaPublicada, "guia-b", "Actual B", -600, 2400),
                programa(GENERACION_PUBLICADA, guiaPublicada, "guia-c", "Actual C", -600, 2400),
                programa(GENERACION_SIN_PUBLICAR, guiaSinPublicar, "guia-d", "Actual D", -600, 2400),
            ),
        )
    }

    private suspend fun asociar(
        canalId: Long,
        fuenteGuiaId: Long,
        channelIdTexto: String,
        estado: String,
    ) {
        db.asociacionDao().insertar(
            AsociacionEntity(
                canalId = canalId,
                fuenteGuiaId = fuenteGuiaId,
                channelIdTexto = channelIdTexto,
                estado = estado,
                origen = "m3u",
                huellaVersion = 1,
                senalesFuertes = "[]",
                ultimaObservacion = ahora,
                confirmadaEn = if (estado == "confirmada") ahora else null,
                actualizadaEn = ahora,
            ),
        )
    }

    private fun programa(
        generacionId: Long,
        fuenteGuiaId: Long,
        channelIdTexto: String,
        titulo: String,
        inicioSegundos: Long,
        finSegundos: Long,
    ): ProgramaEntity =
        ProgramaEntity(
            generacionId = generacionId,
            fuenteGuiaId = fuenteGuiaId,
            channelIdTexto = channelIdTexto,
            titulo = titulo,
            inicio = ahora.plusSeconds(inicioSegundos),
            fin = ahora.plusSeconds(finSegundos),
        )

    private companion object {
        const val GENERACION_PUBLICADA = 10L
        const val GENERACION_SIN_PUBLICAR = 11L
    }
}

package com.copernicotv.app.data

import android.content.Context
import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.AparienciaEntity
import com.copernicotv.app.data.db.entities.CanalEntity
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.app.data.db.entities.GrupoEntity
import com.copernicotv.app.data.db.entities.ListaEntity
import com.copernicotv.core.catalogo.PaisDerivado
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * S4: país derivado de `group-title` con formato "País | Categoría" cuando
 * falta `tvg-country`. El país derivado se ofrece en el filtro y acota el
 * catálogo igual que `tvg-country`, sin mezclar canales que ya declaran país.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PaisDerivadoCatalogoTest {
    private lateinit var db: AppDatabase
    private lateinit var repositorio: BusquedaCatalogoRepositorio
    private val ids = mutableMapOf<String, Long>()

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
    fun `los paises visibles unen tvg-country y paises derivados sin duplicados`() {
        runBlocking {
            assertEquals(
                listOf("AR", "BRASIL", "CO", "ESTADOS UNIDOS", "MÉXICO", "PERÚ"),
                repositorio.paisesDeListaActiva().first(),
            )
        }
    }

    @Test
    fun `el filtro de pais derivado encuentra canales sin tvg-country`() {
        runBlocking {
            val esperado = listOf("A", "C").map { ids.getValue(it) }.sorted()
            assertEquals(esperado, cargar(pais = "PERÚ").map { it.id }.sorted())
            assertEquals(esperado, cargar(pais = "perú").map { it.id }.sorted())
            assertEquals(esperado, todos(pais = "PERÚ").map { it.id }.sorted())
        }
    }

    @Test
    fun `el filtro de pais derivado distingue acentos y espacios del group-title`() {
        runBlocking {
            assertEquals(listOf("J"), nombres(cargar(pais = "BRASIL")))
            assertEquals(listOf("E"), nombres(cargar(pais = "ESTADOS UNIDOS")))
            assertEquals(listOf("I"), nombres(cargar(pais = "MÉXICO")))
        }
    }

    @Test
    fun `un canal con tvg-country no aparece por el pais derivado de su group-title`() {
        runBlocking {
            assertEquals(listOf("B"), nombres(cargar(pais = "AR")))
            assertTrue(cargar(pais = "PERÚ").none { it.id == ids.getValue("B") })
        }
    }

    @Test
    fun `los group-title no derivables no son pais y no filtran`() {
        runBlocking {
            assertTrue(cargar(pais = "TV").isEmpty())
            assertTrue(cargar(pais = "CINE").isEmpty())
            assertTrue(cargar(pais = "A").isEmpty())
            val todosSinFiltro = nombres(todos(pais = null))
            assertTrue(todosSinFiltro.contains("D"))
            assertTrue(todosSinFiltro.contains("F"))
            assertTrue(todosSinFiltro.contains("H"))
        }
    }

    private fun nombres(filas: List<CanalBusqueda>): List<String> =
        filas.mapNotNull { fila -> ids.entries.firstOrNull { it.value == fila.id }?.key }.sorted()

    private suspend fun prefijos(pais: String?): List<String> =
        PaisDerivado.prefijosPara(pais, db.canalDao().groupTitlesDeListaActiva().first())

    private suspend fun cargar(pais: String?): List<CanalBusqueda> {
        val source =
            db.canalDao().buscarEnListaActiva(
                texto = "",
                patron = "%",
                grupoId = null,
                pais = pais,
                soloFavoritos = false,
                incluirOcultos = false,
                prefijosDerivados = prefijos(pais),
            )
        val resultado =
            source.load(
                PagingSource.LoadParams.Refresh<Int>(
                    key = 0,
                    loadSize = 50,
                    placeholdersEnabled = false,
                ),
            )
        assertTrue(resultado is PagingSource.LoadResult.Page)
        return (resultado as PagingSource.LoadResult.Page<Int, CanalBusqueda>).data
    }

    private suspend fun todos(pais: String?): List<CanalBusqueda> =
        db.canalDao().buscarEnListaActivaTodos(
            texto = "",
            patron = "%",
            grupoId = null,
            pais = pais,
            soloFavoritos = false,
            incluirOcultos = false,
            prefijosDerivados = prefijos(pais),
        )

    private suspend fun sembrar() {
        val ahora = Instant.parse("2026-01-01T00:00:00Z")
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
                    creadoEn = ahora,
                    actualizadoEn = ahora,
                ),
            )
        val grupoId =
            db.grupoDao().insertar(GrupoEntity(listaId = listaId, nombre = "Grupo"))

        val filas =
            listOf(
                Triple("A", null, "Perú | Deportes"),
                Triple("B", "tvg-country=AR", "Perú | Deportes"),
                Triple("C", null, "perú | Series"),
                Triple("D", null, "🎬 | CINE"),
                Triple("E", null, "Estados Unidos | Series"),
                Triple("F", null, null),
                Triple("G", "tvg-country=CO", null),
                Triple("H", null, "A | B"),
                Triple("I", null, "México | Cine"),
                Triple("J", null, "BRASIL | ENTRETENIMIENTO "),
            )
        filas.forEachIndexed { indice, (nombre, atributos, groupTitle) ->
            val canalId =
                db.canalDao().insertar(
                    CanalEntity(
                        fuenteId = fuenteId,
                        nombre = nombre,
                        urlStreamCifrada = byteArrayOf(0x01),
                        urlStreamHmac = byteArrayOf(0x02),
                        claveCanonica = "canon:$nombre",
                        claveUnicidad = "canal:$nombre",
                        claveDerivable = true,
                        atributosExtra = atributos,
                        creadoEn = ahora,
                        actualizadoEn = ahora,
                    ),
                )
            ids[nombre] = canalId
            db.aparienciaDao().insertar(
                AparienciaEntity(
                    listaId = listaId,
                    canalId = canalId,
                    grupoId = grupoId,
                    orden = indice + 1,
                    groupTitle = groupTitle,
                    clavePresentacion = "presentacion:v2:$nombre",
                    repeticiones = 1,
                    creadoEn = ahora,
                    actualizadoEn = ahora,
                ),
            )
        }
    }
}

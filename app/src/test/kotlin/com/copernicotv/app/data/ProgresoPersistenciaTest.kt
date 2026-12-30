package com.copernicotv.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.AparienciaEntity
import com.copernicotv.app.data.db.entities.CanalEntity
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.app.data.db.entities.GrupoEntity
import com.copernicotv.app.data.db.entities.ListaEntity
import kotlinx.coroutines.runBlocking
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
import java.time.Instant

/** Persistencia y reglas del progreso de reproducción en Room v6 (S19). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProgresoPersistenciaTest {
    private lateinit var db: AppDatabase
    private lateinit var repositorio: ProgresoRepositorio
    private var fuenteId: Long = 0L
    private var listaId: Long = 0L

    private val ahora: Instant = Instant.parse("2026-03-01T00:00:00Z")

    @Before
    fun abrir() {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repositorio = ProgresoRepositorio(db)
    }

    @After
    fun cerrar() {
        db.close()
    }

    @Test
    fun `guarda y recupera la posicion de una pelicula`() {
        runBlocking {
            val canalId = sembrarCanal("Pelicula 2020")
            val vista =
                repositorio.guardar(
                    canalId = canalId,
                    nombre = "Pelicula 2020",
                    posicionMs = 21 * 60_000L,
                    duracionMs = 60 * 60_000L,
                    ahora = ahora,
                )

            assertNotNull(vista)
            assertEquals(21 * 60_000L, vista?.posicionMs)
            assertFalse(checkNotNull(vista).visto)
            assertNull(vista.serieClave)
            assertEquals(21 * 60_000L, repositorio.posicionParaReanudar(canalId))
        }
    }

    @Test
    fun `el vivo no guarda progreso`() {
        runBlocking {
            val canalId = sembrarCanal("Canal en vivo")

            assertNull(repositorio.guardar(canalId, "Canal en vivo", 5_000L, 0L, ahora))
            assertNull(repositorio.porCanal(canalId))
        }
    }

    @Test
    fun `marca visto al noventa por ciento y deja de ofrecer reanudar`() {
        runBlocking {
            val canalId = sembrarCanal("Pelicula vista")
            val vista =
                repositorio.guardar(
                    canalId = canalId,
                    nombre = "Pelicula vista",
                    posicionMs = 54 * 60_000L,
                    duracionMs = 60 * 60_000L,
                    ahora = ahora,
                )

            assertTrue(checkNotNull(vista).visto)
            assertNull(repositorio.posicionParaReanudar(canalId))
        }
    }

    @Test
    fun `reiniciar borra el progreso para empezar desde el inicio`() {
        runBlocking {
            val canalId = sembrarCanal("Pelicula reiniciada")
            repositorio.guardar(canalId, "Pelicula reiniciada", 21 * 60_000L, 60 * 60_000L, ahora)

            repositorio.reiniciar(canalId)

            assertNull(repositorio.porCanal(canalId))
        }
    }

    @Test
    fun `el progreso sobrevive a actualizar el canal de la lista`() {
        runBlocking {
            val canalId = sembrarCanal("Pelicula")
            repositorio.guardar(canalId, "Pelicula", 21 * 60_000L, 60 * 60_000L, ahora)
            val canal = checkNotNull(db.canalDao().porId(canalId))

            db.canalDao().actualizar(canal.copy(nombre = "Pelicula actualizada", actualizadoEn = ahora.plusSeconds(60)))

            assertEquals(21 * 60_000L, repositorio.porCanal(canalId)?.posicionMs)
            assertEquals(canalId, db.canalDao().porId(canalId)?.id)
        }
    }

    @Test
    fun `eliminar el canal retira su progreso por la cascada`() {
        runBlocking {
            val canalId = sembrarCanal("Pelicula eliminada")
            repositorio.guardar(canalId, "Pelicula eliminada", 21 * 60_000L, 60 * 60_000L, ahora)

            db.canalDao().eliminar(canalId)

            assertNull(repositorio.porCanal(canalId))
        }
    }

    @Test
    fun `cuenta capitulos vistos y ofrece el siguiente de la serie`() {
        runBlocking {
            asegurarLista()
            val grupoId = db.grupoDao().insertar(GrupoEntity(listaId = listaId, nombre = "⭐ TELESERIES"))
            val episodio1 = sembrarCanal("Show S01E01", grupoId, orden = 0)
            val episodio2 = sembrarCanal("Show S01E02", grupoId, orden = 1)
            sembrarCanal("Show S02E01", grupoId, orden = 2)
            sembrarCanal("Otra Serie 01x01", grupoId, orden = 3)

            val vista1 =
                checkNotNull(
                    repositorio.guardar(episodio1, "Show S01E01", 57 * 60_000L, 60 * 60_000L, ahora),
                )

            assertTrue(vista1.visto)
            assertEquals("show", vista1.serieClave)
            assertEquals(1, repositorio.capitulosVistos("show"))
            val siguiente = repositorio.siguienteCapitulo(episodio1)
            assertEquals(episodio2, siguiente?.canalId)
            assertEquals(2, siguiente?.marca?.episodio)
        }
    }

    @Test
    fun `las variantes de marca comparten la clave de serie guardada`() {
        runBlocking {
            asegurarLista()
            val grupoId = db.grupoDao().insertar(GrupoEntity(listaId = listaId, nombre = "⭐ SERIES   NETFLIX"))
            val sxx = sembrarCanal("Los 100 (2014) S01 Los 100 (2014) - S01E01 - Episodio 1", grupoId, orden = 0)
            val xx = sembrarCanal("Los 100 (2014) 01x01", grupoId, orden = 1)

            val primera =
                checkNotNull(
                    repositorio.guardar(
                        sxx,
                        "Los 100 (2014) S01 Los 100 (2014) - S01E01 - Episodio 1",
                        0L,
                        3_600_000L,
                        ahora,
                    ),
                )
            val segunda = checkNotNull(repositorio.guardar(xx, "Los 100 (2014) 01x01", 0L, 3_600_000L, ahora))

            assertEquals("los 100 2014", primera.serieClave)
            assertEquals(primera.serieClave, segunda.serieClave)
        }
    }

    private suspend fun asegurarLista() {
        if (fuenteId != 0L) return
        fuenteId =
            db.fuenteDao().insertar(
                FuenteEntity(
                    nombre = "Fuente",
                    estado = "activa",
                    usarIntervaloGlobal = true,
                    creadoEn = ahora,
                    actualizadoEn = ahora,
                ),
            )
        listaId =
            db.listaDao().insertar(
                ListaEntity(
                    fuenteId = fuenteId,
                    nombre = "Lista",
                    ubicacionCifrada = ByteArray(8),
                    ubicacionHmac = ByteArray(32),
                    esquema = "content",
                    orden = 0,
                    estado = "activa",
                    creadoEn = ahora,
                    actualizadoEn = ahora,
                ),
            )
    }

    private suspend fun sembrarCanal(
        nombre: String,
        grupoId: Long? = null,
        orden: Int = 0,
    ): Long {
        asegurarLista()
        val canalId =
            db.canalDao().insertar(
                CanalEntity(
                    fuenteId = fuenteId,
                    nombre = nombre,
                    urlStreamCifrada = byteArrayOf(1, 2, 3),
                    urlStreamHmac = ByteArray(32),
                    claveCanonica = "canon:$nombre",
                    claveUnicidad = "canon:$nombre",
                    claveDerivable = true,
                    creadoEn = ahora,
                    actualizadoEn = ahora,
                ),
            )
        db.aparienciaDao().insertar(
            AparienciaEntity(
                listaId = listaId,
                canalId = canalId,
                grupoId = grupoId,
                orden = orden,
                groupTitle = "Grupo",
                tvgName = nombre,
                clavePresentacion = "pres:$nombre",
                repeticiones = 1,
                creadoEn = ahora,
                actualizadoEn = ahora,
            ),
        )
        return canalId
    }
}

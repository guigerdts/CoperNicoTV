package com.copernicotv.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.copernicotv.app.AlmacenClaveDatosEnMemoria
import com.copernicotv.app.ClavesEnMemoria
import com.copernicotv.app.crypto.ClavesDatos
import com.copernicotv.app.data.actualizacion.CausasActualizacion
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.CanalEntity
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.app.data.db.entities.ListaEntity
import com.copernicotv.core.crypto.CifradoAes
import com.copernicotv.core.identity.EstadoCanal
import com.copernicotv.core.m3u.ImportadorM3U
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * D-04: una actualización de catálogo y un alta de conexión concurrentes no
 * pueden dejar al segundo esperando minutos por el escritor SQLite.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class D04ConcurrenciaTest {
    private lateinit var db: AppDatabase
    private lateinit var actualizacion: ActualizacionRepositorio
    private lateinit var conexiones: ConexionRepositorio
    private val claves = ClavesEnMemoria()
    private val clavesDatos = ClavesDatos(claves, AlmacenClaveDatosEnMemoria())
    private val contexto: Context = ApplicationProvider.getApplicationContext()
    private var fuenteId = 0L
    private var listaId = 0L

    @Before
    fun abrir() {
        db =
            Room
                .inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        val indice = IndiceHmacRepositorio(db, claves)
        actualizacion = ActualizacionRepositorio(db, claves, clavesDatos, indice, contexto)
        conexiones = ConexionRepositorio(db, claves, clavesDatos, indice)
        runBlocking {
            indice.inicializarLegitimamente()
            sembrar()
        }
    }

    @Test
    fun `actualizacion y alta de conexion terminan sin espera prolongada`() =
        runBlocking {
            val ahora = Instant.parse("2026-01-01T00:00:00Z")
            val m3u =
                buildString {
                    appendLine("#EXTM3U")
                    repeat(10) { i ->
                        appendLine("#EXTINF:-1 tvg-id=\"nuevo-$i\" group-title=\"G\",Nuevo $i")
                        appendLine("https://ejemplo.test/nuevo-$i.m3u8")
                    }
                }
            val importado = ImportadorM3U.importar(m3u, claves.crearClaveHmac(1))
            val actualizar =
                async(Dispatchers.IO) {
                    actualizacion.actualizarConImportado(listaId, importado, CausasActualizacion.MANUAL)
                }
            val alta =
                async(Dispatchers.IO) {
                    conexiones.crearM3U(FormularioM3U(nombre = "Concurrente", urlLista = "https://ejemplo.test/lista.m3u"))
                }
            withTimeout(30_000) {
                assertEquals("completada", actualizar.await().resultado)
                assertTrue(alta.await() is ResultadoConexion.Creada)
            }
            assertEquals(1, db.conexionDao().contar())
            assertTrue(db.canalDao().contarPorFuente(fuenteId) >= 2_000)
            assertEquals(2_010, db.canalDao().contarPorFuente(fuenteId))
        }

    private suspend fun sembrar() {
        val ahora = Instant.parse("2026-01-01T00:00:00Z")
        fuenteId =
            db.fuenteDao().insertar(
                FuenteEntity(
                    nombre = "Fuente concurrente",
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
                    nombre = "Lista concurrente",
                    ubicacionCifrada =
                        CifradoAes.cifrar(
                            claves.claveAes,
                            CifradoAes.aad("Lista", "ubicacion_cifrada"),
                            "content://prueba/concurrente.m3u".toByteArray(),
                        ),
                    ubicacionHmac = ByteArray(32),
                    esquema = "content",
                    orden = 0,
                    estado = "activa",
                    creadoEn = ahora,
                    actualizadoEn = ahora,
                ),
            )
        val canales =
            (0 until 2_000).map { i ->
                CanalEntity(
                    fuenteId = fuenteId,
                    nombre = "Canal $i",
                    urlStreamCifrada = byteArrayOf(0x01),
                    urlStreamHmac = "hmac:v1:seed:$i".toByteArray(Charsets.UTF_8),
                    tvgId = "g-$i",
                    claveCanonica = "canon:v2:" + i.toString(16).padStart(64, '0'),
                    claveUnicidad = "tvg:v1:g-$i",
                    claveDerivable = true,
                    estado = EstadoCanal.A,
                    creadoEn = ahora,
                    actualizadoEn = ahora,
                )
            }
        db.canalDao().insertarTodos(canales)
    }
}

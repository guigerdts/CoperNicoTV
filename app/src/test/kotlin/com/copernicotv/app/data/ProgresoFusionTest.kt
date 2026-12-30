package com.copernicotv.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.CanalEntity
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.core.identity.EstadoCanal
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

/** El progreso de reproducción se conserva al fusionar Canales (S19). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProgresoFusionTest {
    private lateinit var db: AppDatabase
    private lateinit var fusion: FusionRepositorio
    private lateinit var progreso: ProgresoRepositorio
    private var fuenteId: Long = 0L

    private val ahora: Instant = Instant.parse("2026-03-01T00:00:00Z")

    @Before
    fun abrir() {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        fusion = FusionRepositorio(db)
        progreso = ProgresoRepositorio(db)
        runBlocking {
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
        }
    }

    @After
    fun cerrar() {
        db.close()
    }

    @Test
    fun `traslada el progreso cuando solo lo tiene la perdedora`() {
        runBlocking {
            val superviviente = crearCanal("Pelicula", "canon:uno")
            val perdedora = crearCanal("Pelicula", "canon:dos")
            progreso.guardar(perdedora, "Pelicula", 21 * 60_000L, 60 * 60_000L, ahora)
            val plan = planear(superviviente, perdedora)

            assertTrue(plan.progreso is ProgresoFusion.SoloPerdedora)
            val resultado = fusion.confirmar(plan)

            assertTrue(resultado is ResultadoConfirmacionFusion.Confirmada)
            assertEquals(21 * 60_000L, progreso.porCanal(superviviente)?.posicionMs)
            assertNull(progreso.porCanal(perdedora))
        }
    }

    @Test
    fun `cuando ambas tienen progreso conserva el mas reciente`() {
        runBlocking {
            val superviviente = crearCanal("Pelicula", "canon:tres")
            val perdedora = crearCanal("Pelicula", "canon:cuatro")
            progreso.guardar(superviviente, "Pelicula", 10 * 60_000L, 60 * 60_000L, ahora)
            progreso.guardar(perdedora, "Pelicula", 30 * 60_000L, 60 * 60_000L, ahora.plusSeconds(60))
            val plan = planear(superviviente, perdedora)

            assertEquals(
                ProgresoFusion.Ambas(ahora.plusSeconds(60), LadoFusion.PERDEDORA),
                plan.progreso,
            )
            val resultado = fusion.confirmar(plan)

            assertTrue(resultado is ResultadoConfirmacionFusion.Confirmada)
            assertEquals(30 * 60_000L, progreso.porCanal(superviviente)?.posicionMs)
            assertNull(progreso.porCanal(perdedora))
        }
    }

    private suspend fun crearCanal(
        nombre: String,
        claveCanonica: String,
    ): Long =
        db.canalDao().insertar(
            CanalEntity(
                fuenteId = fuenteId,
                nombre = nombre,
                urlStreamCifrada = byteArrayOf(1, 2, 3),
                urlStreamHmac = ByteArray(32),
                claveCanonica = claveCanonica,
                claveUnicidad = null,
                claveDerivable = true,
                estado = EstadoCanal.B,
                creadoEn = ahora,
                actualizadoEn = ahora,
            ),
        )

    private suspend fun planear(
        supervivienteId: Long,
        perdedoraId: Long,
    ): PlanFusion = (fusion.planear(supervivienteId, perdedoraId) as ResultadoPlanFusion.Listo).plan
}

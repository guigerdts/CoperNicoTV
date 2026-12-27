package com.copernicotv.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.printToString
import com.copernicotv.app.crypto.ClavesApp
import com.copernicotv.app.data.EpgRepositorio
import com.copernicotv.app.data.IndiceHmacRepositorio
import com.copernicotv.app.data.PreferenciasRetencion
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.CanalEntity
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.app.data.db.entities.FuenteGuiaEntity
import com.copernicotv.app.ui.TAG_DETALLE_GUIA
import com.copernicotv.app.ui.TAG_GUIA
import com.copernicotv.app.ui.TAG_SIN_GUIA
import com.copernicotv.app.ui.tagAsociacionPendiente
import com.copernicotv.app.ui.tagCanalGuia
import com.copernicotv.app.ui.tagProgramaGuia
import com.copernicotv.app.ui.tagRevocarAsociacion
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.ByteArrayInputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/**
 * S25, S26, S28 y S27d/S27e en el emulador: una importación con `tvg-id` único
 * confirma la Asociación automáticamente y publica el Canal con
 * actual/siguiente y la vista temporal sin pasos manuales; una Asociación
 * `sospechosa` se ofrece para revocarla desde la pantalla Guía.
 *
 * La semilla recorre `EpgRepositorio.importar`, que es el camino de producción
 * que crea la Asociación; no se escribe la Asociación por DAO ni se confirma
 * por repositorio.
 */
@HiltAndroidTest
class GuiaUiTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject
    lateinit var db: AppDatabase

    @Inject
    lateinit var claves: ClavesApp

    @Inject
    lateinit var preferenciasRetencion: PreferenciasRetencion

    @Before
    fun preparar() {
        hiltRule.inject()
        db.clearAllTables()
    }

    @Test
    fun laImportacionUnicaConfirmaYPublicaActualSiguiente() {
        val datos = runBlocking { sembrar() }

        abrirGuia()
        esperarTag(tagCanalGuia(datos.canalId))
        composeRule.onNodeWithTag(tagCanalGuia(datos.canalId)).performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Ahora: Actual").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("Siguiente: Siguiente").onFirst().assertIsDisplayed()

        composeRule.onNodeWithTag(tagCanalGuia(datos.canalId)).performClick()
        esperarTag(tagProgramaGuia(datos.programaActualId))
        composeRule.onNodeWithTag(tagProgramaGuia(datos.programaActualId)).performClick()

        esperarTag(TAG_DETALLE_GUIA)
        composeRule.onNodeWithTag(TAG_DETALLE_GUIA).assertIsDisplayed()
        composeRule.onAllNodesWithText("Actual").onFirst().assertIsDisplayed()
    }

    @Test
    fun laAsociacionSospechosaSeRevocaDesdeLaGuiaYNoPublicaElCanal() {
        val datos = runBlocking { sembrarSospechosa() }

        abrirGuia()
        esperarTag(tagAsociacionPendiente(datos.asociacionId))
        composeRule.onAllNodesWithText("Estado: sospechosa").onFirst().assertIsDisplayed()
        composeRule.onNodeWithTag(tagRevocarAsociacion(datos.asociacionId)).performClick()

        composeRule.waitUntil(TIEMPO_ESPERA) {
            composeRule.onAllNodesWithTag(tagAsociacionPendiente(datos.asociacionId)).fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag(TAG_SIN_GUIA).assertIsDisplayed()
        composeRule.onAllNodesWithTag(tagCanalGuia(datos.canalId)).fetchSemanticsNodes().let {
            assertEquals("Una revocada no publica el Canal", 0, it.size)
        }
    }

    private fun abrirGuia() {
        esperarTag(TAG_GUIA)
        composeRule.onNodeWithTag(TAG_GUIA).performScrollTo().performClick()
    }

    private suspend fun sembrar(): DatosGuia {
        val ahora = Instant.now()
        val canalId = sembrarCanal(ahora)
        val fuenteGuiaId = sembrarFuenteGuia(ahora)
        val repositorio = EpgRepositorio(db, IndiceHmacRepositorio(db, claves), preferenciasRetencion)
        val resumen =
            repositorio.importar(
                fuenteGuiaId = fuenteGuiaId,
                entrada = ByteArrayInputStream(xml(ahora).toByteArray()),
            )
        assertEquals("La importación procesa los dos programas", 2, resumen.programas)
        val generacionId = requireNotNull(resumen.generacionId)
        val asociacion = db.asociacionDao().porFuente(fuenteGuiaId).single()
        assertEquals("La importación confirma la coincidencia única", "confirmada", asociacion.estado)
        val programas =
            db.programaDao().enIntervalo(
                generacionId = generacionId,
                channelId = "c1",
                desde = ahora.minusSeconds(3600),
                hasta = ahora.plusSeconds(7200),
            )
        assertEquals("Los dos programas quedan publicados", 2, programas.size)
        return DatosGuia(
            canalId = canalId,
            asociacionId = asociacion.id,
            programaActualId = programas.single { it.titulo == "Actual" }.id,
            fuenteGuiaId = fuenteGuiaId,
            ahora = ahora,
        )
    }

    private suspend fun sembrarSospechosa(): DatosGuia {
        val datos = sembrar()
        val repositorio = EpgRepositorio(db, IndiceHmacRepositorio(db, claves), preferenciasRetencion)
        repositorio.importar(
            fuenteGuiaId = datos.fuenteGuiaId,
            entrada =
                ByteArrayInputStream(
                    xml(datos.ahora, nombreCanal = "Otro Nombre Totalmente Distinto").toByteArray(),
                ),
        )
        val asociacion = db.asociacionDao().porId(datos.asociacionId)
        assertEquals("La reimportación contradictoria pasa a sospechosa", "sospechosa", asociacion?.estado)
        return datos
    }

    private suspend fun sembrarCanal(ahora: Instant): Long {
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
        return db.canalDao().insertar(
            CanalEntity(
                fuenteId = fuenteId,
                nombre = "Canal Guía",
                urlStreamCifrada = byteArrayOf(0x01),
                urlStreamHmac = byteArrayOf(0x02),
                tvgId = "c1",
                claveDerivable = false,
                creadoEn = ahora,
                actualizadoEn = ahora,
            ),
        )
    }

    private suspend fun sembrarFuenteGuia(ahora: Instant): Long =
        db.fuenteGuiaDao().insertar(
            FuenteGuiaEntity(
                nombre = "Guía",
                usarRetencionGlobal = true,
                creadoEn = ahora,
                actualizadoEn = ahora,
            ),
        )

    private fun xml(
        ahora: Instant,
        nombreCanal: String = "Canal Guía",
    ): String {
        val actualInicio = ahora.minusSeconds(1800)
        val actualFin = ahora.plusSeconds(1800)
        val siguienteFin = ahora.plusSeconds(5400)
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <channel id="c1"><display-name>$nombreCanal</display-name></channel>
              <programme channel="c1" start="${texto(actualInicio)}" stop="${texto(actualFin)}">
                <title>Actual</title>
              </programme>
              <programme channel="c1" start="${texto(actualFin)}" stop="${texto(siguienteFin)}">
                <title>Siguiente</title>
              </programme>
            </tv>
            """.trimIndent()
    }

    /**
     * XMLTV usa `yyyyMMddHHmmss +ZZZZ`, sin fracción de segundo.
     *
     * `Instant.toString()` incluye nanosegundos cuando el reloj los tiene; el
     * parser descarta un programa con una fecha inválida, así que se formatea
     * truncando a segundos en lugar de recortar la cadena ISO a mano.
     */
    private fun texto(instante: Instant): String = FORMATO_XMLTV.format(instante)

    private fun esperarTag(tag: String) {
        val fallo =
            runCatching {
                composeRule.waitUntil(TIEMPO_ESPERA) {
                    composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
                }
            }.exceptionOrNull()
        if (fallo != null) {
            throw AssertionError(
                "No apareció el nodo '$tag'.\nÁrbol de semántica:\n${arbol()}",
                fallo,
            )
        }
    }

    private fun arbol(): String =
        runCatching { composeRule.onRoot().printToString() }
            .getOrElse { "no disponible: ${it::class.simpleName}" }

    private data class DatosGuia(
        val canalId: Long,
        val asociacionId: Long,
        val programaActualId: Long,
        val fuenteGuiaId: Long,
        val ahora: Instant,
    )

    private companion object {
        const val TIEMPO_ESPERA = 15_000L

        val FORMATO_XMLTV: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss Z").withZone(ZoneOffset.UTC)
    }
}

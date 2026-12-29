package com.copernicotv.app

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.requestFocus
import androidx.test.espresso.Espresso
import com.copernicotv.app.data.PreferenciasOrden
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.AparienciaEntity
import com.copernicotv.app.data.db.entities.CanalEntity
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.app.data.db.entities.GrupoEntity
import com.copernicotv.app.data.db.entities.HistorialEntity
import com.copernicotv.app.data.db.entities.ListaEntity
import com.copernicotv.app.ui.PREFIJO_TAG_CANAL
import com.copernicotv.app.ui.PREFIJO_TAG_MODO_OPCION
import com.copernicotv.app.ui.PREFIJO_TAG_RECIENTE
import com.copernicotv.app.ui.PREFIJO_TAG_SECCION_GRUPO
import com.copernicotv.app.ui.TAG_ACCESO_RAPIDO
import com.copernicotv.app.ui.TAG_ACCIONES_CANAL
import com.copernicotv.app.ui.TAG_ACCION_BAJAR
import com.copernicotv.app.ui.TAG_ACCION_CERRAR
import com.copernicotv.app.ui.TAG_ACCION_EDITAR
import com.copernicotv.app.ui.TAG_ACCION_ELIMINAR
import com.copernicotv.app.ui.TAG_ACCION_FAVORITO
import com.copernicotv.app.ui.TAG_ACCION_OCULTO
import com.copernicotv.app.ui.TAG_CONFIRMAR_ELIMINAR
import com.copernicotv.app.ui.TAG_DIALOGO_GUARDAR
import com.copernicotv.app.ui.TAG_DIALOGO_NOMBRE
import com.copernicotv.app.ui.TAG_DIALOGO_URL
import com.copernicotv.app.ui.TAG_DIRECCION
import com.copernicotv.app.ui.TAG_ELIMINAR_LISTA
import com.copernicotv.app.ui.TAG_FILTRO_FAVORITOS
import com.copernicotv.app.ui.TAG_FILTRO_OCULTOS
import com.copernicotv.app.ui.TAG_MENU_ORDEN
import com.copernicotv.app.ui.TAG_NUEVA_LISTA
import com.copernicotv.app.ui.TAG_NUEVO_CANAL
import com.copernicotv.app.ui.TAG_RESULTADOS
import com.copernicotv.core.identity.ClavePresentacion
import com.copernicotv.core.orden.ModoOrden
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import javax.inject.Inject

/**
 * E3-T6/T8 en un emulador: CRUD de Lista y Canal, Favoritos, Ocultaciones,
 * reordenamiento manual y recorrido con D-pad.
 *
 * La prueba usa la UI real, el ViewModel y Room; no simula la lista.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
class CatalogoUiTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Inject
    lateinit var db: AppDatabase

    @Inject
    lateinit var preferencias: PreferenciasOrden

    private var listaId: Long = 0
    private var canalIds: List<Long> = emptyList()

    @Before
    fun preparar() {
        hiltRule.inject()
        runBlocking {
            db.clearAllTables()
            preferencias.barrerHuerfanas(emptySet())
        }
        // La actividad se lanza antes de @Before y puede haber observado la
        // Lista del test anterior. Recrearla después de limpiar descarta el
        // estado de composición y obliga a la UI a volver a observar la base;
        // la espera de "Sin lista" sola puede cumplirse con el estado inicial
        // antes de que Room emita la Lista anterior.
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        esperarHasta {
            composeRule.onAllNodesWithText("Sin lista").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun elDpadRecorreCanalesYCentroAbreLasAcciones() {
        sembrarCanales()

        composeRule.onNodeWithTag(PREFIJO_TAG_CANAL + 0).requestFocus()
        composeRule.onNodeWithTag(PREFIJO_TAG_CANAL + 0).assertIsFocused()
        composeRule.onNodeWithTag(PREFIJO_TAG_CANAL + 0).performKeyInput {
            pressKey(Key.DirectionDown)
        }
        composeRule.onNodeWithTag(PREFIJO_TAG_CANAL + 1).assertIsFocused()
        composeRule.onNodeWithTag(PREFIJO_TAG_CANAL + 1).performKeyInput {
            pressKey(Key.DirectionCenter)
        }

        esperarTag(TAG_ACCION_FAVORITO)
        composeRule.onNodeWithTag(TAG_ACCION_CERRAR).performClick()
        esperarTagAusente(TAG_ACCION_FAVORITO)
    }

    @Test
    fun favoritoYocultacionFiltranYseRevierten() {
        sembrarCanales()

        composeRule.onNodeWithTag(PREFIJO_TAG_CANAL + 0).performClick()
        esperarTag(TAG_ACCION_FAVORITO, descripcion = "el canal 0 abre sus acciones con el botón Favorito")
        composeRule.onNodeWithTag(TAG_ACCION_FAVORITO).performClick()
        esperarHasta(descripcion = "el Favorito del canal 0 queda persistido en Room") {
            runBlocking { db.favoritoDao().existe(canalIds[0]) > 0 }
        }

        composeRule.onNodeWithTag(TAG_FILTRO_FAVORITOS).performScrollTo().performClick()
        esperarTagAusente(PREFIJO_TAG_CANAL + 1, descripcion = "el filtro Favoritos descarta el canal 1")
        // Paging invalida y vuelve a emitir al aplicar el filtro: comprobar la
        // presencia sin esperar puede caer en la emisión vacía intermedia.
        esperarTag(PREFIJO_TAG_CANAL + 0, descripcion = "el filtro Favoritos conserva el canal 0")

        composeRule.onNodeWithTag(PREFIJO_TAG_CANAL + 0).performClick()
        esperarTag(TAG_ACCION_OCULTO, descripcion = "el canal 0 abre sus acciones con el botón Oculto")
        composeRule.onNodeWithTag(TAG_ACCION_OCULTO).performClick()
        esperarHasta(descripcion = "la Ocultación del canal 0 queda persistida en Room") {
            runBlocking { db.ocultacionCanalDao().existe(canalIds[0]) > 0 }
        }

        composeRule.onNodeWithTag(TAG_FILTRO_FAVORITOS).performScrollTo().performClick()
        esperarHasta(descripcion = "quitar Favoritos deja de mostrar el canal 0 oculto") {
            composeRule.onAllNodesWithText("Canal A").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag(TAG_MENU_ORDEN).performScrollTo().performClick()
        composeRule.onNodeWithTag(TAG_FILTRO_OCULTOS).performClick()
        Espresso.pressBack()
        composeRule.waitForIdle()
        // Paging conserva la emisión anterior mientras aplica «mostrar ocultos».
        // Además, `LazyColumn` conserva por clave el primer elemento visible: al
        // insertarse el canal oculto en la posición 0 queda por encima del
        // viewport y sin componer, así que leer la semántica sin desplazarse no
        // lo ve nunca. Se vuelve a la cabecera en cada reintento y se comprueba
        // la insignia «Oculto», que sólo existe en la emisión nueva.
        esperarHasta(descripcion = "el filtro Ocultos recibe la emisión nueva con la insignia Oculto") {
            runCatching {
                composeRule.onNodeWithTag(TAG_RESULTADOS).performScrollToIndex(0)
                composeRule.onAllNodesWithText("Oculto").fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag(PREFIJO_TAG_CANAL + 0).assertExists()
        composeRule.onNodeWithText("Oculto").assertExists()

        composeRule.onNodeWithTag(PREFIJO_TAG_CANAL + 0).performClick()
        esperarTag(TAG_ACCION_OCULTO, descripcion = "el canal oculto reabre sus acciones con el botón Oculto")
        composeRule.onNodeWithTag(TAG_ACCION_OCULTO).performClick()
        esperarHasta(descripcion = "la Ocultación del canal 0 se revierte en Room") {
            runBlocking { db.ocultacionCanalDao().existe(canalIds[0]) == 0 }
        }
    }

    @Test
    fun creaListaYcanalEditaYEliminaDesdeLaUi() {
        composeRule.onNodeWithTag(TAG_NUEVA_LISTA).performScrollTo().performClick()
        esperarTag(TAG_DIALOGO_NOMBRE)
        composeRule.onNodeWithTag(TAG_DIALOGO_NOMBRE).performTextInput("Lista UI")
        composeRule.onNodeWithTag(TAG_DIALOGO_GUARDAR).performClick()
        esperarHasta {
            composeRule.onAllNodesWithText("Lista: Lista UI").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag(TAG_NUEVO_CANAL).performScrollTo().performClick()
        esperarTag(TAG_DIALOGO_URL)
        composeRule.onNodeWithTag(TAG_DIALOGO_NOMBRE).performTextInput("Canal UI")
        composeRule.onNodeWithTag(TAG_DIALOGO_URL).performTextInput("https://example.com/ui.m3u8")
        composeRule.onNodeWithTag(TAG_DIALOGO_GUARDAR).performClick()
        esperarTexto(0, "Canal UI")

        composeRule.onNodeWithTag(PREFIJO_TAG_CANAL + 0).performClick()
        esperarTag(TAG_ACCION_EDITAR)
        composeRule.onNodeWithTag(TAG_ACCION_EDITAR).performClick()
        esperarTag(TAG_DIALOGO_NOMBRE)
        composeRule.onNodeWithTag(TAG_DIALOGO_NOMBRE).performTextClearance()
        composeRule.onNodeWithTag(TAG_DIALOGO_NOMBRE).performTextInput("Canal editado")
        composeRule.onNodeWithTag(TAG_DIALOGO_GUARDAR).performClick()
        esperarTexto(0, "Canal editado")

        composeRule.onNodeWithTag(PREFIJO_TAG_CANAL + 0).performClick()
        esperarTag(TAG_ACCION_ELIMINAR)
        composeRule.onNodeWithTag(TAG_ACCION_ELIMINAR).performClick()
        esperarTag(TAG_CONFIRMAR_ELIMINAR)
        composeRule.onNodeWithTag(TAG_CONFIRMAR_ELIMINAR).performClick()
        esperarTagAusente(PREFIJO_TAG_CANAL + 0)

        composeRule.onNodeWithTag(TAG_ELIMINAR_LISTA).performScrollTo().performClick()
        esperarTag(TAG_CONFIRMAR_ELIMINAR)
        composeRule.onNodeWithTag(TAG_CONFIRMAR_ELIMINAR).performClick()
        esperarHasta { runBlocking { db.listaDao().contar() == 0 } }
        esperarHasta {
            composeRule.onAllNodesWithText("Sin lista").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun laAccionBajarReordenaYpersisteEnRoom() {
        sembrarCanales()

        composeRule.onNodeWithTag(PREFIJO_TAG_CANAL + 0).performClick()
        esperarTag(TAG_ACCION_BAJAR)
        composeRule.onNodeWithTag(TAG_ACCION_BAJAR).performClick()

        esperarTexto(0, "Canal B")
        esperarTexto(1, "Canal A")
        val nombres =
            runBlocking {
                db.aparienciaDao().porLista(listaId).mapNotNull { apariencia ->
                    db.canalDao().porId(apariencia.canalId)?.nombre
                }
            }
        assertEquals(listOf("Canal B", "Canal A", "Canal C"), nombres)
    }

    @Test
    fun modoNombreOrdenaYlaDireccionSeInvierte() {
        sembrarCanales(nombres = listOf("Canal C", "Canal A", "Canal B"))

        composeRule.onNodeWithTag(TAG_MENU_ORDEN).performScrollTo().performClick()
        composeRule.onNodeWithTag(PREFIJO_TAG_MODO_OPCION + "nombre").performClick()
        esperarTexto(0, "Canal A")
        esperarTexto(1, "Canal B")
        esperarTexto(2, "Canal C")

        composeRule.onNodeWithTag(TAG_DIRECCION).performClick()
        esperarHasta {
            composeRule.onAllNodesWithText("Descendente").fetchSemanticsNodes().isNotEmpty()
        }
        esperarTexto(0, "Canal C")
        esperarTexto(1, "Canal B")
        esperarTexto(2, "Canal A")
    }

    @Test
    fun modoManualInvierteElOrdenSinTocarLaApariencia() {
        sembrarCanales()

        composeRule.onNodeWithTag(TAG_MENU_ORDEN).performScrollTo().performClick()
        composeRule.onNodeWithTag(TAG_DIRECCION).performClick()
        esperarTexto(0, "Canal C")
        esperarTexto(1, "Canal B")
        esperarTexto(2, "Canal A")

        val ordenPersistido =
            runBlocking {
                db.aparienciaDao().porLista(listaId).sortedBy { it.id }.map { it.orden }
            }
        assertEquals(listOf(0, 1, 2), ordenPersistido)
    }

    @Test
    fun modoGrupoMuestraCabecerasYSinGrupoAlFinal() {
        sembrarCanales(
            nombres = listOf("Canal C", "Canal A", "Canal B"),
            grupos = listOf("Grupo Z", "Grupo A", null),
        )

        composeRule.onNodeWithTag(TAG_MENU_ORDEN).performScrollTo().performClick()
        composeRule.onNodeWithTag(PREFIJO_TAG_MODO_OPCION + "grupo").performClick()
        esperarCabecera(0, "Grupo A")
        esperarCabecera(1, "Grupo Z")
        esperarCabecera(2, "sin-grupo")
        esperarTexto(0, "Canal A")
        esperarTexto(1, "Canal C")
        esperarTexto(2, "Canal B")
    }

    @Test
    fun modoRecientesDejaNuncaReproducidosAlFinal() {
        sembrarCanales(
            nombres = listOf("Canal C", "Canal A", "Canal B"),
            fechas =
                listOf(
                    Instant.ofEpochMilli(3_000),
                    Instant.ofEpochMilli(1_000),
                    null,
                ),
        )

        composeRule.onNodeWithTag(TAG_MENU_ORDEN).performScrollTo().performClick()
        composeRule.onNodeWithTag(PREFIJO_TAG_MODO_OPCION + "recientes").performClick()
        esperarTexto(0, "Canal A")
        esperarTexto(1, "Canal C")
        esperarTexto(2, "Canal B")

        composeRule.onNodeWithTag(TAG_DIRECCION).performClick()
        esperarTexto(0, "Canal C")
        esperarTexto(1, "Canal A")
        esperarTexto(2, "Canal B")
    }

    @Test
    fun elAccesoRapidoMuestraLosUltimosDiezYEnOrdenYAbreElCanal() {
        val nombres = (1..12).map { "Canal $it" }
        sembrarCanales(
            nombres = nombres,
            grupos = List(nombres.size) { null },
            fechas = nombres.indices.map { indice -> Instant.ofEpochMilli(1_000L * (indice + 1)) },
        )

        esperarTag(TAG_ACCESO_RAPIDO)
        esperarTag(PREFIJO_TAG_RECIENTE + 0)
        esperarTag(PREFIJO_TAG_RECIENTE + 9)
        esperarTagAusente(PREFIJO_TAG_RECIENTE + 10)

        composeRule.onNodeWithTag(PREFIJO_TAG_RECIENTE + 0).assertTextEquals("Canal 12")
        composeRule.onNodeWithTag(PREFIJO_TAG_RECIENTE + 1).assertTextEquals("Canal 11")
        composeRule.onNodeWithTag(PREFIJO_TAG_RECIENTE + 9).assertTextEquals("Canal 3")

        composeRule.onNodeWithTag(PREFIJO_TAG_RECIENTE + 1).performScrollTo().performClick()

        esperarTag(TAG_ACCIONES_CANAL)
        composeRule.onNodeWithText("Acciones de Canal 11").assertExists()
    }

    @Test
    fun elCatalogoMuestraSinNombreCuandoElCanalNoTieneNombre() {
        sembrarCanales(nombres = listOf(null, "Canal B", "Canal C"))

        esperarTexto(0, "Sin nombre")
        esperarTexto(1, "Canal B")
        esperarTexto(2, "Canal C")
    }

    @Test
    fun laPreferenciaDeOrdenSobreviveARecrearLaActividad() {
        sembrarCanales()

        composeRule.onNodeWithTag(TAG_MENU_ORDEN).performScrollTo().performClick()
        composeRule.onNodeWithTag(PREFIJO_TAG_MODO_OPCION + "nombre").performClick()
        esperarHasta {
            runCatching {
                composeRule.onNodeWithTag(PREFIJO_TAG_MODO_OPCION + "nombre").assertIsSelected()
            }.isSuccess
        }
        esperarHasta {
            runBlocking { preferencias.preferencia(listaId).first().modo == ModoOrden.NOMBRE }
        }

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(TAG_MENU_ORDEN).performScrollTo().performClick()
        esperarHasta {
            runCatching {
                composeRule.onNodeWithTag(PREFIJO_TAG_MODO_OPCION + "nombre").assertIsSelected()
            }.isSuccess
        }
    }

    private fun sembrarCanales(
        nombres: List<String?> = listOf("Canal A", "Canal B", "Canal C"),
        grupos: List<String?> = listOf(null, null, null),
        fechas: List<Instant?> = listOf(null, null, null),
    ) {
        // Nombre único por siembra: la espera de la UI no puede coincidir con
        // la Lista que dejó el test anterior.
        val nombreLista = "Lista UI ${System.nanoTime()}"
        runBlocking {
            val ahora = Instant.parse("2026-01-01T00:00:00Z")
            val fuenteId =
                db.fuenteDao().insertar(
                    FuenteEntity(
                        nombre = "Fuente UI",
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
                        nombre = nombreLista,
                        ubicacionCifrada = byteArrayOf(0x01),
                        ubicacionHmac = byteArrayOf(0x02),
                        esquema = "content",
                        orden = 0,
                        estado = "activa",
                        creadoEn = ahora,
                        actualizadoEn = ahora,
                    ),
                )
            val grupoIds =
                grupos.map { nombre ->
                    if (nombre == null) {
                        null
                    } else {
                        db.grupoDao().insertar(
                            GrupoEntity(listaId = listaId, nombre = nombre),
                        )
                    }
                }
            canalIds =
                db.canalDao().insertarTodos(
                    nombres.map { nombre ->
                        CanalEntity(
                            fuenteId = fuenteId,
                            nombre = nombre,
                            urlStreamCifrada = byteArrayOf(0x01),
                            urlStreamHmac = byteArrayOf(0x02),
                            claveCanonica = "canon:$nombre",
                            claveUnicidad = "canal:$nombre",
                            claveDerivable = true,
                            creadoEn = ahora,
                            actualizadoEn = ahora,
                        )
                    },
                )
            db.aparienciaDao().insertarTodas(
                canalIds.mapIndexed { orden, canalId ->
                    AparienciaEntity(
                        listaId = listaId,
                        canalId = canalId,
                        grupoId = grupoIds[orden],
                        orden = orden,
                        clavePresentacion = ClavePresentacion.clave(null, null),
                        repeticiones = 1,
                        creadoEn = ahora,
                        actualizadoEn = ahora,
                    )
                },
            )
            fechas.forEachIndexed { indice, fecha ->
                if (fecha != null) {
                    db.historialDao().insertar(
                        HistorialEntity(canalId = canalIds[indice], fecha = fecha),
                    )
                }
            }
        }
        esperarHasta {
            composeRule.onAllNodesWithText("Lista: $nombreLista").fetchSemanticsNodes().isNotEmpty()
        }
        // Además de la Lista, esperar el primer canal ya reordenado: la
        // preferencia de orden del test anterior puede tardar en propagarse.
        esperarTexto(0, nombres[0] ?: "Sin nombre")
    }

    private fun esperarTag(
        tag: String,
        descripcion: String = "aparece el nodo '$tag'",
    ) {
        esperarHasta(descripcion) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun esperarTagAusente(
        tag: String,
        descripcion: String = "desaparece el nodo '$tag'",
    ) {
        esperarHasta(descripcion) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()
        }
    }

    /**
     * Desplaza la lista y comprueba la cabecera en la misma reintento.
     *
     * El reordenamiento de Paging conserva el primer elemento visible por
     * clave; si se desplaza una sola vez antes de que llegue el nuevo orden,
     * la lista vuelve a su posición anterior y la cabecera no aparece.
     */
    private fun esperarCabecera(
        indice: Int,
        tag: String,
    ) {
        esperarHasta("la cabecera '$tag' aparece en la posición $indice tras desplazar la lista") {
            runCatching {
                composeRule.onNodeWithTag(TAG_RESULTADOS).performScrollToIndex(indice)
                composeRule.onNodeWithTag(PREFIJO_TAG_SECCION_GRUPO + tag).assertExists()
            }.isSuccess
        }
    }

    /**
     * Desplaza la lista y comprueba el texto en el mismo reintento.
     *
     * Paging conserva por clave el primer elemento visible al reordenar; el
     * desplazamiento debe repetirse hasta que el nuevo orden esté asentado.
     */
    private fun esperarTexto(
        indice: Int,
        texto: String,
    ) {
        esperarHasta("el canal en la posición $indice muestra '$texto'") {
            runCatching {
                composeRule.onNodeWithTag(TAG_RESULTADOS).performScrollToIndex(indice)
                composeRule.onNodeWithTag(PREFIJO_TAG_CANAL + indice).assertTextEquals(texto)
            }.isSuccess
        }
    }

    /**
     * Espera [condicion] y, si el margen se agota, informa el paso, el margen y
     * el último estado observable.
     *
     * [descripcion] nombra el paso que se rindió. Sin ella, un fallo
     * intermitente sólo decía «no se cumplió a tiempo» y no había forma de
     * saber cuál de las esperas encadenadas había sido.
     */
    private fun esperarHasta(
        descripcion: String = "condición de UI sin descripción",
        condicion: () -> Boolean,
    ) {
        val fallo =
            runCatching {
                composeRule.waitUntil(TIEMPO_ESPERA, condicion)
            }.exceptionOrNull()
        if (fallo != null) {
            throw AssertionError(informeEspera(descripcion), fallo)
        }
    }

    /**
     * Mensaje de un timeout: paso, margen y último estado observable.
     *
     * Se arma justo después de que `waitUntil` se rinde, así que el árbol que
     * adjunta es el último que la prueba pudo observar. Se acota para no
     * inundar el log de CI: etiquetas y textos distintos, y un recorte del
     * árbol.
     */
    private fun informeEspera(descripcion: String): String {
        val arbol =
            runCatching { composeRule.onRoot().printToString() }
                .getOrElse { "Sin árbol de semántica: $it" }
        val etiquetas =
            ETIQUETA_SEMANTICA.findAll(arbol)
                .map { it.groupValues[1] }
                .filter { it.isNotBlank() }
                .distinct()
                .take(ETIQUETAS_MAX)
                .toList()
        val textos =
            TEXTO_SEMANTICO.findAll(arbol)
                .map { it.groupValues[1].trim().trimStart('[').trimEnd(']').take(TEXTO_RECORTE) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(TEXTOS_MAX)
                .toList()
        val etiquetasPresentes = etiquetas.ifEmpty { listOf("(ninguna)") }.joinToString(", ")
        val textosPresentes = textos.ifEmpty { listOf("(ninguno)") }.joinToString(" | ")
        val nodos = NODO_SEMANTICO.findAll(arbol).count()
        val lineas = arbol.lines()
        val visibles = lineas.take(LINEAS_ARBOL_MAX)
        val restantes = lineas.size - visibles.size
        return buildString {
            appendLine("La condición de UI no se cumplió a tiempo")
            appendLine("Paso: $descripcion")
            appendLine("Timeout: $TIEMPO_ESPERA ms")
            appendLine("Nodos en el árbol: $nodos")
            appendLine("Etiquetas presentes: $etiquetasPresentes")
            appendLine("Textos presentes: $textosPresentes")
            append("Árbol semántico (${visibles.size} de ${lineas.size} líneas):\n")
            append(visibles.joinToString("\n"))
            if (restantes > 0) appendLine("\n… $restantes líneas más")
        }
    }

    private companion object {
        const val TIEMPO_ESPERA = 20_000L

        /** Líneas del árbol semántico que se adjuntan al informe. */
        const val LINEAS_ARBOL_MAX = 80

        /** Etiquetas de prueba distintas que se listan en el informe. */
        const val ETIQUETAS_MAX = 12

        /** Textos visibles distintos que se listan en el informe. */
        const val TEXTOS_MAX = 8

        /** Recorte de cada texto listado, para que una cadena larga no domine el log. */
        const val TEXTO_RECORTE = 60

        val NODO_SEMANTICO = Regex("""Node #\d+""")

        // `printToString` rotula las etiquetas como `Tag: '...'` (y la variante
        // unmerged como `TestTag = '...'`). El patrón anterior sólo cubría la
        // segunda forma, así que el informe afirmaba «(ninguna)» aunque hubiera
        // etiquetas y ocultaba justo el dato que hacía falta para diagnosticar.
        val ETIQUETA_SEMANTICA = Regex("""(?:TestTag|Tag): '([^']*)'""")
        val TEXTO_SEMANTICO = Regex("""Text = '([^']*)'""")
    }
}

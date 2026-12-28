package com.copernicotv.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.copernicotv.app.R
import com.copernicotv.app.data.AsociacionVista
import com.copernicotv.app.data.CanalGuia
import com.copernicotv.app.data.CanalGuiaFila
import com.copernicotv.app.data.CanalOpcion
import com.copernicotv.app.data.MensajesErrorGuia
import com.copernicotv.app.data.ProgramaGuia
import com.copernicotv.core.epg.ClaseCoincidencia
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Etiqueta del botón que vuelve al catálogo. */
const val TAG_VOLVER_GUIA = "volver-guia"

/** Etiqueta del botón que abre la administración de guías (S7, H-06). */
const val TAG_ADMINISTRAR_GUIAS = "administrar-guias"

/** Etiqueta del indicador de carga de la guía. */
const val TAG_GUIA_CARGANDO = "guia-cargando"

/** Etiqueta del error de carga de la guía. */
const val TAG_ERROR_GUIA = "error-guia"

/** Etiqueta del botón que reintenta la carga de la guía (H-05). */
const val TAG_REINTENTAR_GUIA = "reintentar-guia"

/** Etiqueta del estado sin fuentes de guía. */
const val TAG_SIN_FUENTES_GUIA = "sin-fuentes-guia"

/** Etiqueta del estado sin canales con guía. */
const val TAG_SIN_GUIA = "sin-guia"

/** Etiqueta del estado sin programas en la ventana. */
const val TAG_SIN_PROGRAMAS_GUIA = "sin-programas-guia"

/** Etiqueta de una fila de Canal. */
const val TAG_CANAL_GUIA = "canal-guia"

/** Etiqueta de una fila de Programa. */
const val TAG_PROGRAMA_GUIA = "programa-guia"

/** Etiqueta del diálogo de detalle. */
const val TAG_DETALLE_GUIA = "detalle-guia"

/** Etiqueta del diálogo de edición de Asociación. */
const val TAG_EDITAR_ASOCIACION = "editar-asociacion"

/** Etiqueta del campo de búsqueda del selector de Asociación (H-05). */
const val TAG_BUSCAR_CANAL_ASOCIACION = "buscar-canal-asociacion"

/** Etiqueta de una Asociación pendiente. */
const val TAG_ASOCIACION_PENDIENTE = "asociacion-pendiente"

/** Etiqueta del botón Confirmar de una Asociación pendiente. */
const val TAG_CONFIRMAR_ASOCIACION = "confirmar-asociacion"

/** Etiqueta del botón Editar de una Asociación pendiente. */
const val TAG_EDITAR_ASOCIACION_FILA = "editar-asociacion-fila"

/** Etiqueta del botón Revocar de una Asociación pendiente. */
const val TAG_REVOCAR_ASOCIACION = "revocar-asociacion"

/** Etiqueta de una fila de Canal concreta. */
fun tagCanalGuia(canalId: Long): String = "$TAG_CANAL_GUIA-$canalId"

/** Etiqueta de la barra de progreso del programa actual de un Canal. */
const val TAG_PROGRESO_GUIA = "progreso-guia"

/** Etiqueta del estado de la fuente de guía seleccionada. */
const val TAG_ESTADO_FUENTE_GUIA = "estado-fuente-guia"

/** Etiqueta de la barra de progreso de un Canal concreto. */
fun tagProgresoGuia(canalId: Long): String = "$TAG_PROGRESO_GUIA-$canalId"

/** Cadencia del reloj que avanza la barra de progreso. */
private const val INTERVALO_RELOJ_MS = 30_000L

/** Etiqueta de un Programa concreto. */
fun tagProgramaGuia(programaId: Long): String = "$TAG_PROGRAMA_GUIA-$programaId"

/** Etiqueta de una Asociación pendiente concreta. */
fun tagAsociacionPendiente(id: Long): String = "$TAG_ASOCIACION_PENDIENTE-$id"

/** Etiqueta del botón Confirmar de una Asociación concreta. */
fun tagConfirmarAsociacion(id: Long): String = "$TAG_CONFIRMAR_ASOCIACION-$id"

/** Etiqueta del botón Editar de una Asociación concreta. */
fun tagEditarAsociacionFila(id: Long): String = "$TAG_EDITAR_ASOCIACION_FILA-$id"

/** Etiqueta del botón Revocar de una Asociación concreta. */
fun tagRevocarAsociacion(id: Long): String = "$TAG_REVOCAR_ASOCIACION-$id"

/** Etiqueta del total de Asociaciones pendientes (S10). */
const val TAG_PENDIENTES_TOTAL = "pendientes-total"

/** Etiqueta del buscador de Asociaciones pendientes (S10). */
const val TAG_BUSCAR_PENDIENTE = "buscar-pendiente"

/** Etiqueta del botón «Confirmar todas» de coincidencias exactas (S10). */
const val TAG_CONFIRMAR_TODAS = "confirmar-todas"

/** Etiqueta del botón «Confirmar seleccionadas» (S10). */
const val TAG_CONFIRMAR_SELECCIONADAS = "confirmar-seleccionadas"

/** Etiqueta del botón «Revocar seleccionadas» (S10). */
const val TAG_REVOCAR_SELECCIONADAS = "revocar-seleccionadas"

/** Etiqueta del aviso con «Deshacer» tras una operación en lote (S10). */
const val TAG_DESHACER_LOTE = "deshacer-lote"

/** Etiqueta del indicador de progreso de una operación en lote (S10). */
const val TAG_PROGRESO_LOTE = "progreso-lote"

/** Etiqueta del diálogo de confirmación de un lote (S10). */
const val TAG_DIALOGO_LOTE = "dialogo-lote"

/** Etiqueta del botón que confirma el lote en el diálogo (S10). */
const val TAG_CONFIRMAR_LOTE = "confirmar-lote"

/** Etiqueta de la casilla de selección de una Asociación pendiente (S10). */
fun tagSeleccionPendiente(id: Long): String = "seleccion-pendiente-$id"

/** Eventos del bloque de Asociaciones por resolver (S10). */
data class PendientesAcciones(
    val onBuscar: (String) -> Unit,
    val onAlternarSeleccion: (Long) -> Unit,
    val onSolicitarConfirmarTodas: () -> Unit,
    val onSolicitarConfirmarSeleccionadas: () -> Unit,
    val onSolicitarRevocarSeleccionadas: () -> Unit,
    val onConfirmarLote: () -> Unit,
    val onCancelarLote: () -> Unit,
    val onDeshacerLote: () -> Unit,
)

/**
 * Pantalla de Guía (E5-T5).
 *
 * Lista actual/siguiente por Canal (S25). Al abrir un Canal muestra la vista
 * temporal paginada (S26). El detalle presenta título, inicio, fin y
 * descripción en hora local (S28). Las Asociaciones pendientes se resuelven sin
 * reasignar programas automáticamente (S27d/S27e).
 *
 * Cada parámetro es un evento distinto del contrato de la UI (H-05 añadió la
 * búsqueda acotada y el reintento); no son configuración agrupable.
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
fun GuiaScreen(
    estado: GuiaUiState,
    programas: LazyPagingItems<ProgramaGuia>,
    onSeleccionarFuente: (Long) -> Unit,
    onAbrirCanal: (CanalGuia) -> Unit,
    onVolverAlListado: () -> Unit,
    onAbrirDetalle: (ProgramaGuia) -> Unit,
    onCerrarDetalle: () -> Unit,
    onConfirmarAsociacion: (Long) -> Unit,
    onEditarAsociacion: (Long, Long) -> Unit,
    onRevocarAsociacion: (Long) -> Unit,
    onReintentar: () -> Unit,
    onBuscarCanales: (String) -> Unit,
    logoSolicitado: suspend (Long) -> ByteArray?,
    pendientesAcciones: PendientesAcciones,
    onAbrirAdministracion: () -> Unit,
    onVolver: () -> Unit,
    conInsets: Boolean = true,
) {
    var editarId by remember { mutableStateOf<Long?>(null) }
    // Reloj de la vista: la barra de progreso del programa actual avanza sin
    // depender de que llegue una emisión nueva de la guía.
    var ahora by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(INTERVALO_RELOJ_MS)
            ahora = Instant.now()
        }
    }
    Surface(
        modifier =
            Modifier
                // E7-T3 (edge-to-edge): el contenido respeta las barras del
                // sistema en vez de quedar debajo de ellas. Dentro del shell
                // de inicio los insets los consume el contenedor principal.
                .fillMaxSize()
                .then(
                    if (conInsets) {
                        Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    } else {
                        Modifier
                    },
                ),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            CabeceraGuia(
                onVolver = onVolver,
                onAbrirAdministracion = onAbrirAdministracion,
            )
            SelectorFuentes(estado = estado, onSeleccionarFuente = onSeleccionarFuente)
            MensajesGuia(estado = estado, onReintentar = onReintentar)
            val seleccionado = estado.canalSeleccionado
            if (seleccionado == null) {
                ListaGuia(
                    estado = estado,
                    ahora = ahora,
                    acciones = pendientesAcciones,
                    logoSolicitado = logoSolicitado,
                    onAbrirCanal = onAbrirCanal,
                    onConfirmar = onConfirmarAsociacion,
                    onEditar = { editarId = it },
                    onRevocar = onRevocarAsociacion,
                )
            } else {
                VistaCanal(
                    canal = seleccionado,
                    programas = programas,
                    onVolverAlListado = onVolverAlListado,
                    onAbrirDetalle = onAbrirDetalle,
                )
            }
        }
    }
    estado.detalle?.let { programa ->
        DialogoDetalle(programa = programa, onCerrar = onCerrarDetalle)
    }
    estado.lotePendiente?.let { lote ->
        DialogoLotePendiente(
            lote = lote,
            onConfirmar = pendientesAcciones.onConfirmarLote,
            onCancelar = pendientesAcciones.onCancelarLote,
        )
    }
    editarId?.let { id ->
        DialogoEditarAsociacion(
            canales = estado.canalesCatalogo,
            hayMas = estado.hayMasCanales,
            onBuscar = onBuscarCanales,
            onElegir = { canalId ->
                onEditarAsociacion(id, canalId)
                editarId = null
            },
            onCancelar = { editarId = null },
        )
    }
}

@Composable
private fun CabeceraGuia(
    onVolver: () -> Unit,
    onAbrirAdministracion: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = onVolver,
            modifier = Modifier.testTag(TAG_VOLVER_GUIA),
        ) {
            Text(stringResource(R.string.guia_volver))
        }
        Button(
            onClick = onAbrirAdministracion,
            modifier = Modifier.testTag(TAG_ADMINISTRAR_GUIAS),
        ) {
            Text(stringResource(R.string.guia_administrar))
        }
        Text(
            text = stringResource(R.string.guia_titulo),
            style = MaterialTheme.typography.headlineMedium,
        )
    }
}

@Composable
private fun SelectorFuentes(
    estado: GuiaUiState,
    onSeleccionarFuente: (Long) -> Unit,
) {
    if (estado.fuentes.isEmpty()) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        estado.fuentes.forEach { fuente ->
            FilterChip(
                selected = fuente.id == estado.fuenteSeleccionadaId,
                onClick = { onSeleccionarFuente(fuente.id) },
                label = { Text(fuente.nombre) },
            )
        }
    }
    // Estado de la fuente seleccionada: última actualización y último error, sin
    // mezclarlo con el estado de carga de la pantalla.
    estado.fuentes.firstOrNull { it.id == estado.fuenteSeleccionadaId }?.let { fuente ->
        Text(
            text =
                stringResource(
                    R.string.guia_fuente_estado,
                    fuente.estado,
                    fuente.ultimaActualizacionEn?.let(::fechaLocal) ?: stringResource(R.string.guia_nunca),
                ),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.testTag(TAG_ESTADO_FUENTE_GUIA),
        )
        fuente.ultimoErrorCodigo?.let { codigo ->
            Text(
                text = stringResource(R.string.guia_fuente_error, MensajesErrorGuia.mensaje(codigo)),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/**
 * Estado único de la pantalla (H-05).
 *
 * Un error y un estado vacío nunca conviven: cuando hay [GuiaUiState.error] se
 * muestra la causa y un reintento, y los mensajes de «sin fuentes» o «sin
 * canales» se omiten. Antes los dos aparecían juntos y el usuario no sabía si
 * la guía estaba vacía o si había fallado.
 */
@Composable
private fun MensajesGuia(
    estado: GuiaUiState,
    onReintentar: () -> Unit,
) {
    if (estado.cargando) {
        Text(
            text = stringResource(R.string.guia_cargando),
            modifier = Modifier.testTag(TAG_GUIA_CARGANDO),
        )
        return
    }
    val error = estado.error
    if (error != null) {
        Text(
            text = stringResource(R.string.guia_error, MensajesErrorGuia.mensaje(error)),
            modifier = Modifier.testTag(TAG_ERROR_GUIA),
        )
        Button(
            onClick = onReintentar,
            modifier = Modifier.testTag(TAG_REINTENTAR_GUIA),
        ) {
            Text(stringResource(R.string.guia_reintentar))
        }
        return
    }
    if (estado.fuentes.isEmpty()) {
        Text(
            text = stringResource(R.string.guia_sin_fuentes),
            modifier = Modifier.testTag(TAG_SIN_FUENTES_GUIA),
        )
        return
    }
    if (estado.canales.isEmpty()) {
        Text(
            text = stringResource(R.string.guia_sin_canales),
            modifier = Modifier.testTag(TAG_SIN_GUIA),
        )
    }
}

@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
@Composable
private fun ColumnScope.ListaGuia(
    estado: GuiaUiState,
    ahora: Instant,
    acciones: PendientesAcciones,
    logoSolicitado: suspend (Long) -> ByteArray?,
    onAbrirCanal: (CanalGuia) -> Unit,
    onConfirmar: (Long) -> Unit,
    onEditar: (Long) -> Unit,
    onRevocar: (Long) -> Unit,
) {
    val visibles =
        remember(estado.pendientes, estado.clasePendientes, estado.consultaPendientes) {
            filtrarPendientes(estado.pendientes, estado.clasePendientes, estado.consultaPendientes)
        }
    val exactasTotales = estado.pendientes.count { estado.clasePendientes[it.id] == ClaseCoincidencia.EXACTA }
    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        state = rememberLazyListState(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (estado.pendientes.isNotEmpty()) {
            item(key = "pendientes-cabecera") {
                CabeceraPendientes(
                    estado = estado,
                    exactas = exactasTotales,
                    acciones = acciones,
                )
            }
            estado.progresoLote?.let { progreso ->
                item(key = "pendientes-progreso") { ProgresoLoteFila(progreso) }
            }
            estado.resultadoLote?.takeIf { it.puedeDeshacer }?.let { resultado ->
                item(key = "pendientes-deshacer") {
                    BannerDeshacer(resultado = resultado, onDeshacer = acciones.onDeshacerLote)
                }
            }
            if (visibles.exactas.isNotEmpty()) {
                item(key = "pendientes-exactas") {
                    TituloPendientes(stringResource(R.string.guia_exactas_titulo, visibles.exactas.size))
                }
                items(visibles.exactas, key = { "pendiente-${it.id}" }) { asociacion ->
                    FilaPendiente(
                        asociacion = asociacion,
                        clase = ClaseCoincidencia.EXACTA,
                        seleccionada = asociacion.id in estado.seleccionadas,
                        logoSolicitado = logoSolicitado,
                        onAlternarSeleccion = { acciones.onAlternarSeleccion(asociacion.id) },
                        onConfirmar = { onConfirmar(asociacion.id) },
                        onEditar = { onEditar(asociacion.id) },
                        onRevocar = { onRevocar(asociacion.id) },
                    )
                }
            }
            if (visibles.dudosas.isNotEmpty()) {
                item(key = "pendientes-dudosas") {
                    TituloPendientes(stringResource(R.string.guia_dudosas_titulo, visibles.dudosas.size))
                }
                items(visibles.dudosas, key = { "pendiente-${it.id}" }) { asociacion ->
                    FilaPendiente(
                        asociacion = asociacion,
                        clase = ClaseCoincidencia.DUDOSA,
                        seleccionada = asociacion.id in estado.seleccionadas,
                        logoSolicitado = logoSolicitado,
                        onAlternarSeleccion = { acciones.onAlternarSeleccion(asociacion.id) },
                        onConfirmar = { onConfirmar(asociacion.id) },
                        onEditar = { onEditar(asociacion.id) },
                        onRevocar = { onRevocar(asociacion.id) },
                    )
                }
            }
            if (visibles.exactas.isEmpty() && visibles.dudosas.isEmpty()) {
                item(key = "pendientes-vacio") {
                    Text(
                        text = stringResource(R.string.guia_pendientes_sin_resultados),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        items(estado.canales, key = { it.canal.canalId }) { fila ->
            FilaCanal(
                fila = fila,
                ahora = ahora,
                onAbrir = { onAbrirCanal(fila.canal) },
            )
        }
    }
}

@Suppress("LongMethod")
@Composable
private fun CabeceraPendientes(
    estado: GuiaUiState,
    exactas: Int,
    acciones: PendientesAcciones,
) {
    Column(
        modifier = Modifier.fillMaxWidth().panelCoperNico(RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.guia_pendientes),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.guia_pendientes_total, estado.pendientes.size),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag(TAG_PENDIENTES_TOTAL),
            )
        }
        OutlinedTextField(
            value = estado.consultaPendientes,
            onValueChange = acciones.onBuscar,
            modifier = Modifier.fillMaxWidth().testTag(TAG_BUSCAR_PENDIENTE),
            singleLine = true,
            label = { Text(stringResource(R.string.guia_buscar_pendiente)) },
        )
        if (estado.seleccionadas.isNotEmpty()) {
            Text(
                text = stringResource(R.string.guia_seleccionadas_total, estado.seleccionadas.size),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        val enCurso = estado.progresoLote != null
        Button(
            onClick = acciones.onSolicitarConfirmarTodas,
            enabled = exactas > 0 && !enCurso,
            modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_CONFIRMAR_TODAS),
        ) { Text(stringResource(R.string.guia_confirmar_todas)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = acciones.onSolicitarConfirmarSeleccionadas,
                enabled = estado.seleccionadas.isNotEmpty() && !enCurso,
                modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_CONFIRMAR_SELECCIONADAS),
            ) { Text(stringResource(R.string.guia_confirmar_seleccionadas)) }
            OutlinedButton(
                onClick = acciones.onSolicitarRevocarSeleccionadas,
                enabled = estado.seleccionadas.isNotEmpty() && !enCurso,
                modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_REVOCAR_SELECCIONADAS),
            ) { Text(stringResource(R.string.guia_revocar_seleccionadas)) }
        }
    }
}

@Composable
private fun TituloPendientes(texto: String) {
    Text(
        text = texto,
        style = MaterialTheme.typography.titleSmall,
        color = CoperNicoTema.colores.azul,
    )
}

@Composable
private fun ProgresoLoteFila(progreso: ProgresoLote) {
    val fraccion = if (progreso.total > 0) progreso.hechos.toFloat() / progreso.total.toFloat() else 0f
    Column(
        modifier = Modifier.fillMaxWidth().testTag(TAG_PROGRESO_LOTE),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.guia_lote_progreso, progreso.hechos, progreso.total),
            style = MaterialTheme.typography.bodySmall,
        )
        LinearProgressIndicator(
            progress = { fraccion },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun BannerDeshacer(
    resultado: ResultadoLoteUi,
    onDeshacer: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .panelCoperNico(RoundedCornerShape(14.dp))
                .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.guia_lote_resultado, resultado.afectadas),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = onDeshacer,
            modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_DESHACER_LOTE),
        ) { Text(stringResource(R.string.guia_deshacer)) }
    }
}

@Composable
private fun ColumnScope.VistaCanal(
    canal: CanalGuia,
    programas: LazyPagingItems<ProgramaGuia>,
    onVolverAlListado: () -> Unit,
    onAbrirDetalle: (ProgramaGuia) -> Unit,
) {
    TextButton(onClick = onVolverAlListado) {
        Text(stringResource(R.string.guia_volver_canales))
    }
    Text(
        text = canal.nombre ?: stringResource(R.string.guia_canal_sin_nombre),
        style = MaterialTheme.typography.titleLarge,
    )
    if (programas.loadState.refresh is LoadState.Loading && programas.itemCount == 0) {
        Text(
            text = stringResource(R.string.guia_cargando),
            modifier = Modifier.testTag(TAG_GUIA_CARGANDO),
        )
    }
    if (programas.loadState.refresh is LoadState.NotLoading && programas.itemCount == 0) {
        Text(
            text = stringResource(R.string.guia_sin_programas),
            modifier = Modifier.testTag(TAG_SIN_PROGRAMAS_GUIA),
        )
    }
    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        state = rememberLazyListState(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            count = programas.itemCount,
            key = { indice -> programas.peek(indice)?.id ?: indice },
        ) { indice ->
            programas[indice]?.let { programa ->
                FilaPrograma(
                    programa = programa,
                    onAbrir = { onAbrirDetalle(programa) },
                )
            }
        }
    }
}

@Composable
private fun FilaCanal(
    fila: CanalGuiaFila,
    ahora: Instant,
    onAbrir: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                // DC-11: área táctil de fila de al menos 48 dp.
                .heightIn(min = 48.dp)
                .clickable(onClick = onAbrir)
                .testTag(tagCanalGuia(fila.canal.canalId)),
    ) {
        Text(
            text = fila.canal.nombre ?: stringResource(R.string.guia_canal_sin_nombre),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.guia_ahora, fila.actual?.titulo ?: stringResource(R.string.guia_sin_programa)),
        )
        fila.actual?.let { programa ->
            programa.categoria?.takeIf { it.isNotBlank() }?.let { categoria ->
                Text(
                    text = stringResource(R.string.guia_categoria, categoria),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            val fraccion = fraccionTranscurrida(programa.inicio, programa.fin, ahora)
            LinearProgressIndicator(
                progress = { fraccion },
                modifier = Modifier.fillMaxWidth().testTag(tagProgresoGuia(fila.canal.canalId)),
            )
            Text(
                text = stringResource(R.string.guia_progreso, (fraccion * 100).toInt()),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            text = stringResource(R.string.guia_siguiente, fila.siguiente?.titulo ?: stringResource(R.string.guia_sin_programa)),
        )
    }
}

@Composable
private fun FilaPrograma(
    programa: ProgramaGuia,
    onAbrir: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onAbrir)
                .testTag(tagProgramaGuia(programa.id)),
    ) {
        Text(text = programa.titulo, style = MaterialTheme.typography.titleSmall)
        programa.subtitulo?.takeIf { it.isNotBlank() }?.let { subtitulo ->
            Text(text = subtitulo, style = MaterialTheme.typography.bodySmall)
        }
        Text(text = rangoLocal(programa.inicio, programa.fin))
        programa.categoria?.takeIf { it.isNotBlank() }?.let { categoria ->
            Text(
                text = stringResource(R.string.guia_categoria, categoria),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        programa.episodeNum?.takeIf { it.isNotBlank() }?.let { episodio ->
            Text(
                text = stringResource(R.string.guia_episodio, episodio),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        programa.descripcion?.takeIf { it.isNotBlank() }?.let { descripcion ->
            Text(text = descripcion, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * Fila de Asociación pendiente como tarjeta (S10): logo del Canal, nombre del
 * Canal de la guía y datos para comparar lado a lado, casilla de selección y
 * acciones de a una. Las acciones conservan sus etiquetas para la suite.
 */
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
@Composable
private fun FilaPendiente(
    asociacion: AsociacionVista,
    clase: ClaseCoincidencia,
    seleccionada: Boolean,
    logoSolicitado: suspend (Long) -> ByteArray?,
    onAlternarSeleccion: () -> Unit,
    onConfirmar: () -> Unit,
    onEditar: () -> Unit,
    onRevocar: () -> Unit,
) {
    val colores = CoperNicoTema.colores
    val forma = RoundedCornerShape(14.dp)
    val nombre = asociacion.canalNombre ?: stringResource(R.string.guia_canal_sin_nombre)
    val logo by
        produceState<ByteArray?>(initialValue = null, asociacion.canalId) {
            value = logoSolicitado(asociacion.canalId)
        }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .panelCoperNico(forma)
                .padding(10.dp)
                .testTag(tagAsociacionPendiente(asociacion.id)),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Checkbox(
                checked = seleccionada,
                onCheckedChange = { onAlternarSeleccion() },
                modifier = Modifier.testTag(tagSeleccionPendiente(asociacion.id)),
            )
            LogoPendiente(nombre = nombre, logo = logo)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = nombre,
                    style = MaterialTheme.typography.titleSmall,
                    color = colores.texto,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (asociacion.nombresGuia.isNotEmpty()) {
                    Text(
                        text =
                            stringResource(
                                R.string.guia_nombres_guia,
                                asociacion.nombresGuia.joinToString(", ") { nombreGuiaVisible(it) },
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colores.textoSecundario,
                    )
                }
                asociacion.canalTvgId?.takeIf { it.isNotBlank() }?.let { tvgId ->
                    Text(
                        text = stringResource(R.string.guia_tvg_id, tvgId),
                        style = MaterialTheme.typography.bodySmall,
                        color = colores.textoSecundario,
                    )
                }
                Text(
                    text = stringResource(R.string.guia_channel_id, asociacion.channelIdTexto),
                    style = MaterialTheme.typography.bodySmall,
                    color = colores.textoSecundario,
                )
                Text(
                    text = stringResource(R.string.guia_estado, asociacion.estado.valor),
                    style = MaterialTheme.typography.bodySmall,
                    color = colores.textoSecundario,
                )
                val esExacta = clase == ClaseCoincidencia.EXACTA
                Text(
                    text =
                        stringResource(
                            if (esExacta) {
                                R.string.guia_coincidencia_exacta
                            } else {
                                R.string.guia_coincidencia_dudosa
                            },
                        ),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (esExacta) colores.azul else colores.rojo,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = onConfirmar,
                modifier = Modifier.heightIn(min = 48.dp).testTag(tagConfirmarAsociacion(asociacion.id)),
            ) { Text(stringResource(R.string.guia_confirmar)) }
            TextButton(
                onClick = onEditar,
                modifier = Modifier.heightIn(min = 48.dp).testTag(tagEditarAsociacionFila(asociacion.id)),
            ) { Text(stringResource(R.string.guia_editar)) }
            TextButton(
                onClick = onRevocar,
                modifier = Modifier.heightIn(min = 48.dp).testTag(tagRevocarAsociacion(asociacion.id)),
            ) { Text(stringResource(R.string.guia_revocar)) }
        }
    }
}

@Composable
private fun LogoPendiente(
    nombre: String,
    logo: ByteArray?,
) {
    val colores = CoperNicoTema.colores
    val forma = RoundedCornerShape(10.dp)
    val bitmap = remember(logo) { logo?.let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size) } }
    Box(
        modifier =
            Modifier
                .size(44.dp)
                .clip(forma)
                .background(
                    Brush.linearGradient(
                        listOf(colores.azul.copy(alpha = 0.65f), colores.superficieVariante),
                    ),
                ),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(4.dp),
            )
        } else {
            Text(
                text = inicialesCanal(nombre),
                style = MaterialTheme.typography.titleSmall,
                color = colores.texto,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

/** Diálogo que muestra cuántas Asociaciones se van a tocar antes de confirmar (S10). */
@Composable
private fun DialogoLotePendiente(
    lote: LotePendiente,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit,
) {
    val titulo =
        stringResource(
            when (lote.accion) {
                AccionLote.CONFIRMAR_TODAS -> R.string.guia_lote_confirmar_todas_titulo
                AccionLote.CONFIRMAR_SELECCIONADAS -> R.string.guia_lote_confirmar_seleccionadas_titulo
                AccionLote.REVOCAR_SELECCIONADAS -> R.string.guia_lote_revocar_seleccionadas_titulo
            },
        )
    val mensaje =
        stringResource(
            when (lote.accion) {
                AccionLote.CONFIRMAR_TODAS -> R.string.guia_lote_confirmar_todas_mensaje
                AccionLote.CONFIRMAR_SELECCIONADAS -> R.string.guia_lote_confirmar_seleccionadas_mensaje
                AccionLote.REVOCAR_SELECCIONADAS -> R.string.guia_lote_revocar_seleccionadas_mensaje
            },
            lote.cantidad,
        )
    AlertDialog(
        onDismissRequest = onCancelar,
        modifier = Modifier.testTag(TAG_DIALOGO_LOTE),
        title = { Text(titulo) },
        text = { Text(mensaje) },
        confirmButton = {
            Button(
                onClick = onConfirmar,
                modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_CONFIRMAR_LOTE),
            ) { Text(stringResource(R.string.guia_confirmar)) }
        },
        dismissButton = {
            TextButton(
                onClick = onCancelar,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.guia_cancelar)) }
        },
    )
}

@Composable
private fun DialogoDetalle(
    programa: ProgramaGuia,
    onCerrar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCerrar,
        modifier = Modifier.testTag(TAG_DETALLE_GUIA),
        title = { Text(programa.titulo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                programa.subtitulo?.takeIf { it.isNotBlank() }?.let { subtitulo ->
                    Text(text = subtitulo, style = MaterialTheme.typography.bodyMedium)
                }
                Text(stringResource(R.string.guia_detalle_inicio, fechaLocal(programa.inicio)))
                Text(stringResource(R.string.guia_detalle_fin, fechaLocal(programa.fin)))
                programa.categoria?.takeIf { it.isNotBlank() }?.let { categoria ->
                    Text(stringResource(R.string.guia_categoria, categoria))
                }
                programa.episodeNum?.takeIf { it.isNotBlank() }?.let { episodio ->
                    Text(stringResource(R.string.guia_episodio, episodio))
                }
                programa.idioma?.takeIf { it.isNotBlank() }?.let { idioma ->
                    Text(stringResource(R.string.guia_idioma, idioma))
                }
                Text(stringResource(R.string.guia_detalle_descripcion))
                Text(
                    text =
                        programa.descripcion
                            ?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.guia_detalle_sin_descripcion),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onCerrar) { Text(stringResource(R.string.guia_cerrar)) }
        },
    )
}

/**
 * Selector de Canal para editar una Asociación (H-05, S14).
 *
 * La lista nunca es el catálogo completo: se consulta acotada y filtrada por la
 * búsqueda, con 250 ms de agrupación y cancelación de la consulta anterior en el
 * ViewModel. [hayMas] avisa que conviene seguir escribiendo en vez de desplazar.
 */
@Composable
private fun DialogoEditarAsociacion(
    canales: List<CanalOpcion>,
    hayMas: Boolean,
    onBuscar: (String) -> Unit,
    onElegir: (Long) -> Unit,
    onCancelar: () -> Unit,
) {
    var consulta by remember { mutableStateOf("") }
    // Primera consulta al abrir: el diálogo nunca arranca vacío a la espera de
    // que el usuario escriba.
    LaunchedEffect(Unit) { onBuscar("") }
    AlertDialog(
        onDismissRequest = onCancelar,
        modifier = Modifier.testTag(TAG_EDITAR_ASOCIACION),
        title = { Text(stringResource(R.string.guia_editar_titulo)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = consulta,
                    onValueChange = { texto ->
                        consulta = texto
                        onBuscar(texto)
                    },
                    modifier = Modifier.fillMaxWidth().testTag(TAG_BUSCAR_CANAL_ASOCIACION),
                    singleLine = true,
                    label = { Text(stringResource(R.string.guia_editar_buscar)) },
                )
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(canales, key = { it.id }) { canal ->
                        TextButton(onClick = { onElegir(canal.id) }) {
                            Text(canal.nombre ?: stringResource(R.string.guia_canal_sin_nombre))
                        }
                    }
                    if (hayMas) {
                        item(key = TAG_EDITAR_ASOCIACION + "-mas") {
                            Text(stringResource(R.string.guia_editar_hay_mas))
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onCancelar) { Text(stringResource(R.string.guia_cancelar)) }
        },
    )
}

private fun rangoLocal(
    inicio: Instant,
    fin: Instant,
): String = "${horaLocal(inicio)}–${horaLocal(fin)}"

/** Fracción transcurrida del programa actual, acotada al rango [0, 1]. */
private fun fraccionTranscurrida(
    inicio: Instant,
    fin: Instant,
    ahora: Instant,
): Float {
    val total = Duration.between(inicio, fin).toMillis()
    if (total <= 0L) return 0f
    val transcurrido = Duration.between(inicio, ahora).toMillis()
    return (transcurrido.toDouble() / total).coerceIn(0.0, 1.0).toFloat()
}

private fun horaLocal(instante: Instant): String =
    DateTimeFormatter
        .ofLocalizedTime(FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())
        .format(instante)

private fun fechaLocal(instante: Instant): String =
    DateTimeFormatter
        .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())
        .format(instante)

package com.copernicotv.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.copernicotv.app.R
import com.copernicotv.app.data.DiagnosticoRecuperacion
import com.copernicotv.app.data.EstadoClaveDatos
import com.copernicotv.app.data.ListaReimportable
import com.copernicotv.core.hmac.FaseIndiceHmac
import com.copernicotv.core.hmac.HmacPendiente

/** Etiqueta del botón que vuelve desde la recuperación a Ajustes. */
const val TAG_VOLVER_RECUPERACION = "volver-recuperacion"

/** Etiqueta del botón explícito que abre la confirmación de recuperación. */
const val TAG_PREPARAR_RECUPERACION = "preparar-recuperacion"

/** Etiqueta del botón que confirma la preparación de la recuperación. */
const val TAG_CONFIRMAR_RECUPERACION = "confirmar-recuperacion"

/** Etiqueta del mensaje de estado de la recuperación. */
const val TAG_ESTADO_RECUPERACION = "estado-recuperacion"

/** Etiqueta del aviso de pérdida de la clave AES. */
const val TAG_AVISO_AES = "aviso-aes"

/** Etiqueta del último aviso de recuperación. */
const val TAG_AVISO_RECUPERACION = "aviso-recuperacion"

/** Etiqueta del botón que confirma la reimportación de una Lista. */
const val TAG_CONFIRMAR_REIMPORTACION = "confirmar-reimportacion"

/**
 * Pantalla de recuperación del índice HMAC (mejora #9, S7).
 *
 * Una sola pantalla para móvil y TV: los controles son Material 3 con altura
 * mínima de 48 dp y el contenido se desplaza en vertical, así que el D-pad los
 * recorre sin tratamiento especial. Toda acción que modifica estado, claves o
 * catálogo pasa por una confirmación visible en la propia pantalla.
 */
@Composable
fun RecuperacionHmacScreen(
    estado: RecuperacionHmacUiState,
    onSolicitarPreparacion: () -> Unit,
    onCancelarConfirmacion: () -> Unit,
    onConfirmarPreparacion: () -> Unit,
    onCambiarBorrador: (HmacPendiente, String) -> Unit,
    onReingresar: (HmacPendiente) -> Unit,
    onElegirArchivo: (Long, Uri) -> Unit,
    onCancelarReimportacion: () -> Unit,
    onConfirmarReimportacion: () -> Unit,
    onOlvidarAviso: () -> Unit,
    onVolver: () -> Unit,
) {
    var listaObjetivo by remember { mutableStateOf<Long?>(null) }
    val selector =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val objetivo = listaObjetivo
            listaObjetivo = null
            if (uri != null && objetivo != null) onElegirArchivo(objetivo, uri)
        }
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CabeceraRecuperacion(onVolver)
            if (estado.trabajando) {
                IndicadorTrabajo()
            }
            SeccionEstado(
                estado = estado,
                onSolicitarPreparacion = onSolicitarPreparacion,
                onCancelarConfirmacion = onCancelarConfirmacion,
                onConfirmarPreparacion = onConfirmarPreparacion,
            )
            estado.aviso?.let { aviso ->
                AvisoRecuperacionFila(aviso = aviso, onOlvidarAviso = onOlvidarAviso)
            }
            SeccionPendientes(
                estado = estado,
                onCambiarBorrador = onCambiarBorrador,
                onReingresar = onReingresar,
            )
            SeccionReimportacion(
                estado = estado,
                onElegirArchivo = { listaId ->
                    listaObjetivo = listaId
                    selector.launch(arrayOf("*/*"))
                },
                onCancelarReimportacion = onCancelarReimportacion,
                onConfirmarReimportacion = onConfirmarReimportacion,
            )
        }
    }
}

@Composable
private fun CabeceraRecuperacion(onVolver: () -> Unit) {
    Text(
        text = stringResource(R.string.recuperacion_titulo),
        style = MaterialTheme.typography.headlineMedium,
    )
    TextButton(
        onClick = onVolver,
        modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_VOLVER_RECUPERACION),
    ) {
        Text(stringResource(R.string.recuperacion_volver))
    }
}

@Composable
private fun IndicadorTrabajo() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.recuperacion_trabajando))
    }
}

@Composable
private fun SeccionEstado(
    estado: RecuperacionHmacUiState,
    onSolicitarPreparacion: () -> Unit,
    onCancelarConfirmacion: () -> Unit,
    onConfirmarPreparacion: () -> Unit,
) {
    estado.fase?.let { fase ->
        Text(
            text = stringResource(R.string.recuperacion_estado, textoFase(fase)),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag(TAG_ESTADO_RECUPERACION),
        )
    }
    estado.diagnostico?.let { diagnostico ->
        Text(textoDiagnostico(diagnostico))
        AvisoClaveAusenteSiAplica(diagnostico.requiereReimportacion)
    }
    if (estado.puedePreparar) {
        Button(
            onClick = onSolicitarPreparacion,
            modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_PREPARAR_RECUPERACION),
        ) {
            Text(stringResource(R.string.recuperacion_preparar))
        }
    }
    if (estado.confirmacionPreparacion) {
        Confirmacion(
            texto = stringResource(R.string.recuperacion_preparar_confirmar),
            onConfirmar = onConfirmarPreparacion,
            onCancelar = onCancelarConfirmacion,
            tagConfirmar = TAG_CONFIRMAR_RECUPERACION,
        )
    }
}

@Composable
private fun AvisoClaveAusenteSiAplica(requiereReimportacion: Boolean) {
    if (!requiereReimportacion) return
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag(TAG_AVISO_AES),
    ) {
        Text(
            text = stringResource(R.string.recuperacion_aviso_aes),
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

@Composable
private fun AvisoRecuperacionFila(
    aviso: AvisoRecuperacion,
    onOlvidarAviso: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = textoAviso(aviso),
            modifier = Modifier.weight(1f).testTag(TAG_AVISO_RECUPERACION),
        )
        TextButton(onClick = onOlvidarAviso) {
            Text(stringResource(R.string.recuperacion_aviso_cerrar))
        }
    }
}

@Composable
private fun SeccionPendientes(
    estado: RecuperacionHmacUiState,
    onCambiarBorrador: (HmacPendiente, String) -> Unit,
    onReingresar: (HmacPendiente) -> Unit,
) {
    if (estado.pendientes.isNotEmpty()) {
        Text(
            text = stringResource(R.string.recuperacion_pendientes, estado.pendientes.size),
            style = MaterialTheme.typography.titleMedium,
        )
        estado.pendientes.forEach { pendiente ->
            FilaPendiente(
                pendiente = pendiente,
                valor = estado.borradores[pendiente.claveUnica].orEmpty(),
                habilitado = !estado.trabajando,
                onCambiarValor = { onCambiarBorrador(pendiente, it) },
                onReingresar = { onReingresar(pendiente) },
            )
        }
    } else if (estado.enRecuperacion) {
        Text(stringResource(R.string.recuperacion_sin_pendientes))
    }
}

@Composable
private fun SeccionReimportacion(
    estado: RecuperacionHmacUiState,
    onElegirArchivo: (Long) -> Unit,
    onCancelarReimportacion: () -> Unit,
    onConfirmarReimportacion: () -> Unit,
) {
    if (estado.puedeReimportar) {
        Text(
            text = stringResource(R.string.recuperacion_reimportar_titulo),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(stringResource(R.string.recuperacion_reimportar_ayuda))
        estado.listas.forEach { lista ->
            FilaListaReimportable(
                lista = lista,
                habilitado = !estado.trabajando && estado.reimportacionPendiente == null,
                onElegirArchivo = { onElegirArchivo(lista.id) },
            )
        }
    }
    estado.reimportacionPendiente?.let { pendiente ->
        Confirmacion(
            texto =
                stringResource(
                    R.string.recuperacion_reimportar_confirmar,
                    pendiente.lista.nombre,
                ),
            onConfirmar = onConfirmarReimportacion,
            onCancelar = onCancelarReimportacion,
            tagConfirmar = TAG_CONFIRMAR_REIMPORTACION,
            etiquetaConfirmar = R.string.recuperacion_reimportar_confirmar_accion,
        )
    }
}

@Composable
private fun FilaListaReimportable(
    lista: ListaReimportable,
    habilitado: Boolean,
    onElegirArchivo: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.recuperacion_lista_fila, lista.nombre, lista.fuente),
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(
            onClick = onElegirArchivo,
            enabled = habilitado,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.recuperacion_reimportar_lista))
        }
    }
}

@Composable
private fun FilaPendiente(
    pendiente: HmacPendiente,
    valor: String,
    habilitado: Boolean,
    onCambiarValor: (String) -> Unit,
    onReingresar: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text =
                    stringResource(
                        R.string.recuperacion_pendiente_fila,
                        pendiente.entidad,
                        pendiente.entidadId,
                        pendiente.columna,
                        pendiente.motivo.codigo,
                    ),
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = valor,
                onValueChange = onCambiarValor,
                label = { Text(stringResource(R.string.recuperacion_valor_original)) },
                singleLine = true,
                enabled = habilitado,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = onReingresar,
                enabled = habilitado && valor.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.recuperacion_reingresar))
            }
        }
    }
}

@Composable
private fun Confirmacion(
    texto: String,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit,
    tagConfirmar: String,
    etiquetaConfirmar: Int = R.string.recuperacion_confirmar,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = texto)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onConfirmar,
                    modifier = Modifier.heightIn(min = 48.dp).testTag(tagConfirmar),
                ) {
                    Text(stringResource(etiquetaConfirmar))
                }
                TextButton(
                    onClick = onCancelar,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.recuperacion_cancelar))
                }
            }
        }
    }
}

private fun textoFase(fase: FaseIndiceHmac): Int =
    when (fase) {
        FaseIndiceHmac.OPERATIVO -> R.string.recuperacion_fase_operativo
        FaseIndiceHmac.RECUPERACION_PENDIENTE -> R.string.recuperacion_fase_pendiente
        FaseIndiceHmac.RECUPERACION_EN_CURSO -> R.string.recuperacion_fase_en_curso
        FaseIndiceHmac.BLOQUEADO_PARCIAL -> R.string.recuperacion_fase_bloqueado
    }

@Composable
private fun textoDiagnostico(diagnostico: DiagnosticoRecuperacion): String {
    val aes =
        stringResource(
            if (diagnostico.aesPresente) R.string.recuperacion_aes_presente else R.string.recuperacion_aes_ausente,
        )
    val datos =
        stringResource(
            when (diagnostico.claveDatos) {
                EstadoClaveDatos.SIN_RAIZ_AES -> R.string.recuperacion_datos_sin_raiz
                EstadoClaveDatos.SOBRE_AUSENTE -> R.string.recuperacion_datos_sobre_ausente
                EstadoClaveDatos.DESPROTEGIBLE -> R.string.recuperacion_datos_desprotegible
                EstadoClaveDatos.SOBRE_NO_DESPROTEGIBLE -> R.string.recuperacion_datos_sobre_no_desprotegible
            },
        )
    return stringResource(R.string.recuperacion_diagnostico, aes, datos)
}

@Composable
private fun textoAviso(aviso: AvisoRecuperacion): String =
    when (aviso) {
        AvisoRecuperacion.RecuperacionCompletada -> stringResource(R.string.recuperacion_aviso_completada)
        is AvisoRecuperacion.RecuperacionPendiente ->
            stringResource(R.string.recuperacion_aviso_pendiente, aviso.filasPendientes)
        is AvisoRecuperacion.RequiereReimportacion ->
            stringResource(R.string.recuperacion_aviso_requiere_reimportacion)
        AvisoRecuperacion.FaseInvalida -> stringResource(R.string.recuperacion_aviso_fase_invalida)
        is AvisoRecuperacion.Rechazada ->
            stringResource(R.string.recuperacion_aviso_rechazada, aviso.motivo.codigo)
        AvisoRecuperacion.ReingresoAplicado -> stringResource(R.string.recuperacion_aviso_reingreso_aplicado)
        is AvisoRecuperacion.ReingresoRechazado ->
            stringResource(R.string.recuperacion_aviso_reingreso_rechazado, aviso.motivo)
        is AvisoRecuperacion.ReimportacionAplicada,
        is AvisoRecuperacion.ReimportacionFallida,
        AvisoRecuperacion.ReimportacionNoPermitida,
        AvisoRecuperacion.ArchivoIlegible,
        is AvisoRecuperacion.Error,
        -> textoAvisoReimportacion(aviso)
    }

@Composable
private fun textoAvisoReimportacion(aviso: AvisoRecuperacion): String =
    when (aviso) {
        is AvisoRecuperacion.ReimportacionAplicada ->
            stringResource(
                R.string.recuperacion_aviso_reimportacion_aplicada,
                aviso.lista,
                aviso.nuevas,
                aviso.actualizadas,
            )
        is AvisoRecuperacion.ReimportacionFallida ->
            stringResource(
                R.string.recuperacion_aviso_reimportacion_fallida,
                aviso.codigo ?: stringResource(R.string.recuperacion_desconocido),
            )
        AvisoRecuperacion.ReimportacionNoPermitida ->
            stringResource(R.string.recuperacion_aviso_reimportacion_no_permitida)
        AvisoRecuperacion.ArchivoIlegible -> stringResource(R.string.recuperacion_aviso_archivo_ilegible)
        is AvisoRecuperacion.Error ->
            stringResource(
                R.string.recuperacion_aviso_error,
                aviso.detalle ?: stringResource(R.string.recuperacion_desconocido),
            )
        else -> stringResource(R.string.recuperacion_desconocido)
    }

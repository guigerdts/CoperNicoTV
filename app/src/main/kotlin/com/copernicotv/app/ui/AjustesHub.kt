package com.copernicotv.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.copernicotv.app.R
import com.copernicotv.app.data.ListaResumen
import com.copernicotv.core.tema.TemaUi

/** Etiqueta del acceso a Conexiones dentro de Ajustes. */
const val TAG_AJUSTES_CONEXIONES = "ajustes-conexiones"

/** Etiqueta del acceso a la administración de Guías dentro de Ajustes. */
const val TAG_AJUSTES_GUIAS = "ajustes-guias"

/** Etiqueta del acceso a Actualizaciones (OTA) dentro de Ajustes. */
const val TAG_AJUSTES_OTA = "ajustes-ota"

/**
 * Central de Ajustes (S4): listas, importación y actualización viven aquí,
 * agrupadas con fuentes, guías, personalización y aplicación.
 */
@Suppress("LongParameterList")
@Composable
internal fun AjustesHub(
    estado: CatalogoUiState,
    listas: List<ListaResumen>,
    tema: TemaUi,
    acciones: CatalogoAcciones,
    onDialogo: (DialogoCatalogo) -> Unit,
    onAbrirConexiones: () -> Unit,
    onAbrirGuias: () -> Unit,
    onAbrirOta: () -> Unit,
) {
    val listaActiva = listas.firstOrNull { it.activa }
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SeccionAjustes(titulo = stringResource(R.string.inicio_mis_listas)) {
            SelectorLista(
                listas = listas,
                listaActiva = listaActiva,
                onSeleccionar = acciones.onSeleccionarLista,
                onNueva = { onDialogo(DialogoCatalogo.NuevaLista) },
                onRenombrar = {
                    listaActiva?.let { onDialogo(DialogoCatalogo.RenombrarLista(it)) }
                },
                onEliminar = {
                    listaActiva?.let { onDialogo(DialogoCatalogo.EliminarLista(it)) }
                },
            )
            AccionesImportacion(estado = estado, acciones = acciones, onDialogo = onDialogo)
            AccionActualizar(estado = estado, listaActiva = listaActiva, acciones = acciones)
            BotonNuevoCanalAjustes(
                listaActiva = listaActiva,
                onDialogo = onDialogo,
            )
            if (estado.ultimoInformeImportacion != null) {
                BotonAjustes(
                    texto = stringResource(R.string.catalogo_informe_ultima_importacion),
                    tag = TAG_INFORME_IMPORTACION,
                    onClick = { onDialogo(DialogoCatalogo.InformeImportacion) },
                )
            }
            MensajesAjustes(estado)
        }
        SeccionAjustes(titulo = stringResource(R.string.inicio_seccion_fuentes)) {
            BotonAjustes(
                texto = stringResource(R.string.fuentes_titulo),
                tag = TAG_FUENTES,
                onClick = acciones.onAbrirFuentes,
            )
            BotonAjustes(
                texto = stringResource(R.string.inicio_conexiones),
                tag = TAG_AJUSTES_CONEXIONES,
                onClick = onAbrirConexiones,
            )
            BotonAjustes(
                texto = stringResource(R.string.inicio_guias),
                tag = TAG_AJUSTES_GUIAS,
                onClick = onAbrirGuias,
            )
        }
        SeccionAjustes(titulo = stringResource(R.string.inicio_seccion_personalizacion)) {
            BotonAjustes(
                texto = stringResource(R.string.catalogo_colecciones),
                tag = TAG_COLECCIONES,
                onClick = { onDialogo(DialogoCatalogo.Colecciones) },
            )
            BotonAjustes(
                texto = stringResource(R.string.catalogo_perfiles),
                tag = TAG_PERFILES,
                onClick = { onDialogo(DialogoCatalogo.Perfiles) },
            )
            BotonAjustes(
                texto = stringResource(R.string.inicio_privacidad),
                tag = TAG_PRIVACIDAD,
                onClick = { onDialogo(DialogoCatalogo.Privacidad()) },
            )
        }
        SeccionAjustes(titulo = stringResource(R.string.inicio_apariencia)) {
            val etiquetaTema =
                if (tema == TemaUi.CLARO) {
                    R.string.catalogo_tema_claro
                } else {
                    R.string.catalogo_tema_oscuro
                }
            BotonAjustes(
                texto = stringResource(etiquetaTema),
                tag = TAG_TEMA,
                onClick = acciones.onAlternarTema,
            )
        }
        SeccionAjustes(titulo = stringResource(R.string.inicio_seccion_app)) {
            BotonAjustes(
                texto = stringResource(R.string.inicio_actualizaciones),
                tag = TAG_AJUSTES_OTA,
                onClick = onAbrirOta,
            )
        }
    }
}

@Composable
private fun SeccionAjustes(
    titulo: String,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .panelCoperNico(RoundedCornerShape(14.dp))
                .fillMaxWidth()
                .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = titulo,
            style = MaterialTheme.typography.titleSmall,
            color = CoperNicoTema.colores.azul,
        )
        contenido()
    }
}

@Composable
private fun BotonAjustes(
    texto: String,
    tag: String,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag),
    ) {
        Text(
            text = texto,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Start,
        )
    }
}

@Composable
private fun BotonNuevoCanalAjustes(
    listaActiva: ListaResumen?,
    onDialogo: (DialogoCatalogo) -> Unit,
) {
    Button(
        onClick = { onDialogo(DialogoCatalogo.NuevoCanal) },
        enabled = listaActiva != null,
        modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_NUEVO_CANAL),
    ) {
        Text(stringResource(R.string.catalogo_nuevo_canal))
    }
}

@Composable
private fun MensajesAjustes(estado: CatalogoUiState) {
    val rojo = CoperNicoTema.colores.rojo
    estado.mensaje?.let { codigo ->
        Text(
            text = stringResource(R.string.catalogo_error, codigo),
            style = MaterialTheme.typography.bodyMedium,
            color = rojo,
        )
    }
    estado.mensajeAccion?.let { codigo ->
        Text(
            text = stringResource(R.string.catalogo_accion_error, codigo),
            style = MaterialTheme.typography.bodyMedium,
            color = rojo,
            modifier = Modifier.testTag(TAG_ERROR_ACCION),
        )
    }
}

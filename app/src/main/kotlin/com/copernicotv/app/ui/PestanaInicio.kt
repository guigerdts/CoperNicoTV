package com.copernicotv.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.copernicotv.app.R
import com.copernicotv.app.data.CriteriosBusqueda

/** Pestañas principales del inicio (S4). */
enum class PestanaInicio { CANALES, GUIA, FAVORITOS, AJUSTES }

/** Etiqueta del logo de la barra superior. */
const val TAG_LOGO_INICIO = "logo-inicio"

/** Etiqueta del acceso a la pestaña Canales. */
const val TAG_NAV_CANALES = "nav-canales"

/** Etiqueta del acceso a la pestaña Guía. */
const val TAG_NAV_GUIA = "nav-guia"

/** Etiqueta del acceso a la pestaña Favoritos. */
const val TAG_NAV_FAVORITOS = "nav-favoritos"

/** Etiqueta del acceso a la pestaña Ajustes. */
const val TAG_NAV_AJUSTES = "nav-ajustes"

private data class DestinoInicio(
    val pestana: PestanaInicio,
    val etiqueta: Int,
    val tag: String,
)

private val DESTINOS_INICIO =
    listOf(
        DestinoInicio(PestanaInicio.CANALES, R.string.inicio_nav_canales, TAG_NAV_CANALES),
        DestinoInicio(PestanaInicio.GUIA, R.string.inicio_nav_guia, TAG_NAV_GUIA),
        DestinoInicio(PestanaInicio.FAVORITOS, R.string.inicio_nav_favoritos, TAG_NAV_FAVORITOS),
        DestinoInicio(PestanaInicio.AJUSTES, R.string.inicio_nav_ajustes, TAG_NAV_AJUSTES),
    )

/**
 * Shell del inicio (S4): barra superior con logo, búsqueda y Ajustes; navegación
 * inferior en móvil y lateral en TV alrededor del contenido de la pestaña.
 */
@Composable
internal fun ShellInicio(
    pestana: PestanaInicio,
    esTv: Boolean,
    criterios: CriteriosBusqueda,
    acciones: CatalogoAcciones,
    onPestana: (PestanaInicio) -> Unit,
    contenido: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            BarraSuperior(
                pestana = pestana,
                esTv = esTv,
                criterios = criterios,
                acciones = acciones,
            )
            if (esTv) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    NavegacionLateral(pestana = pestana, onPestana = onPestana)
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) { contenido() }
                }
            } else {
                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) { contenido() }
                    NavegacionInferior(pestana = pestana, onPestana = onPestana)
                }
            }
        }
    }
}

@Composable
private fun BarraSuperior(
    pestana: PestanaInicio,
    esTv: Boolean,
    criterios: CriteriosBusqueda,
    acciones: CatalogoAcciones,
) {
    val colores = CoperNicoTema.colores
    // S12: el buscador solo existe en Canales; Ajustes vive en la navegación.
    val mostrarBusqueda = pestana == PestanaInicio.CANALES
    val logo: @Composable () -> Unit = {
        Text(
            text = stringResource(R.string.inicio_logo),
            style = if (esTv) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            color = colores.azul,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.testTag(TAG_LOGO_INICIO),
        )
    }
    val fondo =
        Modifier
            .fillMaxWidth()
            .background(colores.panel)
            .border(BorderStroke(1.dp, colores.borde))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    if (esTv) {
        Row(
            modifier = fondo,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            logo()
            if (mostrarBusqueda) {
                CampoBusqueda(
                    criterios = criterios,
                    acciones = acciones,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    } else {
        Column(
            modifier = fondo,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            logo()
            if (mostrarBusqueda) {
                CampoBusqueda(criterios = criterios, acciones = acciones, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun CampoBusqueda(
    criterios: CriteriosBusqueda,
    acciones: CatalogoAcciones,
    modifier: Modifier = Modifier,
) {
    val manejadorFoco = LocalFocusManager.current
    OutlinedTextField(
        value = criterios.texto,
        onValueChange = acciones.onTexto,
        label = { Text(stringResource(R.string.inicio_buscar)) },
        singleLine = true,
        trailingIcon = {
            // S12: un único «Limpiar» (X) en el buscador, visible si hay
            // cualquier criterio activo.
            if (hayCriteriosParaLimpiar(criterios)) {
                IconButton(
                    onClick = acciones.onLimpiar,
                    modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_LIMPIAR),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_cerrar),
                        contentDescription = stringResource(R.string.catalogo_limpiar),
                        tint = CoperNicoTema.colores.textoSecundario,
                    )
                }
            }
        },
        modifier =
            modifier
                .onPreviewKeyEvent { evento ->
                    evento.type == KeyEventType.KeyUp &&
                        when (evento.key) {
                            Key.DirectionDown -> manejadorFoco.moveFocus(FocusDirection.Down)
                            Key.DirectionUp -> manejadorFoco.moveFocus(FocusDirection.Up)
                            else -> false
                        }
                }
                .testTag(TAG_BUSCAR),
    )
}

@Composable
private fun NavegacionInferior(
    pestana: PestanaInicio,
    onPestana: (PestanaInicio) -> Unit,
) {
    val colores = CoperNicoTema.colores
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colores.panel)
                .border(BorderStroke(1.dp, colores.borde))
                .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DESTINOS_INICIO.forEach { destino ->
            BotonNavegacion(
                destino = destino,
                seleccionado = pestana == destino.pestana,
                onClick = { onPestana(destino.pestana) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun NavegacionLateral(
    pestana: PestanaInicio,
    onPestana: (PestanaInicio) -> Unit,
) {
    val colores = CoperNicoTema.colores
    Column(
        modifier =
            Modifier
                .width(164.dp)
                .fillMaxHeight()
                .background(colores.panel)
                .border(BorderStroke(1.dp, colores.borde))
                .verticalScroll(rememberScrollState())
                .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DESTINOS_INICIO.forEach { destino ->
            BotonNavegacion(
                destino = destino,
                seleccionado = pestana == destino.pestana,
                onClick = { onPestana(destino.pestana) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun BotonNavegacion(
    destino: DestinoInicio,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colores = CoperNicoTema.colores
    val forma = RoundedCornerShape(12.dp)
    TextButton(
        onClick = onClick,
        modifier =
            modifier
                .heightIn(min = 56.dp)
                .background(if (seleccionado) colores.azul.copy(alpha = 0.18f) else Color.Transparent, forma)
                .testTag(destino.tag),
        colors =
            ButtonDefaults.textButtonColors(
                contentColor = if (seleccionado) colores.azul else colores.textoSecundario,
            ),
    ) {
        Text(
            text = stringResource(destino.etiqueta),
            textAlign = TextAlign.Center,
        )
    }
}

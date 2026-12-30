package com.copernicotv.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.copernicotv.app.R
import com.copernicotv.app.data.CanalCuadricula
import com.copernicotv.app.data.CanalGuia
import com.copernicotv.app.data.ProgramaGuia
import com.copernicotv.core.epg.VentanaDia
import com.copernicotv.core.epg.categoriasCuadricula
import com.copernicotv.core.epg.filtrarCuadricula
import com.copernicotv.core.epg.ventanaDia
import java.time.Instant
import java.time.LocalDate

/** Etiqueta de la cuadrícula horaria (S6). */
const val TAG_CUADRICULA_GUIA = "cuadricula-guia"

/** Etiqueta del botón «Ir a ahora» (S6). */
const val TAG_IR_A_AHORA_GUIA = "ir-a-ahora-guia"

/** Etiqueta del botón de día anterior (S6). */
const val TAG_DIA_ANTERIOR_GUIA = "dia-anterior-guia"

/** Etiqueta del botón de día siguiente (S6). */
const val TAG_DIA_SIGUIENTE_GUIA = "dia-siguiente-guia"

/** Etiqueta del filtro «Todas» de categorías (S6). */
const val TAG_FILTRO_TODAS_GUIA = "filtro-todas-guia"

/** Etiqueta del filtro de favoritos (S6). */
const val TAG_FILTRO_FAVORITOS_GUIA = "filtro-favoritos-guia"

/** Etiqueta del selector desplegable de categorías (S11). */
const val TAG_SELECTOR_CATEGORIA_GUIA = "selector-categoria-guia"

private const val PREFIJO_TAG_CATEGORIA_GUIA = "filtro-categoria-guia-"

/** Etiqueta del aviso «Sin información» de un Canal concreto (S6). */
fun tagSinInformacionGuia(canalId: Long): String = "sin-informacion-guia-$canalId"

/** Etiqueta de la línea roja de «ahora» de un Canal concreto (S6). */
fun tagLineaAhoraGuia(canalId: Long): String = "linea-ahora-guia-$canalId"

/** Etiqueta del filtro de una categoría concreta (S6). */
fun tagFiltroCategoriaGuia(categoria: String): String = PREFIJO_TAG_CATEGORIA_GUIA + categoria

/** Ancho mínimo de un bloque de programa para que siga siendo tocable (S6). */
private val ANCHO_MINIMO_BLOQUE_GUIA = 12.dp

private val PADDING_CANAL_GUIA = 6.dp
private val PADDING_BLOQUE_GUIA = 3.dp
private val PADDING_TEXTO_BLOQUE_GUIA = 4.dp

/** Eventos de la cuadrícula horaria (S6). */
data class CuadriculaAcciones(
    val onDiaAnterior: () -> Unit,
    val onDiaSiguiente: () -> Unit,
    val onIrAhora: () -> Unit,
    val onSeleccionarCategoria: (String?) -> Unit,
    val onAlternarSoloFavoritos: () -> Unit,
)

/**
 * Cuadrícula horaria de la Guía (S6/S11).
 *
 * Cada Canal ocupa una fila: una columna fija y angosta con logo y nombre y
 * sus programas a lo largo de un eje temporal ancho con desplazamiento
 * horizontal, línea roja para «ahora», selector de día, «Ir a ahora» y filtros
 * de categoría (desplegable) y favoritos en una sola fila desplazable.
 *
 * S15: los programas consecutivos con el mismo título se agrupan en un solo
 * bloque visible, el título de un bloque que empezó antes del borde visible se
 * corre para seguir a la vista y «Sin información» se dibuja fuera del
 * desplazamiento horizontal para verse siempre.
 */
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
@Composable
internal fun CuadriculaHoraria(
    estado: GuiaUiState,
    ahora: Instant,
    acciones: CuadriculaAcciones,
    logoSolicitado: suspend (Long) -> ByteArray?,
    onAbrirCanal: (CanalGuia) -> Unit,
    onAbrirDetalle: (ProgramaGuia) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colores = CoperNicoTema.colores
    val zona = remember { java.time.ZoneId.systemDefault() }
    val dia = estado.diaSeleccionado
    val hoy = remember(ahora, zona) { ahora.atZone(zona).toLocalDate() }
    val ventana = remember(dia, zona) { dia?.let { ventanaDia(it, zona) } }
    val marcas = remember(ventana) { ventana?.marcasHorarias().orEmpty() }
    val filas =
        remember(estado.cuadricula, estado.categoriaFiltro, estado.soloFavoritos) {
            filtrarCuadricula(estado.cuadricula, estado.categoriaFiltro, estado.soloFavoritos)
        }
    val categorias = remember(estado.cuadricula) { categoriasCuadricula(estado.cuadricula) }
    val desplazamiento = rememberScrollState()
    val densidad = LocalDensity.current
    val configuracion = LocalConfiguration.current
    val escalaFuente = configuracion.fontScale
    val anchoPantallaDp = configuracion.screenWidthDp.toFloat()
    val anchoCanal = anchoCanalGuia(anchoPantallaDp, escalaFuente).dp
    val anchoHora = anchoHoraGuia(anchoPantallaDp).dp
    val altoFila = altoFilaGuia(escalaFuente).dp
    Column(
        modifier = modifier.fillMaxWidth().testTag(TAG_CUADRICULA_GUIA),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ControlesCuadricula(
            estado = estado,
            dia = dia,
            hoy = hoy,
            categorias = categorias,
            acciones = acciones,
        )
        if (ventana == null) return@Column
        val anchoTotal = anchoHora * marcas.size
        val anchoTotalPx = with(densidad) { anchoTotal.toPx() }
        LaunchedEffect(estado.irAhoraSolicitado, ventana, anchoTotal) {
            val fraccion = ventana.fraccionAhora(ahora)
            if (fraccion == null) {
                desplazamiento.scrollTo(0)
                return@LaunchedEffect
            }
            val totalPx = with(densidad) { anchoTotal.toPx() }
            val destino = (fraccion * totalPx - desplazamiento.viewportSize / 2f).toInt().coerceAtLeast(0)
            desplazamiento.animateScrollTo(destino)
        }
        CabeceraHoras(
            marcas = marcas,
            anchoTotal = anchoTotal,
            anchoCanal = anchoCanal,
            anchoHora = anchoHora,
            desplazamiento = desplazamiento,
        )
        if (filas.isEmpty()) {
            Text(
                text = stringResource(R.string.guia_filtro_sin_resultados),
                style = MaterialTheme.typography.bodyMedium,
                color = colores.textoSecundario,
            )
            return@Column
        }
        val estadoFilas = rememberLazyListState()
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = estadoFilas,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(filas, key = { it.canal.canalId }) { fila ->
                FilaCuadricula(
                    fila = fila,
                    ventana = ventana,
                    ahora = ahora,
                    anchoTotal = anchoTotal,
                    anchoTotalPx = anchoTotalPx,
                    anchoCanal = anchoCanal,
                    altoFila = altoFila,
                    escalaFuente = escalaFuente,
                    desplazamiento = desplazamiento,
                    logoSolicitado = logoSolicitado,
                    onAbrirCanal = { onAbrirCanal(fila.canal) },
                    onAbrirDetalle = onAbrirDetalle,
                )
            }
        }
    }
}

@Suppress("LongMethod")
@Composable
private fun ControlesCuadricula(
    estado: GuiaUiState,
    dia: LocalDate?,
    hoy: LocalDate,
    categorias: List<String>,
    acciones: CuadriculaAcciones,
) {
    val colores = CoperNicoTema.colores
    val etiquetaAnterior = stringResource(R.string.guia_dia_anterior)
    val etiquetaSiguiente = stringResource(R.string.guia_dia_siguiente)
    val etiquetaTodas = stringResource(R.string.guia_filtro_todas)
    val etiquetaFavoritos = stringResource(R.string.guia_filtro_favoritos)
    val etiquetaCategoria = stringResource(R.string.guia_categoria_icono)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = acciones.onDiaAnterior,
            modifier =
                Modifier
                    .testTag(TAG_DIA_ANTERIOR_GUIA)
                    .semantics { contentDescription = etiquetaAnterior },
        ) {
            Text("‹", style = MaterialTheme.typography.titleMedium, color = colores.texto, maxLines = 1)
        }
        // La etiqueta de día ocupa el espacio flexible: en pantallas angostas se
        // acorta a «Hoy»/«Ayer»/«Mañana» o a la fecha abreviada sin recortarse.
        Text(
            text = etiquetaDiaGuia(dia, hoy),
            style = MaterialTheme.typography.titleSmall,
            color = colores.texto,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = acciones.onDiaSiguiente,
            modifier =
                Modifier
                    .testTag(TAG_DIA_SIGUIENTE_GUIA)
                    .semantics { contentDescription = etiquetaSiguiente },
        ) {
            Text("›", style = MaterialTheme.typography.titleMedium, color = colores.texto, maxLines = 1)
        }
        TextButton(
            onClick = acciones.onIrAhora,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_IR_A_AHORA_GUIA),
        ) {
            Text(stringResource(R.string.guia_ahora_boton), style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
        SelectorCategoriaGuia(
            categoriaActiva = estado.categoriaFiltro,
            etiquetaCategoria = etiquetaCategoria,
            etiquetaTodas = etiquetaTodas,
            categorias = categorias,
            acciones = acciones,
        )
        IconButton(
            onClick = acciones.onAlternarSoloFavoritos,
            modifier =
                Modifier
                    .testTag(TAG_FILTRO_FAVORITOS_GUIA)
                    .semantics {
                        contentDescription = etiquetaFavoritos
                        if (estado.soloFavoritos) stateDescription = etiquetaFavoritos
                    },
        ) {
            Icon(
                painter =
                    painterResource(
                        if (estado.soloFavoritos) {
                            R.drawable.ic_reproductor_favorito_lleno
                        } else {
                            R.drawable.ic_reproductor_favorito
                        },
                    ),
                contentDescription = null,
                tint = if (estado.soloFavoritos) colores.rojo else colores.texto,
            )
        }
    }
}

/** Selector de categoría como icono con menú desplegable (S18). */
@Composable
private fun SelectorCategoriaGuia(
    categoriaActiva: String?,
    etiquetaCategoria: String,
    etiquetaTodas: String,
    categorias: List<String>,
    acciones: CuadriculaAcciones,
) {
    var expandido by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { expandido = true },
            modifier =
                Modifier
                    .testTag(TAG_SELECTOR_CATEGORIA_GUIA)
                    .semantics {
                        contentDescription = etiquetaCategoria
                        stateDescription = categoriaActiva ?: etiquetaTodas
                    },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_guia_categoria),
                contentDescription = null,
                tint = if (categoriaActiva != null) CoperNicoTema.colores.azul else CoperNicoTema.colores.texto,
            )
        }
        DropdownMenu(expanded = expandido, onDismissRequest = { expandido = false }) {
            DropdownMenuItem(
                text = { Text(etiquetaTodas) },
                onClick = {
                    acciones.onSeleccionarCategoria(null)
                    expandido = false
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_FILTRO_TODAS_GUIA),
            )
            categorias.forEach { categoria ->
                DropdownMenuItem(
                    text = { Text(categoria) },
                    onClick = {
                        acciones.onSeleccionarCategoria(categoria)
                        expandido = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag(tagFiltroCategoriaGuia(categoria)),
                )
            }
        }
    }
}

@Composable
private fun CabeceraHoras(
    marcas: List<Instant>,
    anchoTotal: Dp,
    anchoCanal: Dp,
    anchoHora: Dp,
    desplazamiento: ScrollState,
) {
    val colores = CoperNicoTema.colores
    Row(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.width(anchoCanal))
        Row(modifier = Modifier.weight(1f).horizontalScroll(desplazamiento)) {
            Row(modifier = Modifier.width(anchoTotal)) {
                marcas.forEach { marca ->
                    Text(
                        text = horaLocal(marca),
                        style = MaterialTheme.typography.labelSmall,
                        color = colores.textoSecundario,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(anchoHora).padding(start = PADDING_BLOQUE_GUIA),
                    )
                }
            }
        }
    }
}

@Suppress("LongParameterList", "LongMethod")
@Composable
private fun FilaCuadricula(
    fila: CanalCuadricula,
    ventana: VentanaDia,
    ahora: Instant,
    anchoTotal: Dp,
    anchoTotalPx: Float,
    anchoCanal: Dp,
    altoFila: Dp,
    escalaFuente: Float,
    desplazamiento: ScrollState,
    logoSolicitado: suspend (Long) -> ByteArray?,
    onAbrirCanal: () -> Unit,
    onAbrirDetalle: (ProgramaGuia) -> Unit,
) {
    val colores = CoperNicoTema.colores
    val nombre = fila.canal.nombre ?: stringResource(R.string.guia_canal_sin_nombre)
    val logo by
        produceState<ByteArray?>(initialValue = null, fila.canal.canalId) {
            value = logoSolicitado(fila.canal.canalId)
        }
    val bloques =
        remember(fila.programas, ventana, ahora) {
            agruparBloquesGuia(fila.programas, ventana, ahora)
        }
    val fraccionAhora = ventana.fraccionAhora(ahora)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = altoFila)
                .panelCoperNico(RoundedCornerShape(12.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier =
                Modifier
                    .width(anchoCanal)
                    .heightIn(min = altoFila)
                    .clickable(onClick = onAbrirCanal)
                    .testTag(tagCanalGuia(fila.canal.canalId))
                    .padding(PADDING_CANAL_GUIA),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LogoGuia(nombre = nombre, logo = logo, tamano = 24.dp)
                Text(
                    text = nombre,
                    style = MaterialTheme.typography.labelMedium,
                    color = colores.texto,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (bloques.isEmpty()) {
            // El aviso vive fuera del desplazamiento horizontal para que se vea
            // siempre, sin importar a qué hora esté desplazada la cuadrícula.
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .height(altoFila)
                        .background(colores.superficie)
                        .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = stringResource(R.string.guia_sin_informacion),
                    style = MaterialTheme.typography.bodySmall,
                    color = colores.textoSecundario,
                    modifier = Modifier.testTag(tagSinInformacionGuia(fila.canal.canalId)),
                )
            }
        } else {
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .height(altoFila)
                        .background(colores.superficie)
                        .horizontalScroll(desplazamiento),
            ) {
                Box(modifier = Modifier.width(anchoTotal).height(altoFila)) {
                    bloques.forEach { bloque ->
                        BloqueProgramaCuadricula(
                            bloque = bloque,
                            anchoTotal = anchoTotal,
                            anchoTotalPx = anchoTotalPx,
                            altoFila = altoFila,
                            escalaFuente = escalaFuente,
                            esActual = !bloque.inicio.isAfter(ahora) && ahora.isBefore(bloque.fin),
                            desplazamiento = desplazamiento,
                            onAbrir = { onAbrirDetalle(bloque.ancla) },
                        )
                    }
                    if (fraccionAhora != null) {
                        Box(
                            modifier =
                                Modifier
                                    .offset(x = anchoTotal * fraccionAhora)
                                    .width(2.dp)
                                    .height(altoFila)
                                    .background(colores.rojo)
                                    .testTag(tagLineaAhoraGuia(fila.canal.canalId)),
                        )
                    }
                }
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun BloqueProgramaCuadricula(
    bloque: BloqueGuia,
    anchoTotal: Dp,
    anchoTotalPx: Float,
    altoFila: Dp,
    escalaFuente: Float,
    esActual: Boolean,
    desplazamiento: ScrollState,
    onAbrir: () -> Unit,
) {
    val colores = CoperNicoTema.colores
    val ancho =
        (anchoTotal * (bloque.bloque.finFraccion - bloque.bloque.inicioFraccion))
            .coerceAtLeast(ANCHO_MINIMO_BLOQUE_GUIA)
    val mostrarTexto = mostrarTextoBloqueGuia(ancho.value, escalaFuente)
    val hora = horaLocal(bloque.inicio)
    val inicioPx = anchoTotalPx * bloque.bloque.inicioFraccion
    val finPx = anchoTotalPx * bloque.bloque.finFraccion
    Box(
        modifier =
            Modifier
                .offset(x = anchoTotal * bloque.bloque.inicioFraccion)
                .width(ancho)
                .height(altoFila)
                .padding(PADDING_BLOQUE_GUIA)
                .clip(RoundedCornerShape(8.dp))
                .background(if (esActual) colores.azul.copy(alpha = 0.28f) else colores.panel)
                .then(
                    if (mostrarTexto) {
                        Modifier
                    } else {
                        Modifier.semantics { contentDescription = "${bloque.ancla.titulo}, $hora" }
                    },
                )
                .clickable(onClick = onAbrir)
                .testTag(tagProgramaGuia(bloque.ancla.id))
                .padding(PADDING_TEXTO_BLOQUE_GUIA),
    ) {
        if (mostrarTexto) {
            // Si el bloque empezó antes del borde visible, el texto se corre
            // dentro del bloque para que el título quede a la vista (S15).
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier =
                    Modifier.graphicsLayer {
                        translationX = desplazamientoTituloBloque(inicioPx, finPx, desplazamiento.value)
                    },
            ) {
                Text(
                    text = bloque.ancla.titulo,
                    style = MaterialTheme.typography.bodySmall,
                    color = colores.texto,
                    fontWeight = if (esActual) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = hora,
                    style = MaterialTheme.typography.labelSmall,
                    color = colores.textoSecundario,
                    maxLines = 1,
                )
            }
        }
    }
}

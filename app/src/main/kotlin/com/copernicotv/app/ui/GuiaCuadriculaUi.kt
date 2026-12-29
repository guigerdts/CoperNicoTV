package com.copernicotv.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.copernicotv.app.R
import com.copernicotv.app.data.CanalCuadricula
import com.copernicotv.app.data.CanalGuia
import com.copernicotv.app.data.CanalGuiaFila
import com.copernicotv.app.data.ProgramaGuia
import com.copernicotv.core.epg.BloquePrograma
import com.copernicotv.core.epg.VentanaDia
import com.copernicotv.core.epg.categoriasCuadricula
import com.copernicotv.core.epg.filtrarCuadricula
import com.copernicotv.core.epg.ventanaDia
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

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

/** Etiqueta del aviso «Sin información» de un Canal concreto (S6). */
fun tagSinInformacionGuia(canalId: Long): String = "sin-informacion-guia-$canalId"

/** Etiqueta de la línea roja de «ahora» de un Canal concreto (S6). */
fun tagLineaAhoraGuia(canalId: Long): String = "linea-ahora-guia-$canalId"

/** Etiqueta del filtro de una categoría concreta (S6). */
fun tagFiltroCategoriaGuia(categoria: String): String = "filtro-categoria-guia-$categoria"

/** Ancho fijo de la columna de Canales de la cuadrícula (S6). */
private val ANCHO_CANAL_GUIA = 148.dp

/** Ancho de una hora en el eje temporal de la cuadrícula (S6). */
private val ANCHO_HORA_GUIA = 96.dp

/** Alto de cada fila de la cuadrícula (S6). */
private val ALTO_FILA_GUIA = 104.dp

/** Ancho mínimo de un bloque de programa para que siga siendo tocable (S6). */
private val ANCHO_MINIMO_BLOQUE_GUIA = 12.dp

/** Eventos de la cuadrícula horaria (S6). */
data class CuadriculaAcciones(
    val onDiaAnterior: () -> Unit,
    val onDiaSiguiente: () -> Unit,
    val onIrAhora: () -> Unit,
    val onSeleccionarCategoria: (String?) -> Unit,
    val onAlternarSoloFavoritos: () -> Unit,
)

internal fun fechaDiaLocal(dia: LocalDate): String = dia.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

/**
 * Cuadrícula horaria de la Guía (S6).
 *
 * Cada Canal ocupa una fila: logo y nombre a la izquierda y sus programas a lo
 * largo del tiempo, con una línea roja para «ahora», selector de día, «Ir a
 * ahora» y filtros de categoría y favoritos. Los Canales sin programas en la
 * ventana muestran «Sin información». Tocar el Canal abre la vista temporal
 * paginada; tocar un programa abre su tarjeta de detalle.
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
    val zona = remember { ZoneId.systemDefault() }
    val dia = estado.diaSeleccionado
    val ventana = remember(dia, zona) { dia?.let { ventanaDia(it, zona) } }
    val marcas = remember(ventana) { ventana?.marcasHorarias().orEmpty() }
    val filas =
        remember(estado.cuadricula, estado.categoriaFiltro, estado.soloFavoritos) {
            filtrarCuadricula(estado.cuadricula, estado.categoriaFiltro, estado.soloFavoritos)
        }
    val categorias = remember(estado.cuadricula) { categoriasCuadricula(estado.cuadricula) }
    val desplazamiento = rememberScrollState()
    val densidad = LocalDensity.current
    Column(
        modifier = modifier.fillMaxWidth().testTag(TAG_CUADRICULA_GUIA),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ControlesCuadricula(
            estado = estado,
            dia = dia,
            categorias = categorias,
            acciones = acciones,
        )
        if (ventana == null) return@Column
        val anchoTotal = ANCHO_HORA_GUIA * marcas.size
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
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = rememberLazyListState(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(filas, key = { it.canal.canalId }) { fila ->
                FilaCuadricula(
                    fila = fila,
                    filaActual = estado.canales.firstOrNull { it.canal.canalId == fila.canal.canalId },
                    ventana = ventana,
                    ahora = ahora,
                    anchoTotal = anchoTotal,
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
    categorias: List<String>,
    acciones: CuadriculaAcciones,
) {
    val colores = CoperNicoTema.colores
    val etiquetaAnterior = stringResource(R.string.guia_dia_anterior)
    val etiquetaSiguiente = stringResource(R.string.guia_dia_siguiente)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = acciones.onDiaAnterior,
                modifier =
                    Modifier
                        .heightIn(min = 48.dp)
                        .testTag(TAG_DIA_ANTERIOR_GUIA)
                        .semantics { contentDescription = etiquetaAnterior },
            ) { Text("‹") }
            Text(
                text = dia?.let(::fechaDiaLocal).orEmpty(),
                style = MaterialTheme.typography.titleSmall,
                color = colores.texto,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = acciones.onDiaSiguiente,
                modifier =
                    Modifier
                        .heightIn(min = 48.dp)
                        .testTag(TAG_DIA_SIGUIENTE_GUIA)
                        .semantics { contentDescription = etiquetaSiguiente },
            ) { Text("›") }
            Button(
                onClick = acciones.onIrAhora,
                modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_IR_A_AHORA_GUIA),
            ) { Text(stringResource(R.string.guia_ir_a_ahora)) }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = estado.categoriaFiltro == null,
                onClick = { acciones.onSeleccionarCategoria(null) },
                label = { Text(stringResource(R.string.guia_filtro_todas)) },
                modifier = Modifier.testTag(TAG_FILTRO_TODAS_GUIA),
            )
            categorias.forEach { categoria ->
                FilterChip(
                    selected = estado.categoriaFiltro == categoria,
                    onClick = { acciones.onSeleccionarCategoria(categoria) },
                    label = { Text(categoria) },
                    modifier = Modifier.testTag(tagFiltroCategoriaGuia(categoria)),
                )
            }
            FilterChip(
                selected = estado.soloFavoritos,
                onClick = acciones.onAlternarSoloFavoritos,
                label = { Text(stringResource(R.string.guia_filtro_favoritos)) },
                modifier = Modifier.testTag(TAG_FILTRO_FAVORITOS_GUIA),
            )
        }
    }
}

@Composable
private fun CabeceraHoras(
    marcas: List<Instant>,
    anchoTotal: Dp,
    desplazamiento: ScrollState,
) {
    val colores = CoperNicoTema.colores
    Row(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.width(ANCHO_CANAL_GUIA))
        Row(modifier = Modifier.weight(1f).horizontalScroll(desplazamiento)) {
            Row(modifier = Modifier.width(anchoTotal)) {
                marcas.forEach { marca ->
                    Text(
                        text = horaLocal(marca),
                        style = MaterialTheme.typography.labelSmall,
                        color = colores.textoSecundario,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(ANCHO_HORA_GUIA).padding(start = 4.dp),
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
    filaActual: CanalGuiaFila?,
    ventana: VentanaDia,
    ahora: Instant,
    anchoTotal: Dp,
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
        remember(fila.programas, ventana) {
            fila.programas.mapNotNull { programa ->
                ventana.bloqueDe(programa.inicio, programa.fin)?.let { bloque -> programa to bloque }
            }
        }
    val fraccionAhora = ventana.fraccionAhora(ahora)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = ALTO_FILA_GUIA)
                .panelCoperNico(RoundedCornerShape(14.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier =
                Modifier
                    .width(ANCHO_CANAL_GUIA)
                    .heightIn(min = ALTO_FILA_GUIA)
                    .clickable(onClick = onAbrirCanal)
                    .testTag(tagCanalGuia(fila.canal.canalId))
                    .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LogoGuia(nombre = nombre, logo = logo, tamano = 32.dp)
                Text(
                    text = nombre,
                    style = MaterialTheme.typography.titleSmall,
                    color = colores.texto,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text =
                    stringResource(
                        R.string.guia_ahora,
                        filaActual?.actual?.titulo ?: stringResource(R.string.guia_sin_programa),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = colores.textoSecundario,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    stringResource(
                        R.string.guia_siguiente,
                        filaActual?.siguiente?.titulo ?: stringResource(R.string.guia_sin_programa),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = colores.textoSecundario,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .height(ALTO_FILA_GUIA)
                    .background(colores.superficie)
                    .horizontalScroll(desplazamiento),
        ) {
            Box(modifier = Modifier.width(anchoTotal).height(ALTO_FILA_GUIA)) {
                if (bloques.isEmpty()) {
                    Text(
                        text = stringResource(R.string.guia_sin_informacion),
                        style = MaterialTheme.typography.bodySmall,
                        color = colores.textoSecundario,
                        modifier =
                            Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 12.dp)
                                .testTag(tagSinInformacionGuia(fila.canal.canalId)),
                    )
                }
                bloques.forEach { (programa, bloque) ->
                    BloqueProgramaCuadricula(
                        programa = programa,
                        bloque = bloque,
                        anchoTotal = anchoTotal,
                        esActual = !programa.inicio.isAfter(ahora) && ahora.isBefore(programa.fin),
                        onAbrir = { onAbrirDetalle(programa) },
                    )
                }
                if (fraccionAhora != null) {
                    Box(
                        modifier =
                            Modifier
                                .offset(x = anchoTotal * fraccionAhora)
                                .width(2.dp)
                                .height(ALTO_FILA_GUIA)
                                .background(colores.rojo)
                                .testTag(tagLineaAhoraGuia(fila.canal.canalId)),
                    )
                }
            }
        }
    }
}

@Composable
private fun BloqueProgramaCuadricula(
    programa: ProgramaGuia,
    bloque: BloquePrograma,
    anchoTotal: Dp,
    esActual: Boolean,
    onAbrir: () -> Unit,
) {
    val colores = CoperNicoTema.colores
    val ancho =
        (anchoTotal * (bloque.finFraccion - bloque.inicioFraccion))
            .coerceAtLeast(ANCHO_MINIMO_BLOQUE_GUIA)
    Box(
        modifier =
            Modifier
                .offset(x = anchoTotal * bloque.inicioFraccion)
                .width(ancho)
                .height(ALTO_FILA_GUIA)
                .padding(3.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (esActual) colores.azul.copy(alpha = 0.28f) else colores.panel)
                .clickable(onClick = onAbrir)
                .testTag(tagProgramaGuia(programa.id))
                .padding(6.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = programa.titulo,
                style = MaterialTheme.typography.bodySmall,
                color = colores.texto,
                fontWeight = if (esActual) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = horaLocal(programa.inicio),
                style = MaterialTheme.typography.labelSmall,
                color = colores.textoSecundario,
                maxLines = 1,
            )
        }
    }
}

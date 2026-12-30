package com.copernicotv.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.copernicotv.app.R
import com.copernicotv.app.data.CanalBusqueda
import com.copernicotv.app.data.CriteriosBusqueda
import com.copernicotv.app.data.HistorialResumen
import com.copernicotv.app.data.ListaResumen
import com.copernicotv.app.data.ProgresoVista
import com.copernicotv.core.orden.ModoOrden
import kotlinx.coroutines.delay

/** Etiqueta del botón «⋯» de acciones de una tarjeta (S5). */
const val PREFIJO_TAG_MAS_ACCIONES = "mas-acciones-"

/** Etiqueta de la barra de avance de una tarjeta (S19). */
const val PREFIJO_TAG_PROGRESO = "progreso-"

/** Etiqueta de la marca «Visto» de una tarjeta (S19). */
const val PREFIJO_TAG_VISTO = "visto-"

/** Intervalo de refresco del reloj de las tarjetas (S5). */
private const val INTERVALO_RELOJ_TARJETAS_MS = 30_000L

/** Escala de la tarjeta enfocada (S5). */
private const val ESCALA_FOCO = 1.05f

private const val COLUMNAS_MOVIL_COMPACTO = 2
private const val COLUMNAS_MOVIL_ANCHO = 3
private const val COLUMNAS_TV_BASE = 4
private const val COLUMNAS_TV_ANCHO = 6

/** Columnas adaptativas de la cuadrícula de tarjetas: 2–3 en móvil, 4–6 en TV. */
internal fun columnasTarjetas(
    esTv: Boolean,
    anchoVentana: WindowWidthSizeClass,
): Int {
    if (esTv) {
        return if (anchoVentana == WindowWidthSizeClass.Expanded) {
            COLUMNAS_TV_ANCHO
        } else {
            COLUMNAS_TV_BASE
        }
    }
    return if (anchoVentana == WindowWidthSizeClass.Compact) {
        COLUMNAS_MOVIL_COMPACTO
    } else {
        COLUMNAS_MOVIL_ANCHO
    }
}

/**
 * Contenido de las pestañas Canales y Favoritos (S4/S5): filtros, acceso
 * rápido de historial y cuadrícula adaptativa de tarjetas.
 *
 * Tocar o pulsar Centro reproduce directo; la pulsación larga, el botón «⋯» o
 * la tecla Menú abren las acciones del Canal.
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
internal fun InicioCanales(
    pestana: PestanaInicio,
    estado: CatalogoUiState,
    anchoVentana: WindowWidthSizeClass,
    criterios: CriteriosBusqueda,
    opciones: OpcionesCatalogo,
    listaActiva: ListaResumen?,
    recientes: List<HistorialResumen>,
    resultados: LazyPagingItems<CanalBusqueda>,
    esTv: Boolean,
    progresos: Map<Long, ProgresoVista> = emptyMap(),
    logoSolicitado: suspend (Long) -> ByteArray?,
    canalEnFoco: Long?,
    estadoCuadricula: LazyGridState,
    acciones: CatalogoAcciones,
    onDialogo: (DialogoCatalogo) -> Unit,
    onReproducir: (CanalBusqueda) -> Unit,
    onAcciones: (CanalBusqueda) -> Unit,
) {
    var ahoraMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(INTERVALO_RELOJ_TARJETAS_MS)
            ahoraMs = System.currentTimeMillis()
        }
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (listaActiva == null) {
            SinListas(onAgregar = { onDialogo(DialogoCatalogo.NuevaLista) })
        } else {
            ControlesInicio(
                pestana = pestana,
                estado = estado,
                criterios = criterios,
                opciones = opciones,
                recientes = recientes,
                acciones = acciones,
                onAcciones = onAcciones,
            )
            ResultadosTarjetas(
                modo = criterios.modo,
                resultados = resultados,
                hayFiltros = hayFiltrosActivos(criterios),
                columnas = columnasTarjetas(esTv, anchoVentana),
                esTv = esTv,
                progresos = progresos,
                logoSolicitado = logoSolicitado,
                ahoraMs = ahoraMs,
                canalEnFoco = canalEnFoco,
                estadoCuadricula = estadoCuadricula,
                onReproducir = onReproducir,
                onAcciones = onAcciones,
                onAgregarLista = { onDialogo(DialogoCatalogo.NuevaLista) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SinListas(onAgregar: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.inicio_sin_listas),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.testTag(TAG_CATALOGO_VACIO),
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onAgregar,
            modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_NUEVA_LISTA),
        ) {
            Text(stringResource(R.string.inicio_agregar_lista))
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun ControlesInicio(
    pestana: PestanaInicio,
    estado: CatalogoUiState,
    criterios: CriteriosBusqueda,
    opciones: OpcionesCatalogo,
    recientes: List<HistorialResumen>,
    acciones: CatalogoAcciones,
    onAcciones: (CanalBusqueda) -> Unit,
) {
    val enFavoritos = pestana == PestanaInicio.FAVORITOS
    FiltrosYOrden(
        criterios = criterios,
        grupos = opciones.grupos,
        paises = opciones.paises,
        onGrupo = acciones.onGrupo,
        onPais = acciones.onPais,
        onFavoritos = acciones.onFavoritos,
        onMostrarOcultos = acciones.onMostrarOcultos,
        onModo = acciones.onModo,
        onDireccion = acciones.onDireccion,
        mostrarFavoritos = !enFavoritos,
    )
    estado.mensajeAccion?.let { codigo ->
        Text(
            text = stringResource(R.string.catalogo_accion_error, codigo),
            style = MaterialTheme.typography.bodyMedium,
            color = CoperNicoTema.colores.rojo,
            modifier = Modifier.testTag(TAG_ERROR_ACCION),
        )
    }
    // S12: mientras se escribe una búsqueda, la cuadrícula queda despejada
    // para ver los resultados con el teclado abierto.
    if (pestana == PestanaInicio.CANALES && criterios.texto.isEmpty()) {
        AccesoRapido(
            recientes = recientes,
            onCanal = { reciente -> onAcciones(reciente.aCanalBusqueda()) },
        )
    }
}

@Suppress("LongParameterList", "LongMethod")
@Composable
private fun ResultadosTarjetas(
    modo: ModoOrden,
    resultados: LazyPagingItems<CanalBusqueda>,
    hayFiltros: Boolean,
    columnas: Int,
    esTv: Boolean,
    progresos: Map<Long, ProgresoVista>,
    logoSolicitado: suspend (Long) -> ByteArray?,
    ahoraMs: Long,
    canalEnFoco: Long?,
    estadoCuadricula: LazyGridState,
    onReproducir: (CanalBusqueda) -> Unit,
    onAcciones: (CanalBusqueda) -> Unit,
    onAgregarLista: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val refresco = resultados.loadState.refresh
    when {
        refresco is LoadState.Loading && resultados.itemCount == 0 -> {
            LinearProgressIndicator(
                modifier = modifier.fillMaxWidth().testTag(TAG_CARGANDO),
            )
        }
        refresco is LoadState.Error && resultados.itemCount == 0 -> {
            Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.catalogo_error_carga),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag(TAG_ERROR_CARGA),
                )
                TextButton(
                    onClick = { resultados.retry() },
                    modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_REINTENTAR),
                ) {
                    Text(stringResource(R.string.catalogo_reintentar))
                }
            }
        }
        resultados.itemCount == 0 -> {
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text =
                        stringResource(
                            if (hayFiltros) R.string.catalogo_sin_resultados else R.string.catalogo_vacio,
                        ),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier =
                        Modifier.testTag(
                            if (hayFiltros) TAG_SIN_RESULTADOS else TAG_CATALOGO_VACIO,
                        ),
                )
                if (!hayFiltros) {
                    Button(
                        onClick = onAgregarLista,
                        modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_NUEVA_LISTA),
                    ) {
                        Text(stringResource(R.string.inicio_agregar_lista))
                    }
                }
            }
        }
        else -> {
            CuadriculaTarjetas(
                modo = modo,
                resultados = resultados,
                columnas = columnas,
                esTv = esTv,
                progresos = progresos,
                logoSolicitado = logoSolicitado,
                ahoraMs = ahoraMs,
                canalEnFoco = canalEnFoco,
                estadoCuadricula = estadoCuadricula,
                onReproducir = onReproducir,
                onAcciones = onAcciones,
                modifier = modifier,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun CuadriculaTarjetas(
    modo: ModoOrden,
    resultados: LazyPagingItems<CanalBusqueda>,
    columnas: Int,
    esTv: Boolean,
    progresos: Map<Long, ProgresoVista>,
    logoSolicitado: suspend (Long) -> ByteArray?,
    ahoraMs: Long,
    canalEnFoco: Long?,
    estadoCuadricula: LazyGridState,
    onReproducir: (CanalBusqueda) -> Unit,
    onAcciones: (CanalBusqueda) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columnas),
        state = estadoCuadricula,
        modifier = modifier.fillMaxWidth().testTag(TAG_RESULTADOS),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // La instantánea se lee dentro del bloque perezoso: la cuadrícula se
        // rearma cuando Paging cambia la lista (búsqueda, filtros, invalidación).
        // Antes se calculaba `itemCount` afuera y se leía `peek(indice)` adentro;
        // al encogerse la lista con la búsqueda quedaba un índice viejo y la app
        // se cerraba con IndexOutOfBoundsException.
        val filas = filasCuadricula(modo, resultados.itemSnapshotList.items)
        for (fila in filas) {
            if (fila.mostrarCabecera) {
                item(key = "grupo-${fila.indice}", span = { GridItemSpan(maxLineSpan) }) {
                    CabeceraGrupoTarjeta(fila.canal.grupoNombre)
                }
            }
            item(key = fila.canal.id) {
                // `get` avisa a Paging que la posición está visible para cargar
                // páginas siguientes; si la lista cambió, se usa la instantánea.
                val actual =
                    if (fila.indice < resultados.itemCount) {
                        resultados[fila.indice] ?: fila.canal
                    } else {
                        fila.canal
                    }
                // S16: películas y series se muestran como póster; los canales
                // en vivo conservan la tarjeta compacta.
                if (esGrupoPoster(actual.grupoNombre)) {
                    TarjetaCanalPoster(
                        canal = actual,
                        indice = fila.indice,
                        logoSolicitado = logoSolicitado,
                        focoSolicitado = canalEnFoco == actual.id,
                        progreso = progresos[actual.id],
                        onReproducir = { onReproducir(actual) },
                        onAcciones = { onAcciones(actual) },
                    )
                } else {
                    TarjetaCanal(
                        canal = actual,
                        indice = fila.indice,
                        esTv = esTv,
                        logoSolicitado = logoSolicitado,
                        ahoraMs = ahoraMs,
                        focoSolicitado = canalEnFoco == actual.id,
                        progreso = progresos[actual.id],
                        onReproducir = { onReproducir(actual) },
                        onAcciones = { onAcciones(actual) },
                    )
                }
            }
        }
        if (resultados.loadState.append is LoadState.Loading) {
            item(key = "cargando-mas", span = { GridItemSpan(maxLineSpan) }) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** Fila de la cuadrícula de tarjetas con su cabecera de grupo opcional (S5). */
internal data class FilaCuadricula(
    val canal: CanalBusqueda,
    val indice: Int,
    val mostrarCabecera: Boolean,
)

/**
 * Arma las filas de la cuadrícula desde una instantánea plana de Paging.
 *
 * Solo recorre posiciones existentes de la lista recibida, sin retener índices
 * de una instantánea anterior: la lista puede encogerse en cualquier
 * actualización mientras la cuadrícula se mide.
 */
internal fun filasCuadricula(
    modo: ModoOrden,
    canales: List<CanalBusqueda>,
): List<FilaCuadricula> =
    canales.mapIndexed { indice, canal ->
        FilaCuadricula(
            canal = canal,
            indice = indice,
            mostrarCabecera = correspondeCabecera(modo, indice, canal, canales.getOrNull(indice - 1)),
        )
    }

private fun correspondeCabecera(
    modo: ModoOrden,
    indice: Int,
    canal: CanalBusqueda,
    anterior: CanalBusqueda?,
): Boolean =
    modo == ModoOrden.GRUPO &&
        (indice == 0 || anterior?.grupoNombre != canal.grupoNombre)

@Composable
private fun CabeceraGrupoTarjeta(grupoNombre: String?) {
    val texto = grupoNombre ?: stringResource(R.string.catalogo_sin_grupo)
    Text(
        text = texto,
        style = MaterialTheme.typography.titleSmall,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .testTag(PREFIJO_TAG_SECCION_GRUPO + (grupoNombre ?: "sin-grupo")),
    )
}

/** Tarjeta de Canal (S5): logo, nombre, programa actual y progreso rojo. */
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
@Composable
internal fun TarjetaCanal(
    canal: CanalBusqueda,
    indice: Int,
    esTv: Boolean,
    logoSolicitado: suspend (Long) -> ByteArray?,
    ahoraMs: Long,
    focoSolicitado: Boolean,
    onReproducir: () -> Unit,
    onAcciones: () -> Unit,
    progreso: ProgresoVista? = null,
) {
    val colores = CoperNicoTema.colores
    val forma = RoundedCornerShape(14.dp)
    val alturaMinima = if (esTv) 148.dp else 132.dp
    var enfocado by remember { mutableStateOf(false) }
    val foco = remember { FocusRequester() }
    var restaurado by remember(canal.id) { mutableStateOf(false) }
    LaunchedEffect(canal.id, focoSolicitado) {
        if (focoSolicitado && !restaurado) {
            restaurado = true
            runCatching { foco.requestFocus() }
        }
    }
    val nombre = canal.nombre ?: stringResource(R.string.catalogo_sin_nombre)
    val logo by produceState<ByteArray?>(initialValue = null, canal.id) {
        value = logoSolicitado(canal.id)
    }
    val descripcionAcciones = stringResource(R.string.inicio_acciones_canal, nombre)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = alturaMinima)
                .graphicsLayer {
                    scaleX = if (enfocado) ESCALA_FOCO else 1f
                    scaleY = if (enfocado) ESCALA_FOCO else 1f
                    shape = forma
                    clip = true
                    shadowElevation = if (enfocado) 12.dp.toPx() else 0f
                }
                .background(colores.superficie)
                .border(
                    width = if (enfocado) 2.dp else 1.dp,
                    color = if (enfocado) colores.azul else colores.borde,
                    shape = forma,
                ),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = alturaMinima)
                    .focusRequester(foco)
                    .onFocusChanged { enfocado = it.isFocused }
                    .onKeyEvent { evento ->
                        when {
                            evento.type != KeyEventType.KeyUp -> false
                            evento.key == Key.Menu -> {
                                onAcciones()
                                true
                            }
                            evento.key == Key.DirectionCenter || evento.key == Key.Enter -> {
                                onReproducir()
                                true
                            }
                            else -> false
                        }
                    }
                    .focusable()
                    .pointerInput(canal.id) {
                        detectTapGestures(
                            onTap = { onReproducir() },
                            onLongPress = { onAcciones() },
                        )
                    }
                    .padding(start = 10.dp, top = 10.dp, end = 52.dp, bottom = 10.dp)
                    .testTag(PREFIJO_TAG_CANAL + indice)
                    .semantics(mergeDescendants = true) {
                        contentDescription = descripcionTarjeta(nombre, canal.esFavorito, progreso)
                        onClick(label = null) {
                            onReproducir()
                            true
                        }
                    },
            verticalArrangement =
                if (canal.programaActual == null) {
                    Arrangement.Center
                } else {
                    Arrangement.spacedBy(6.dp)
                },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LogoCanal(nombre = nombre, logo = logo, esTv = esTv)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = nombre,
                        style = MaterialTheme.typography.titleSmall,
                        color = colores.texto,
                        fontWeight = FontWeight.SemiBold,
                    )
                    // S16: sin guía no se inventa «Sin información»; el hueco
                    // simplemente no muestra subtítulo.
                    canal.programaActual?.let { programa ->
                        Text(
                            text = programa.titulo,
                            style = MaterialTheme.typography.bodySmall,
                            color = colores.textoSecundario,
                        )
                    }
                }
            }
            canal.programaActual?.let { programa ->
                LinearProgressIndicator(
                    progress = {
                        progresoPrograma(
                            programa.inicio.toEpochMilli(),
                            programa.fin.toEpochMilli(),
                            ahoraMs,
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = colores.rojo,
                    trackColor = colores.superficieVariante,
                )
            }
            MarcaProgreso(progreso = progreso, indice = indice)
        }
        IconButton(
            onClick = onAcciones,
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .heightIn(min = 48.dp)
                    .widthIn(min = 48.dp)
                    .testTag(PREFIJO_TAG_MAS_ACCIONES + indice),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mas_acciones),
                contentDescription = descripcionAcciones,
                tint = colores.textoSecundario,
            )
        }
    }
}

/**
 * Tarjeta tipo póster de películas y series (S16): imagen grande con forma
 * 2:3 y el título debajo. Comparte foco, etiquetas y acciones con la tarjeta
 * compacta para no abrir una segunda ruta de interacción.
 */
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
@Composable
internal fun TarjetaCanalPoster(
    canal: CanalBusqueda,
    indice: Int,
    logoSolicitado: suspend (Long) -> ByteArray?,
    focoSolicitado: Boolean,
    onReproducir: () -> Unit,
    onAcciones: () -> Unit,
    progreso: ProgresoVista? = null,
) {
    val colores = CoperNicoTema.colores
    val forma = RoundedCornerShape(14.dp)
    var enfocado by remember { mutableStateOf(false) }
    val foco = remember { FocusRequester() }
    var restaurado by remember(canal.id) { mutableStateOf(false) }
    LaunchedEffect(canal.id, focoSolicitado) {
        if (focoSolicitado && !restaurado) {
            restaurado = true
            runCatching { foco.requestFocus() }
        }
    }
    val nombre = canal.nombre ?: stringResource(R.string.catalogo_sin_nombre)
    val logo by produceState<ByteArray?>(initialValue = null, canal.id) {
        value = logoSolicitado(canal.id)
    }
    val descripcionAcciones = stringResource(R.string.inicio_acciones_canal, nombre)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = if (enfocado) ESCALA_FOCO else 1f
                    scaleY = if (enfocado) ESCALA_FOCO else 1f
                    shape = forma
                    clip = true
                    shadowElevation = if (enfocado) 12.dp.toPx() else 0f
                }
                .background(colores.superficie)
                .border(
                    width = if (enfocado) 2.dp else 1.dp,
                    color = if (enfocado) colores.azul else colores.borde,
                    shape = forma,
                ),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .focusRequester(foco)
                    .onFocusChanged { enfocado = it.isFocused }
                    .onKeyEvent { evento ->
                        when {
                            evento.type != KeyEventType.KeyUp -> false
                            evento.key == Key.Menu -> {
                                onAcciones()
                                true
                            }
                            evento.key == Key.DirectionCenter || evento.key == Key.Enter -> {
                                onReproducir()
                                true
                            }
                            else -> false
                        }
                    }
                    .focusable()
                    .pointerInput(canal.id) {
                        detectTapGestures(
                            onTap = { onReproducir() },
                            onLongPress = { onAcciones() },
                        )
                    }
                    .testTag(PREFIJO_TAG_CANAL + indice)
                    .semantics(mergeDescendants = true) {
                        contentDescription = descripcionTarjeta(nombre, canal.esFavorito, progreso)
                        onClick(label = null) {
                            onReproducir()
                            true
                        }
                    },
        ) {
            LogoCanalPoster(nombre = nombre, logo = logo)
            Text(
                text = nombre,
                style = MaterialTheme.typography.titleSmall,
                color = colores.texto,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            )
            MarcaProgreso(
                progreso = progreso,
                indice = indice,
                modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 8.dp),
            )
        }
        IconButton(
            onClick = onAcciones,
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .heightIn(min = 48.dp)
                    .widthIn(min = 48.dp)
                    .background(colores.superficie.copy(alpha = 0.75f), CircleShape)
                    .testTag(PREFIJO_TAG_MAS_ACCIONES + indice),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mas_acciones),
                contentDescription = descripcionAcciones,
                tint = colores.textoSecundario,
            )
        }
    }
}

/** Semántica de la tarjeta: nombre, favorito y visto (S19). */
private fun descripcionTarjeta(
    nombre: String,
    esFavorito: Boolean,
    progreso: ProgresoVista?,
): String =
    when {
        progreso?.visto == true && esFavorito -> "$nombre, favorito, visto"
        progreso?.visto == true -> "$nombre, visto"
        esFavorito -> "$nombre, favorito"
        else -> nombre
    }

/**
 * Progreso de reproducción en la tarjeta (S19): barra roja si quedó a medias
 * y marca «Visto» cuando alcanzó el 90 %.
 */
@Composable
private fun MarcaProgreso(
    progreso: ProgresoVista?,
    indice: Int,
    modifier: Modifier = Modifier,
) {
    if (progreso == null) return
    val colores = CoperNicoTema.colores
    if (progreso.visto) {
        Text(
            text = stringResource(R.string.catalogo_visto),
            style = MaterialTheme.typography.labelSmall,
            color = colores.azul,
            fontWeight = FontWeight.SemiBold,
            modifier = modifier.testTag(PREFIJO_TAG_VISTO + indice),
        )
    } else if (progreso.esParcial) {
        LinearProgressIndicator(
            progress = { progreso.fraccion },
            modifier =
                modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .testTag(PREFIJO_TAG_PROGRESO + indice),
            color = colores.rojo,
            trackColor = colores.superficieVariante,
        )
    }
}

@Composable
private fun LogoCanalPoster(
    nombre: String,
    logo: ByteArray?,
) {
    val colores = CoperNicoTema.colores
    val bitmap = remember(logo) { logo?.let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size) } }
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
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
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = inicialesCanal(nombre),
                style = MaterialTheme.typography.headlineMedium,
                color = colores.texto,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun LogoCanal(
    nombre: String,
    logo: ByteArray?,
    esTv: Boolean,
) {
    val colores = CoperNicoTema.colores
    val tamano = if (esTv) 56.dp else 48.dp
    val forma = RoundedCornerShape(10.dp)
    val bitmap = remember(logo) { logo?.let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size) } }
    Box(
        modifier =
            Modifier
                .size(tamano)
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
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

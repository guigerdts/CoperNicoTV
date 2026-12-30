package com.copernicotv.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.copernicotv.app.R
import com.copernicotv.app.data.CapituloSiguiente
import com.copernicotv.app.player.DiagnosticoReproductor
import com.copernicotv.app.player.EstadoPistas
import com.copernicotv.app.player.EstadoReproductor
import com.copernicotv.app.player.EstadoSesion
import com.copernicotv.app.player.ModoAspecto
import com.copernicotv.app.player.SALTO_BUSQUEDA_MS
import com.copernicotv.app.player.TIEMPO_AUTO_OCULTAR_MS
import com.copernicotv.app.player.debeOcultarse
import com.copernicotv.app.player.formatearTiempo
import com.copernicotv.app.player.nombreEstadoMotor
import com.copernicotv.core.player.EstadoImagen
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** S19: diálogo de reanudación y sus acciones. */
const val TAG_REPRODUCTOR_REANUDAR = "reproductor-reanudar"
const val TAG_REPRODUCTOR_REANUDAR_CONTINUAR = "reproductor-reanudar-continuar"
const val TAG_REPRODUCTOR_REANUDAR_INICIO = "reproductor-reanudar-inicio"

/** S19: banner del siguiente capítulo y sus acciones. */
const val TAG_REPRODUCTOR_SIGUIENTE_CAPITULO = "reproductor-siguiente-capitulo"
const val TAG_REPRODUCTOR_SIGUIENTE_CAPITULO_VER = "reproductor-siguiente-capitulo-ver"
const val TAG_REPRODUCTOR_SIGUIENTE_CAPITULO_NO = "reproductor-siguiente-capitulo-no"

/** S19: contador de capítulos vistos en la barra superior. */
const val TAG_REPRODUCTOR_CAPITULOS_VISTOS = "reproductor-capitulos-vistos"

/** Etiqueta de la superficie de reproducción (E6-T1). */
const val TAG_REPRODUCTOR = "reproductor"

/** Etiqueta del estado observable del motor, con posición en milisegundos. */
const val TAG_REPRODUCTOR_ESTADO = "reproductor-estado"

/** Etiqueta de la fase legible por una persona (E6-T2). */
const val TAG_REPRODUCTOR_FASE = "reproductor-fase"

/** Etiqueta del error de reproducción. */
const val TAG_REPRODUCTOR_ERROR = "reproductor-error"

/** Etiqueta del botón que reintenta tras un error definitivo. */
const val TAG_REPRODUCTOR_REINTENTAR = "reproductor-reintentar"

/** Etiqueta del control de vuelta al catálogo. */
const val TAG_REPRODUCTOR_VOLVER = "reproductor-volver"

/** Etiqueta de la barra de controles; desaparece con el auto-ocultado. */
const val TAG_REPRODUCTOR_CONTROLES = "reproductor-controles"

/** Etiqueta del control play/pausa. */
const val TAG_REPRODUCTOR_ALTERNAR = "reproductor-alternar"

/** Etiqueta de la barra de progreso. */
const val TAG_REPRODUCTOR_PROGRESO = "reproductor-progreso"

/** Etiqueta del tiempo transcurrido. */
const val TAG_REPRODUCTOR_TRANSCURRIDO = "reproductor-transcurrido"

/** Etiqueta de la duración del contenido. */
const val TAG_REPRODUCTOR_DURACION = "reproductor-duracion"

/** Etiqueta del salto de búsqueda hacia atrás. */
const val TAG_REPRODUCTOR_RETROCEDER = "reproductor-retroceder"

/** Etiqueta del salto de búsqueda hacia adelante. */
const val TAG_REPRODUCTOR_AVANZAR = "reproductor-avanzar"

/** Etiqueta del control de zapeo al Canal anterior (E6-T6). */
const val TAG_REPRODUCTOR_ANTERIOR = "reproductor-anterior"

/** Etiqueta del control de zapeo al Canal siguiente (E6-T6). */
const val TAG_REPRODUCTOR_SIGUIENTE = "reproductor-siguiente"

/** Etiqueta del control de bajar volumen (E6-T6). */
const val TAG_REPRODUCTOR_VOLUMEN_BAJAR = "reproductor-volumen-bajar"

/** Etiqueta del control de subir volumen (E6-T6). */
const val TAG_REPRODUCTOR_VOLUMEN_SUBIR = "reproductor-volumen-subir"

/** Etiqueta del valor de volumen visible (E6-T6). */
const val TAG_REPRODUCTOR_VOLUMEN_VALOR = "reproductor-volumen-valor"

/** Etiqueta del selector de ajuste de pantalla. */
const val TAG_REPRODUCTOR_ASPECTO = "reproductor-aspecto"

/**
 * Etiqueta del control de la preferencia global de controles secundarios
 * fijos (S17b). No forma parte del conjunto que oculta o muestra.
 */
const val TAG_REPRODUCTOR_SECUNDARIOS = "reproductor-secundarios"

/** Etiqueta del indicador de búfer. */
const val TAG_REPRODUCTOR_BUFFER = "reproductor-buffer"

/** Etiqueta del indicador de volumen/brillo mientras se desliza (S18). */
const val TAG_REPRODUCTOR_GESTO_INDICADOR = "reproductor-gesto-indicador"

/** Etiqueta del velo de brillo que cubre el video dentro del reproductor (S18). */
const val TAG_REPRODUCTOR_BRILLO = "reproductor-brillo"

/** Etiqueta del aviso de reintento durante la recuperación (E6-T4). */
const val TAG_REPRODUCTOR_REINTENTO = "reproductor-reintento"

/** Etiqueta del aviso «Reproducción recuperada» (E7-T10, S4). */
const val TAG_REPRODUCTOR_RECUPERADA = "reproductor-recuperada"

/** Avisos de la escalera de imagen (E7-T10, S5/F7). */
const val TAG_REPRODUCTOR_IMAGEN = "reproductor-imagen"
const val TAG_REPRODUCTOR_IMAGEN_RECUPERADA = "reproductor-imagen-recuperada"

/** Etiqueta de la línea de intentos agotados en la pantalla de error (E7-T10, S4). */
const val TAG_REPRODUCTOR_INTENTOS = "reproductor-intentos"

/** Etiqueta del botón que abre el diagnóstico técnico (E6-T5). */
const val TAG_REPRODUCTOR_DIAGNOSTICO = "reproductor-diagnostico"

/** Etiqueta del botón que alterna el Favorito del Canal (S7). */
const val TAG_REPRODUCTOR_FAVORITO = "reproductor-favorito"

/** Etiqueta del panel de diagnóstico abierto. */
const val TAG_REPRODUCTOR_PANEL_DIAGNOSTICO = "reproductor-panel-diagnostico"

/** Etiqueta del texto técnico visible y copiable. */
const val TAG_REPRODUCTOR_DIAGNOSTICO_TEXTO = "reproductor-diagnostico-texto"

/** Etiqueta del botón que copia el diagnóstico. */
const val TAG_REPRODUCTOR_COPIAR_DIAGNOSTICO = "reproductor-copiar-diagnostico"

/** Etiqueta del botón que cierra el panel de diagnóstico. */
const val TAG_REPRODUCTOR_CERRAR_DIAGNOSTICO = "reproductor-cerrar-diagnostico"

/** Etiqueta del selector de pista de audio (E6-T3). */
const val TAG_REPRODUCTOR_AUDIO = "reproductor-audio"

/** Etiqueta del selector de subtítulos (E6-T3). */
const val TAG_REPRODUCTOR_SUBTITULOS = "reproductor-subtitulos"

/** Etiqueta del panel de pistas abierto. */
const val TAG_REPRODUCTOR_PANEL_PISTAS = "reproductor-panel-pistas"

/** Etiqueta del aviso de preferencia de pista no disponible. */
const val TAG_REPRODUCTOR_AVISO_PISTAS = "reproductor-aviso-pistas"

/** Etiqueta de la línea «Preferida: …» dentro del panel de pistas. */
const val TAG_REPRODUCTOR_PREFERENCIA_GUARDADA = "reproductor-preferencia-guardada"

/** Etiqueta de la opción de audio automático. */
const val TAG_REPRODUCTOR_AUDIO_AUTO = "reproductor-audio-auto"

/** Etiqueta de la opción de subtítulos automáticos. */
const val TAG_REPRODUCTOR_SUBTITULOS_AUTO = "reproductor-subtitulos-auto"

/** Etiqueta de la opción de subtítulos desactivados. */
const val TAG_REPRODUCTOR_SUBTITULOS_DESACTIVADOS = "reproductor-subtitulos-desactivados"

/** Etiqueta de la opción de audio en la posición [indice] de la lista visible. */
fun tagPistaAudio(indice: Int): String = "$TAG_REPRODUCTOR_AUDIO-$indice"

/** Etiqueta de la opción de subtítulos en la posición [indice] de la lista visible. */
fun tagPistaSubtitulos(indice: Int): String = "$TAG_REPRODUCTOR_SUBTITULOS-$indice"

/**
 * Pantalla de reproducción de un Canal con Media3 (E6-T1, ampliada en E6-T2).
 *
 * La sesión `ExoPlayer` vive en el ViewModel: rotar, cambiar el modo de aspecto
 * o adjuntar de nuevo la superficie no recrean el motor ni reinician la
 * posición. La pantalla solo cablea la superficie, los controles propios
 * (táctiles y D-pad) y el modo inmersivo.
 */
@Composable
fun ReproductorScreen(
    canalId: Long,
    onVolver: () -> Unit,
    viewModel: ReproductorViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val sesionEstado by viewModel.sesionEstado.collectAsStateWithLifecycle()
    val estadoPistas by viewModel.estadoPistas.collectAsStateWithLifecycle()
    val modoAspecto by viewModel.modoAspecto.collectAsStateWithLifecycle()
    val controlesSecundariosVisibles by viewModel.controlesSecundariosVisibles.collectAsStateWithLifecycle()
    val diagnostico by viewModel.diagnostico.collectAsStateWithLifecycle()
    val volumen by viewModel.volumen.collectAsStateWithLifecycle()
    val brillo by viewModel.brillo.collectAsStateWithLifecycle()
    val zapeo by viewModel.zapeo.collectAsStateWithLifecycle()
    val solicitudSuperficie by viewModel.solicitudSuperficie.collectAsStateWithLifecycle()
    val favorito by viewModel.esFavorito.collectAsStateWithLifecycle()
    val reanudacion by viewModel.reanudacion.collectAsStateWithLifecycle()
    val siguienteCapitulo by viewModel.siguienteCapitulo.collectAsStateWithLifecycle()
    val capitulosVistos by viewModel.capitulosVistos.collectAsStateWithLifecycle()
    val salir = {
        viewModel.cerrar()
        onVolver()
    }
    val primarios =
        PrimariosZapeo(
            volumen = volumen,
            brillo = brillo,
            zapeo = zapeo,
            alZapearAnterior = viewModel::zapearAnterior,
            alZapearSiguiente = viewModel::zapearSiguiente,
            alSubirVolumen = viewModel::subirVolumen,
            alBajarVolumen = viewModel::bajarVolumen,
            alFijarVolumen = viewModel::fijarVolumen,
            alFijarBrillo = viewModel::fijarBrillo,
        )
    val navegar =
        NavegacionReproductor(
            alAlternar = viewModel::alternar,
            alDesplazar = viewModel::desplazar,
            alBuscarA = viewModel::buscarA,
            alSalir = salir,
            alAlternarFavorito = viewModel::alternarFavorito,
        )
    LaunchedEffect(canalId) { viewModel.cargar(canalId) }
    BackHandler(onBack = salir)
    // Los controles del reproductor viven sobre video, fuera de `Surface`: el
    // color de contenido por defecto es negro y los iconos desaparecían sobre
    // el velo oscuro. Todo el árbol del reproductor hereda el texto claro.
    CompositionLocalProvider(LocalContentColor provides ColoresVideo.texto) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(ColoresVideo.velo)
                    .testTag(TAG_REPRODUCTOR),
        ) {
            when (val actual = estado) {
                ReproductorUiState.Cargando ->
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.primary,
                    )
                is ReproductorUiState.Error ->
                    ErrorReproduccion(
                        codigo = actual.codigo,
                        diagnostico = diagnostico,
                        onVolver = salir,
                        onReintentar = viewModel::reintentar,
                    )
                is ReproductorUiState.Listo ->
                    SuperficieReproductor(
                        datos = actual,
                        estado = sesionEstado,
                        pistas = estadoPistas,
                        diagnostico = diagnostico,
                        primarios = primarios,
                        favorito = favorito,
                        capitulosVistos = capitulosVistos,
                        motor = viewModel.motor,
                        solicitudSuperficie = solicitudSuperficie,
                        modos =
                            ModosReproductor(
                                modo = modoAspecto,
                                secundariosVisibles = controlesSecundariosVisibles,
                                onCambiarModo = viewModel::alternarModoAspecto,
                                onAlternarSecundarios = {
                                    viewModel.fijarControlesSecundarios(!controlesSecundariosVisibles)
                                },
                            ),
                        navegar = navegar,
                        accionesPistas =
                            AccionesPistas(
                                alSeleccionarAudio = viewModel::seleccionarAudio,
                                alAudioAutomatico = viewModel::usarAudioAutomatico,
                                alSeleccionarSubtitulos = viewModel::seleccionarSubtitulos,
                                alSubtitulosAutomaticos = viewModel::usarSubtitulosAutomaticos,
                                alDesactivarSubtitulos = viewModel::desactivarSubtitulos,
                            ),
                    )
            }
            reanudacion?.let { posicion ->
                DialogoReanudar(
                    posicionMs = posicion,
                    alContinuar = viewModel::continuarDesdeGuardado,
                    alEmpezarDeCero = viewModel::empezarDesdeInicio,
                )
            }
            siguienteCapitulo?.let { siguiente ->
                BannerSiguienteCapitulo(
                    siguiente = siguiente,
                    alVer = viewModel::reproducirSiguienteCapitulo,
                    alDescartar = viewModel::descartarSiguienteCapitulo,
                )
            }
        }
    }
}

/** S19: oferta de reanudar al volver a un contenido que quedó a medias. */
@Composable
private fun DialogoReanudar(
    posicionMs: Long,
    alContinuar: () -> Unit,
    alEmpezarDeCero: () -> Unit,
) {
    val enfoqueContinuar = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { enfoqueContinuar.requestFocus() } }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(ColoresVideo.velo.copy(alpha = 0.72f))
                .testTag(TAG_REPRODUCTOR_REANUDAR),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = ColoresVideo.superficie,
            contentColor = ColoresVideo.texto,
            shape = MaterialTheme.shapes.large,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.reproductor_continuar_titulo),
                    style = MaterialTheme.typography.titleMedium,
                    color = ColoresVideo.texto,
                )
                Button(
                    onClick = alContinuar,
                    modifier =
                        Modifier
                            .focusRequester(enfoqueContinuar)
                            .testTag(TAG_REPRODUCTOR_REANUDAR_CONTINUAR),
                ) {
                    Text(
                        text =
                            stringResource(
                                R.string.reproductor_continuar_desde,
                                formatearTiempo(posicionMs),
                            ),
                    )
                }
                TextButton(
                    onClick = alEmpezarDeCero,
                    modifier = Modifier.testTag(TAG_REPRODUCTOR_REANUDAR_INICIO),
                ) {
                    Text(text = stringResource(R.string.reproductor_desde_inicio))
                }
            }
        }
    }
}

/** S19: banner no bloqueante con el siguiente capítulo al alcanzar el 90 %. */
@Composable
private fun BannerSiguienteCapitulo(
    siguiente: CapituloSiguiente,
    alVer: () -> Unit,
    alDescartar: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Surface(
            color = ColoresVideo.superficie,
            contentColor = ColoresVideo.texto,
            shape = MaterialTheme.shapes.medium,
            modifier =
                Modifier
                    .padding(bottom = 96.dp, start = 16.dp, end = 16.dp)
                    .testTag(TAG_REPRODUCTOR_SIGUIENTE_CAPITULO),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.reproductor_siguiente_capitulo_oferta, siguiente.nombre),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ColoresVideo.texto,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Button(
                    onClick = alVer,
                    modifier = Modifier.testTag(TAG_REPRODUCTOR_SIGUIENTE_CAPITULO_VER),
                ) {
                    Text(text = stringResource(R.string.reproductor_siguiente_capitulo_ver))
                }
                TextButton(
                    onClick = alDescartar,
                    modifier = Modifier.testTag(TAG_REPRODUCTOR_SIGUIENTE_CAPITULO_NO),
                ) {
                    Text(text = stringResource(R.string.reproductor_siguiente_capitulo_ahora_no))
                }
            }
        }
    }
}

@Suppress("LongMethod", "LongParameterList")
@Composable
private fun SuperficieReproductor(
    datos: ReproductorUiState.Listo,
    estado: EstadoSesion,
    pistas: EstadoPistas,
    diagnostico: DiagnosticoReproductor,
    primarios: PrimariosZapeo,
    favorito: Boolean,
    capitulosVistos: Int?,
    navegar: NavegacionReproductor,
    motor: ExoPlayer?,
    solicitudSuperficie: Int,
    modos: ModosReproductor,
    accionesPistas: AccionesPistas,
) {
    val vista = LocalView.current
    val fase = estado.estado
    val esTelevision =
        LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK ==
            Configuration.UI_MODE_TYPE_TELEVISION
    var controlesVisibles by rememberSaveable { mutableStateOf(true) }
    var diagnosticoAbierto by rememberSaveable { mutableStateOf(false) }
    var interacciones by remember { mutableLongStateOf(0L) }
    var arrastreMs by remember { mutableStateOf<Long?>(null) }
    var gestoLado by remember { mutableStateOf<LadoGesto?>(null) }
    var gestoValor by remember { mutableFloatStateOf(1f) }
    val primariosActuales = rememberUpdatedState(primarios)
    val enfoqueRaiz = remember { FocusRequester() }
    val enfoqueAlternar = remember { FocusRequester() }
    var diagnosticoPrevio by remember { mutableStateOf(false) }
    val enfoques =
        remember {
            EnfoquesControles(
                alternar = enfoqueAlternar,
                audio = FocusRequester(),
                subtitulos = FocusRequester(),
                primeraOpcion = FocusRequester(),
                diagnostico = FocusRequester(),
            )
        }
    val revelar = {
        interacciones += 1
        controlesVisibles = true
    }
    val panelPistas = recordarPanelPistas(enfoques, revelar)
    BackHandler(enabled = diagnosticoAbierto) { diagnosticoAbierto = false }
    LaunchedEffect(diagnosticoAbierto) {
        if (diagnosticoPrevio && !diagnosticoAbierto) {
            runCatching { enfoques.diagnostico.requestFocus() }
        }
        diagnosticoPrevio = diagnosticoAbierto
    }

    // E7-T1: al abrir la pantalla reproductora, el foco vuelve a un solo nodo
    // determinista. Sin esta petición, el D-pad entra sin foco y se pierde al
    // cambiar de pantalla; se pide solo en la primera composición y no
    // interfiere con la restauración del panel de diagnóstico.
    LaunchedEffect(Unit) {
        runCatching { enfoqueRaiz.requestFocus() }
    }
    val acciones =
        accionesReproductor(
            revelar = revelar,
            modos = modos,
            navegar = navegar,
            onArrastre = { valor -> arrastreMs = valor },
            leerArrastre = { arrastreMs },
            primarios = primarios,
            alAbrirDiagnostico = {
                panelPistas.alCerrar()
                diagnosticoAbierto = true
            },
        )

    // S17b: ocultar los secundarios cierra el panel de pistas y, en TV, deja
    // el foco en play/pausa (el botón enfocado desaparecería con la fila);
    // al volver a mostrarlos el foco vuelve a play/pausa, como decidió el
    // propietario. Se compara con la visibilidad previa para no robar el foco
    // con la carga inicial.
    EfectoVisibilidadSecundarios(
        secundariosVisibles = modos.secundariosVisibles,
        esTelevision = esTelevision,
        alCerrarPanel = { panelPistas.alCerrar() },
        enfoqueAlternar = enfoqueAlternar,
    )
    InmersivoPantallaCompleta(vista)
    EfectosReproductor(
        vista = vista,
        fase = fase,
        controlesVisibles = controlesVisibles,
        interacciones = interacciones,
        panelAbierto = panelPistas.tipo != null || diagnosticoAbierto,
        esTelevision = esTelevision,
        enfoqueRaiz = enfoqueRaiz,
        enfoqueAlternar = enfoqueAlternar,
        alTerminar = revelar,
        alOcultar = {
            panelPistas.alCerrar()
            controlesVisibles = false
        },
    )
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .focusRequester(enfoqueRaiz)
                .onPreviewKeyEvent { evento -> teclaDpad(evento, controlesVisibles, revelar, navegar.alAlternar, navegar.alDesplazar) }
                .toquesReproductor(
                    fase = fase,
                    controlesVisibles = controlesVisibles,
                    alOcultar = {
                        panelPistas.alCerrar()
                        controlesVisibles = false
                    },
                    alRevelar = revelar,
                )
                .pointerInput(Unit) {
                    var ladoActivo: LadoGesto? = null
                    var valorInicial = 0f
                    var deltaAcumulado = 0f
                    var alto = 0f
                    detectVerticalDragGestures(
                        onDragStart = { posicion ->
                            val actuales = primariosActuales.value
                            ladoActivo = ladoGesto(posicion.x, size.width.toFloat())
                            valorInicial =
                                if (ladoActivo == LadoGesto.VOLUMEN) {
                                    actuales.volumen
                                } else {
                                    actuales.brillo
                                }
                            deltaAcumulado = 0f
                            alto = size.height.toFloat()
                            gestoLado = ladoActivo
                            gestoValor = valorInicial
                        },
                        onVerticalDrag = { cambio, deltaY ->
                            cambio.consume()
                            deltaAcumulado += deltaY
                            val nuevo = valorGesto(valorInicial, deltaAcumulado, alto)
                            val lado = ladoActivo ?: return@detectVerticalDragGestures
                            when (lado) {
                                LadoGesto.VOLUMEN -> primariosActuales.value.alFijarVolumen(nuevo)
                                LadoGesto.BRILLO -> primariosActuales.value.alFijarBrillo(nuevo)
                            }
                            gestoValor = nuevo
                        },
                        onDragEnd = {
                            ladoActivo = null
                            gestoLado = null
                        },
                        onDragCancel = {
                            ladoActivo = null
                            gestoLado = null
                        },
                    )
                }
                .focusable(),
    ) {
        SuperficieVideo(motor, modos.modo, solicitudSuperficie)
        if (primarios.brillo < 1f) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = opacidadBrillo(primarios.brillo)))
                        .testTag(TAG_REPRODUCTOR_BRILLO),
            )
        }
        IndicadorCarga(fase)
        AvisoRecuperacion(estado)
        AvisoRecuperada(estado)
        AvisoImagen(estado)
        DiagnosticoEstado(datos, fase, estado.posicionMs)
        if (controlesVisibles) {
            Controles(
                datos = datos,
                estado = estado,
                fase = fase,
                modos = modos,
                arrastreMs = arrastreMs,
                pistas = pistas,
                primarios = primarios,
                favorito = favorito,
                capitulosVistos = capitulosVistos,
                panelPistas = panelPistas,
                enfoques = enfoques,
                acciones = acciones,
                accionesPistas = accionesPistas,
                esTelevision = esTelevision,
            )
        }
        gestoLado?.let { lado -> IndicadorGesto(lado, gestoValor) }
        if (diagnosticoAbierto) {
            PanelDiagnostico(
                diagnostico = diagnostico,
                alCerrar = { diagnosticoAbierto = false },
            )
        }
    }
}

/** Arma las acciones con revelado de controles en cada interacción. */
private fun accionesReproductor(
    revelar: () -> Unit,
    modos: ModosReproductor,
    navegar: NavegacionReproductor,
    onArrastre: (Long?) -> Unit,
    leerArrastre: () -> Long?,
    primarios: PrimariosZapeo,
    alAbrirDiagnostico: () -> Unit,
) = AccionesReproductor(
    alAlternar = {
        revelar()
        navegar.alAlternar()
    },
    alDesplazar = { salto ->
        revelar()
        navegar.alDesplazar(salto)
    },
    alArrastrar = onArrastre,
    alTerminarArrastre = {
        leerArrastre()?.let { valor ->
            navegar.alBuscarA(valor)
            revelar()
        }
        onArrastre(null)
    },
    alCambiarModo = {
        revelar()
        modos.onCambiarModo()
    },
    alAlternarSecundarios = {
        revelar()
        modos.onAlternarSecundarios()
    },
    alZapearAnterior = {
        revelar()
        primarios.alZapearAnterior()
    },
    alZapearSiguiente = {
        revelar()
        primarios.alZapearSiguiente()
    },
    alSubirVolumen = {
        revelar()
        primarios.alSubirVolumen()
    },
    alBajarVolumen = {
        revelar()
        primarios.alBajarVolumen()
    },
    alSalir = {
        revelar()
        navegar.alSalir()
    },
    alAlternarFavorito = {
        revelar()
        navegar.alAlternarFavorito()
    },
    alAbrirDiagnostico = {
        revelar()
        alAbrirDiagnostico()
    },
)

/**
 * Estado y acciones crudas de zapeo y volumen que la pantalla recoge del
 * ViewModel y reparte entre la barra de controles (E6-T6). Las acciones se
 * envuelven con el revelado de controles en [accionesReproductor].
 */
private data class PrimariosZapeo(
    val volumen: Float,
    val brillo: Float,
    val zapeo: ZapeoEstado,
    val alZapearAnterior: () -> Unit,
    val alZapearSiguiente: () -> Unit,
    val alSubirVolumen: () -> Unit,
    val alBajarVolumen: () -> Unit,
    val alFijarVolumen: (Float) -> Unit,
    val alFijarBrillo: (Float) -> Unit,
)

/**
 * Destinos que los controles y el teclado ordenan a la sesión (alternar,
 * desplazar, buscar y salir); se agrupan para atravesar la superficie juntos.
 */
private data class NavegacionReproductor(
    val alAlternar: () -> Unit,
    val alDesplazar: (Long) -> Unit,
    val alBuscarA: (Long) -> Unit,
    val alSalir: () -> Unit,
    val alAlternarFavorito: () -> Unit,
)

/** Acciones que la barra de controles delega en la pantalla. */
internal data class AccionesReproductor(
    val alAlternar: () -> Unit,
    val alDesplazar: (Long) -> Unit,
    val alArrastrar: (Long) -> Unit,
    val alTerminarArrastre: () -> Unit,
    val alCambiarModo: () -> Unit,
    val alAlternarSecundarios: () -> Unit,
    val alZapearAnterior: () -> Unit,
    val alZapearSiguiente: () -> Unit,
    val alSubirVolumen: () -> Unit,
    val alBajarVolumen: () -> Unit,
    val alSalir: () -> Unit,
    val alAlternarFavorito: () -> Unit,
    val alAbrirDiagnostico: () -> Unit,
)

/** Modos de reproducción controlados por preferencias globales (S44b/S17b). */
private data class ModosReproductor(
    val modo: ModoAspecto,
    val secundariosVisibles: Boolean,
    val onCambiarModo: () -> Unit,
    val onAlternarSecundarios: () -> Unit,
)

@Composable
private fun EfectoVisibilidadSecundarios(
    secundariosVisibles: Boolean,
    esTelevision: Boolean,
    alCerrarPanel: () -> Unit,
    enfoqueAlternar: FocusRequester,
) {
    var secundariosPrevios by remember { mutableStateOf(secundariosVisibles) }
    LaunchedEffect(secundariosVisibles) {
        if (!secundariosVisibles) {
            secundariosPrevios = false
            alCerrarPanel()
            if (esTelevision) runCatching { enfoqueAlternar.requestFocus() }
        } else if (!secundariosPrevios) {
            secundariosPrevios = true
            if (esTelevision) runCatching { enfoqueAlternar.requestFocus() }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun BoxScope.Controles(
    datos: ReproductorUiState.Listo,
    estado: EstadoSesion,
    fase: EstadoReproductor,
    modos: ModosReproductor,
    arrastreMs: Long?,
    pistas: EstadoPistas,
    primarios: PrimariosZapeo,
    favorito: Boolean,
    capitulosVistos: Int?,
    panelPistas: EstadoPanelPistas,
    enfoques: EnfoquesControles,
    acciones: AccionesReproductor,
    accionesPistas: AccionesPistas,
    esTelevision: Boolean,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .testTag(TAG_REPRODUCTOR_CONTROLES),
    ) {
        BarraSuperior(
            datos = datos,
            fase = fase,
            favorito = favorito,
            capitulosVistos = capitulosVistos,
            alSalir = acciones.alSalir,
            alAlternarFavorito = acciones.alAlternarFavorito,
            alAbrirDiagnostico = acciones.alAbrirDiagnostico,
            enfoqueDiagnostico = enfoques.diagnostico,
        )
        BarraInferior(
            estado = estado,
            fase = fase,
            modos = modos,
            arrastreMs = arrastreMs,
            pistas = pistas,
            primarios = primarios,
            panelPistas = panelPistas,
            enfoques = enfoques,
            acciones = acciones,
            accionesPistas = accionesPistas,
            esTelevision = esTelevision,
        )
    }
}

@Composable
private fun BoxScope.BarraSuperior(
    datos: ReproductorUiState.Listo,
    fase: EstadoReproductor,
    favorito: Boolean,
    capitulosVistos: Int?,
    alSalir: () -> Unit,
    alAlternarFavorito: () -> Unit,
    alAbrirDiagnostico: () -> Unit,
    enfoqueDiagnostico: FocusRequester,
) {
    Column(
        modifier =
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(ColoresVideo.velo.copy(alpha = 0.72f), Color.Transparent),
                    ),
                )
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BotonControl(
                etiqueta = stringResource(R.string.reproductor_volver),
                tag = TAG_REPRODUCTOR_VOLVER,
                onClick = alSalir,
            ) { IconoControl(R.drawable.ic_reproductor_atras) }
            LogoBarraSuperior(datos.logo)
            DatosBarraSuperior(
                datos = datos,
                fase = fase,
                capitulosVistos = capitulosVistos,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            BotonControl(
                etiqueta =
                    stringResource(
                        if (favorito) {
                            R.string.reproductor_quitar_favorito
                        } else {
                            R.string.reproductor_favorito
                        },
                    ),
                tag = TAG_REPRODUCTOR_FAVORITO,
                onClick = alAlternarFavorito,
            ) {
                IconoControl(
                    recurso =
                        if (favorito) {
                            R.drawable.ic_reproductor_favorito_lleno
                        } else {
                            R.drawable.ic_reproductor_favorito
                        },
                    tint = if (favorito) ColoresVideo.rojo else ColoresVideo.texto,
                )
            }
            BotonControl(
                etiqueta = stringResource(R.string.reproductor_diagnostico),
                tag = TAG_REPRODUCTOR_DIAGNOSTICO,
                onClick = alAbrirDiagnostico,
                modifier = Modifier.focusRequester(enfoqueDiagnostico),
            ) {
                IconoControl(R.drawable.ic_reproductor_diagnostico)
            }
        }
    }
}

@Composable
private fun BoxScope.BarraInferior(
    estado: EstadoSesion,
    fase: EstadoReproductor,
    modos: ModosReproductor,
    arrastreMs: Long?,
    pistas: EstadoPistas,
    primarios: PrimariosZapeo,
    panelPistas: EstadoPanelPistas,
    enfoques: EnfoquesControles,
    acciones: AccionesReproductor,
    accionesPistas: AccionesPistas,
    esTelevision: Boolean,
) {
    val duracion = estado.duracionMs
    val posicion = (arrastreMs ?: estado.posicionMs).coerceIn(0L, maxOf(duracion, 0L))
    Column(
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, ColoresVideo.velo.copy(alpha = 0.72f)),
                    ),
                )
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        panelPistas.tipo?.let { tipo ->
            PanelPistas(tipo, pistas, enfoques.primeraOpcion, accionesPistas, panelPistas.alCerrar)
        }
        AvisoPistas(pistas)
        FilaProgreso(duracion, posicion, estado.puedeBuscar, acciones)
        // S18: el volumen solo conserva botones en TV; en móvil se ajusta con
        // el gesto vertical de la mitad izquierda.
        if (esTelevision) {
            FilaVolumen(primarios.volumen, enfoques, acciones)
        }
        FilaBotones(
            fase = fase,
            modo = modos.modo,
            secundariosVisibles = modos.secundariosVisibles,
            puedeBuscar = estado.puedeBuscar,
            esVivo = duracion <= 0L,
            zapeo = primarios.zapeo,
            pistas = pistas,
            enfoques = enfoques,
            acciones = acciones,
            alAbrirPanel = panelPistas.alAbrir,
            esTelevision = esTelevision,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilaProgreso(
    duracion: Long,
    posicion: Long,
    puedeBuscar: Boolean,
    acciones: AccionesReproductor,
) {
    val fraccion = fraccionProgreso(posicion, duracion)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = formatearTiempo(posicion),
            color = ColoresVideo.texto,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.testTag(TAG_REPRODUCTOR_TRANSCURRIDO),
        )
        // El `Slider` conserva gesto, foco y semántica de búsqueda; solo se
        // reemplazan pista y pulgar por una barra fina (S14).
        Slider(
            value = posicion.toFloat(),
            onValueChange = { acciones.alArrastrar(it.toLong()) },
            onValueChangeFinished = acciones.alTerminarArrastre,
            valueRange = 0f..maxOf(duracion, 1L).toFloat(),
            enabled = puedeBuscar,
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .testTag(TAG_REPRODUCTOR_PROGRESO),
            thumb = {},
            track = { BarraProgresoFina(fraccion) },
        )
        Text(
            text = formatearTiempo(if (duracion > 0L) duracion else -1L),
            color = ColoresVideo.texto,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.testTag(TAG_REPRODUCTOR_DURACION),
        )
    }
}

/** Superficie del motor: una única instancia de `PlayerView` por sesión. */
@Composable
private fun SuperficieVideo(
    motor: ExoPlayer?,
    modo: ModoAspecto,
    solicitudSuperficie: Int,
) {
    if (motor == null) return
    // Re-attach de superficie (E7-T10, S5): el nivel RESTAURAR_SUPERFICIE
    // incrementa el contador y aquí se desconecta y vuelve a conectar el
    // reproductor en la vista. `atendida` recuerda la última solicitud
    // ejecutada para no re-attachar en cada recomposición.
    var atendida by remember { mutableIntStateOf(0) }
    AndroidView(
        factory = { contextoVista ->
            PlayerView(contextoVista).apply {
                useController = false
                player = motor
                resizeMode = modo.aResizeMode()
            }
        },
        // Al liberar la vista, la superficie deja de apuntar al motor: el
        // error de superficie perdida (S5) queda fuera de la composición y
        // ningún reproductor fantasma retiene el contexto gráfico.
        onRelease = { vistaReproductor -> vistaReproductor.player = null },
        update = { vistaReproductor ->
            if (solicitudSuperficie != atendida) {
                vistaReproductor.player = null
                vistaReproductor.player = motor
                atendida = solicitudSuperficie
            }
            vistaReproductor.resizeMode = modo.aResizeMode()
        },
        modifier = Modifier.fillMaxSize(),
    )
}

/**
 * Avisos de la escalera de imagen (E7-T10, S5/F7), solo durante reproducción.
 *
 * Informan qué está haciendo la recuperación (restaurar superficie, reponer
 * selección, reinicializar renderer) o que la imagen quedó rota de forma
 * definitiva con el audio intacto. La pérdida de red y el buffering tienen
 * sus propios avisos y no tocan este.
 */
@Composable
private fun BoxScope.AvisoImagen(estado: EstadoSesion) {
    val imagen = estado.estadoImagen ?: return
    if (estado.estado != EstadoReproductor.REPRODUCIENDO) return
    val texto =
        when (imagen) {
            EstadoImagen.RECUPERANDO_IMAGEN,
            EstadoImagen.RESTAURANDO_SUPERFICIE,
            EstadoImagen.REINICIALIZANDO_RENDERER,
            -> stringResource(R.string.reproductor_imagen_recuperando)
            EstadoImagen.ERROR_DECODIFICACION -> stringResource(R.string.reproductor_imagen_error_decoder)
            EstadoImagen.ERROR_RENDERIZADO -> stringResource(R.string.reproductor_imagen_error_renderizado)
            // La recuperación exitosa se informa pegajosa hasta la ventana
            // de estabilidad; es una confirmación, no una solicitud.
            EstadoImagen.IMAGEN_RECUPERADA -> stringResource(R.string.reproductor_imagen_recuperada)
            // Transitorio inicial sin valor informativo para el usuario.
            EstadoImagen.SIN_VIDEO,
            EstadoImagen.PREPARANDO_VIDEO,
            EstadoImagen.ESPERANDO_PRIMER_FRAME,
            -> return
        }
    Surface(
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp),
        color = ColoresVideo.panel,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = texto,
            modifier =
                Modifier
                    .testTag(
                        if (imagen == EstadoImagen.IMAGEN_RECUPERADA) {
                            TAG_REPRODUCTOR_IMAGEN_RECUPERADA
                        } else {
                            TAG_REPRODUCTOR_IMAGEN
                        },
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            color = ColoresVideo.texto,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun BoxScope.IndicadorCarga(fase: EstadoReproductor) {
    if (fase != EstadoReproductor.CARGANDO && fase != EstadoReproductor.BUFFERING) return
    CircularProgressIndicator(
        modifier =
            Modifier
                .align(Alignment.Center)
                .testTag(TAG_REPRODUCTOR_BUFFER),
        color = ColoresVideo.texto,
    )
}

/**
 * Aviso visible mientras la recuperación (S4) intenta reponer la reproducción.
 *
 * No es un error definitivo: informa el número de reintento en curso con su
 * espera de backoff, o «esperando conexión» cuando el dispositivo está
 * desconectado (esa espera no consume reintentos). Deja los controles
 * disponibles para salir o seguir esperando. El error definitivo lo pinta
 * [ErrorReproduccion] al cerrarse la recuperación.
 */
@Composable
private fun BoxScope.AvisoRecuperacion(estado: EstadoSesion) {
    when (estado.estado) {
        EstadoReproductor.REINTENTANDO -> {
            val texto =
                stringResource(
                    R.string.reproductor_reintento_espera,
                    estado.reintento.coerceAtLeast(1),
                    estado.reintentosMaximos.coerceAtLeast(1),
                    (estado.esperaRecuperacionMs / 1000L).coerceAtLeast(1L),
                )
            AvisoRecuperacionCaja(texto)
        }
        EstadoReproductor.ESPERANDO_CONEXION ->
            AvisoRecuperacionCaja(stringResource(R.string.reproductor_recuperacion_esperando))
        else -> Unit
    }
}

/** Caja compartida de los avisos de recuperación, centrada y sobre el video. */
@Composable
private fun BoxScope.AvisoRecuperacionCaja(texto: String) {
    Surface(
        modifier = Modifier.align(Alignment.Center),
        color = ColoresVideo.panel,
        shape = MaterialTheme.shapes.medium,
    ) {
        Text(
            text = texto,
            modifier =
                Modifier
                    .testTag(TAG_REPRODUCTOR_REINTENTO)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            color = ColoresVideo.texto,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/**
 * Aviso «Reproducción recuperada» (S4).
 *
 * Aparece en cuanto una recuperación vuelve a dejar sonando la reproducción
 * y desaparece cuando el periodo de estabilidad repone el presupuesto: el
 * estado publicado lo lleva en `recuperadoRecientemente`.
 */
@Composable
private fun BoxScope.AvisoRecuperada(estado: EstadoSesion) {
    if (!estado.recuperadoRecientemente) return
    Surface(
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp),
        color = ColoresVideo.panel,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = stringResource(R.string.reproductor_recuperada),
            modifier =
                Modifier
                    .testTag(TAG_REPRODUCTOR_RECUPERADA)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            color = ColoresVideo.texto,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/**
 * Diagnóstico estable de E6-T1: invisible, pero siempre presente para que la
 * evidencia de CI no dependa de que los controles estén visibles.
 */
@Composable
private fun BoxScope.DiagnosticoEstado(
    datos: ReproductorUiState.Listo,
    fase: EstadoReproductor,
    posicionMs: Long,
) {
    Text(
        text = "${datos.protocolo.etiqueta} · ${nombreEstadoMotor(fase)}|$posicionMs",
        modifier =
            Modifier
                .align(Alignment.BottomStart)
                .alpha(0f)
                .testTag(TAG_REPRODUCTOR_ESTADO),
    )
}

/** Temporizadores y foco del reproductor, separados de la composición visual. */
@Composable
private fun EfectosReproductor(
    vista: View,
    fase: EstadoReproductor,
    controlesVisibles: Boolean,
    interacciones: Long,
    panelAbierto: Boolean,
    esTelevision: Boolean,
    enfoqueRaiz: FocusRequester,
    enfoqueAlternar: FocusRequester,
    alTerminar: () -> Unit,
    alOcultar: () -> Unit,
) {
    LaunchedEffect(fase) {
        vista.keepScreenOn =
            fase == EstadoReproductor.REPRODUCIENDO || fase == EstadoReproductor.BUFFERING
        if (fase == EstadoReproductor.TERMINADO) alTerminar()
    }
    LaunchedEffect(controlesVisibles, interacciones, fase, panelAbierto) {
        if (controlesVisibles && !panelAbierto && debeOcultarse(fase)) {
            delay(TIEMPO_AUTO_OCULTAR_MS)
            alOcultar()
        }
    }
    // El foco solo se mueve cuando aparecen o desaparecen los controles: una
    // fase nueva o un panel abierto no deben robarlo.
    LaunchedEffect(controlesVisibles, esTelevision) {
        if (!esTelevision) return@LaunchedEffect
        val objetivo = if (controlesVisibles) enfoqueAlternar else enfoqueRaiz
        runCatching { objetivo.requestFocus() }
    }
}

/** Toque sobre la superficie: oculta la barra activa o la vuelve a mostrar. */
private fun Modifier.toquesReproductor(
    fase: EstadoReproductor,
    controlesVisibles: Boolean,
    alOcultar: () -> Unit,
    alRevelar: () -> Unit,
): Modifier =
    pointerInput(fase, controlesVisibles) {
        detectTapGestures {
            if (controlesVisibles && debeOcultarse(fase)) alOcultar() else alRevelar()
        }
    }

private val FORMATO_HORA_REPRODUCTOR: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** Hora local legible del programa actual o siguiente (S7). */
internal fun horaTexto(instante: Instant): String = FORMATO_HORA_REPRODUCTOR.format(instante.atZone(ZoneId.systemDefault()))

@Composable
internal fun etiquetaFase(fase: EstadoReproductor): String =
    when (fase) {
        EstadoReproductor.CARGANDO -> stringResource(R.string.reproductor_fase_cargando)
        EstadoReproductor.BUFFERING -> stringResource(R.string.reproductor_fase_buffering)
        EstadoReproductor.REPRODUCIENDO -> stringResource(R.string.reproductor_fase_reproduciendo)
        EstadoReproductor.PAUSADO -> stringResource(R.string.reproductor_fase_pausado)
        EstadoReproductor.TERMINADO -> stringResource(R.string.reproductor_fase_terminado)
        EstadoReproductor.REINTENTANDO -> stringResource(R.string.reproductor_fase_reintentando)
        EstadoReproductor.ESPERANDO_CONEXION -> stringResource(R.string.reproductor_fase_esperando_conexion)
        EstadoReproductor.ERROR -> stringResource(R.string.reproductor_fase_error)
    }

internal fun ModoAspecto.recursoEtiqueta(): Int =
    when (this) {
        ModoAspecto.AJUSTAR -> R.string.reproductor_modo_ajustar
        ModoAspecto.RELLENAR -> R.string.reproductor_modo_rellenar
        ModoAspecto.ZOOM -> R.string.reproductor_modo_zoom
    }

private fun ModoAspecto.aResizeMode(): Int =
    when (this) {
        ModoAspecto.AJUSTAR -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        ModoAspecto.RELLENAR -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        ModoAspecto.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    }

/**
 * Teclas del control remoto cuando los controles están ocultos.
 *
 * Con los controles visibles no se intercepta nada: el foco navega entre los
 * botones y el D-pad central activa el control enfocado; cualquier tecla
 * reinicia el auto-ocultado. Izquierda y derecha solo se convierten en búsqueda
 * cuando no hay un control que las consuma.
 */
private fun teclaDpad(
    evento: KeyEvent,
    controlesVisibles: Boolean,
    revelar: () -> Unit,
    alAlternar: () -> Unit,
    alDesplazar: (Long) -> Unit,
): Boolean {
    if (evento.type != KeyEventType.KeyDown) return false
    if (controlesVisibles) {
        revelar()
        return false
    }
    return when (evento.key) {
        Key.DirectionLeft -> {
            revelar()
            alDesplazar(-SALTO_BUSQUEDA_MS)
            true
        }
        Key.DirectionRight -> {
            revelar()
            alDesplazar(SALTO_BUSQUEDA_MS)
            true
        }
        Key.DirectionCenter, Key.Enter, Key.Spacebar -> {
            revelar()
            alAlternar()
            true
        }
        Key.DirectionUp, Key.DirectionDown -> {
            revelar()
            false
        }
        else -> false
    }
}

/**
 * Pantalla completa inmersiva mientras se reproduce.
 *
 * Restaura las barras del sistema y `keepScreenOn` al salir para no dejar la
 * actividad en un estado que afecte al resto de la aplicación.
 */
@Composable
private fun InmersivoPantallaCompleta(vista: View) {
    val encendidaOriginal = remember(vista) { vista.keepScreenOn }
    DisposableEffect(vista) {
        val controlador =
            vista.context.actividad()?.window?.let { ventana ->
                WindowCompat.getInsetsController(ventana, vista)
            }
        controlador?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controlador?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controlador?.show(WindowInsetsCompat.Type.systemBars())
            vista.keepScreenOn = encendidaOriginal
        }
    }
}

private fun Context.actividad(): Activity? {
    var actual: Context? = this
    while (actual is ContextWrapper) {
        if (actual is Activity) return actual
        actual = actual.baseContext
    }
    return null
}

@Composable
private fun ErrorReproduccion(
    codigo: String,
    diagnostico: DiagnosticoReproductor,
    onVolver: () -> Unit,
    onReintentar: () -> Unit,
) {
    var diagnosticoAbierto by rememberSaveable { mutableStateOf(false) }
    var diagnosticoPrevio by remember { mutableStateOf(false) }
    val enfoqueDiagnostico = remember { FocusRequester() }
    BackHandler(enabled = diagnosticoAbierto) { diagnosticoAbierto = false }
    LaunchedEffect(diagnosticoAbierto) {
        if (diagnosticoPrevio && !diagnosticoAbierto) {
            runCatching { enfoqueDiagnostico.requestFocus() }
        }
        diagnosticoPrevio = diagnosticoAbierto
    }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onVolver,
                modifier = Modifier.testTag(TAG_REPRODUCTOR_VOLVER),
            ) {
                IconoControl(R.drawable.ic_reproductor_atras)
                Spacer(modifier = Modifier.size(6.dp))
                Text(stringResource(R.string.reproductor_volver))
            }
            TextButton(
                onClick = { diagnosticoAbierto = true },
                modifier =
                    Modifier
                        .focusRequester(enfoqueDiagnostico)
                        .testTag(TAG_REPRODUCTOR_DIAGNOSTICO),
            ) {
                IconoControl(R.drawable.ic_reproductor_diagnostico)
                Spacer(modifier = Modifier.size(6.dp))
                Text(stringResource(R.string.reproductor_diagnostico))
            }
        }
        Column(
            modifier = Modifier.align(Alignment.Center).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.reproductor_error, codigo),
                color = ColoresVideo.texto,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.testTag(TAG_REPRODUCTOR_ERROR),
            )
            if (diagnostico.intentosFallo > 1) {
                Text(
                    text =
                        stringResource(
                            R.string.reproductor_recuperacion_fallida,
                            diagnostico.intentosFallo,
                        ),
                    color = ColoresVideo.textoSecundario,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag(TAG_REPRODUCTOR_INTENTOS),
                )
            }
            Button(
                onClick = onReintentar,
                modifier = Modifier.testTag(TAG_REPRODUCTOR_REINTENTAR),
            ) {
                IconoControl(R.drawable.ic_reproductor_reintentar)
                Spacer(modifier = Modifier.size(6.dp))
                Text(stringResource(R.string.reproductor_reintentar))
            }
        }
        if (diagnosticoAbierto) {
            PanelDiagnostico(
                diagnostico = diagnostico,
                alCerrar = { diagnosticoAbierto = false },
            )
        }
    }
}

package com.copernicotv.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.copernicotv.app.data.PreferenciasTema
import com.copernicotv.app.data.actualizacion.InicializadorActualizaciones
import com.copernicotv.app.ota.InicializadorOta
import com.copernicotv.app.ui.AjustesScreen
import com.copernicotv.app.ui.AjustesViewModel
import com.copernicotv.app.ui.CatalogoAcciones
import com.copernicotv.app.ui.CatalogoScreen
import com.copernicotv.app.ui.CatalogoViewModel
import com.copernicotv.app.ui.ColeccionesUiState
import com.copernicotv.app.ui.ConexionesScreen
import com.copernicotv.app.ui.ConexionesViewModel
import com.copernicotv.app.ui.CoperNicoTheme
import com.copernicotv.app.ui.CuadriculaAcciones
import com.copernicotv.app.ui.FuentesScreen
import com.copernicotv.app.ui.FuentesViewModel
import com.copernicotv.app.ui.GuiaScreen
import com.copernicotv.app.ui.GuiaViewModel
import com.copernicotv.app.ui.GuiasAdministracionScreen
import com.copernicotv.app.ui.GuiasAdministracionViewModel
import com.copernicotv.app.ui.OpcionesCatalogo
import com.copernicotv.app.ui.PendientesAcciones
import com.copernicotv.app.ui.PerfilesUiState
import com.copernicotv.app.ui.PestanaInicio
import com.copernicotv.app.ui.ReproductorScreen
import com.copernicotv.app.ui.ShellInicio
import com.copernicotv.app.ui.recordarEsTv
import com.copernicotv.core.tema.TemaUi
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Pantallas de la actividad única. */
private enum class Pantalla { INICIO, FUENTES, CONEXIONES, GUIAS, OTA, REPRODUCTOR }

/** Única actividad del canario de E1-C. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var inicializador: InicializadorActualizaciones

    @Inject
    lateinit var inicializadorOta: InicializadorOta

    @Inject
    lateinit var preferenciasTema: PreferenciasTema

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Reconciliación de programaciones de DC-07 punto 5. Es idempotente por
        // proceso, así que una recreación de la Activity no la repite.
        inicializador.iniciar()
        // S8: la comprobación de la app tiene su propia programación, aislada
        // de la de listas M3U/M3U8. También es idempotente por proceso.
        inicializadorOta.iniciar()
        // E7-T3: dibujo edge-to-edge; cada pantalla raíz consume los insets de
        // barras del sistema con windowInsetsPadding (el reproductor ya los
        // maneja en sus overlays).
        enableEdgeToEdge()
        setContent {
            // S43/E7-T4: el tema vive en DataStore y alimenta tanto el esquema
            // de color como la etiqueta del toggle del catálogo. El initial
            // value es el oscuro, el default previo a E7-T4.
            val tema by preferenciasTema.tema().collectAsStateWithLifecycle(initialValue = TemaUi.OSCURO)
            val alcance = rememberCoroutineScope()
            CoperNicoTheme(esTv = recordarEsTv(), tema = tema) {
                // E7-T3: el layout se elige por window size class de la ventana
                // (breakpoints de Material), no por orientación de la pantalla.
                val tamanosVentana = calculateWindowSizeClass(this)
                val anchoVentana = tamanosVentana.widthSizeClass
                var pantalla by rememberSaveable { mutableStateOf(Pantalla.INICIO) }
                var pestana by rememberSaveable { mutableStateOf(PestanaInicio.CANALES) }
                var volverConexiones by rememberSaveable { mutableStateOf(Pantalla.INICIO) }
                var canalReproduciendo by rememberSaveable { mutableStateOf(-1L) }
                var canalEnFoco by rememberSaveable { mutableStateOf(-1L) }
                // La posición de la cuadrícula sobrevive al reproductor para
                // que al volver el canal visto siga visible y reciba el foco.
                val estadoCuadricula = rememberLazyGridState()
                LaunchedEffect(pestana) { estadoCuadricula.scrollToItem(0) }
                when (pantalla) {
                    Pantalla.INICIO ->
                        PantallaInicio(
                            anchoVentana = anchoVentana,
                            tema = tema,
                            pestana = pestana,
                            onPestana = { pestana = it },
                            onAlternarTema = { alcance.launch { preferenciasTema.alternar() } },
                            onAbrirFuentes = { pantalla = Pantalla.FUENTES },
                            onAbrirConexiones = {
                                volverConexiones = Pantalla.INICIO
                                pantalla = Pantalla.CONEXIONES
                            },
                            onAbrirGuias = { pantalla = Pantalla.GUIAS },
                            onAbrirOta = { pantalla = Pantalla.OTA },
                            canalEnFoco = canalEnFoco.takeIf { it >= 0 },
                            estadoCuadricula = estadoCuadricula,
                            onAbrirReproductor = { canalId ->
                                canalReproduciendo = canalId
                                canalEnFoco = canalId
                                pantalla = Pantalla.REPRODUCTOR
                            },
                        )
                    Pantalla.FUENTES -> {
                        val fuentesViewModel: FuentesViewModel = hiltViewModel()
                        val fuentesEstado by fuentesViewModel.estado.collectAsStateWithLifecycle()
                        FuentesScreen(
                            estado = fuentesEstado,
                            onActualizar = fuentesViewModel::actualizar,
                            onAbrirConexiones = {
                                volverConexiones = Pantalla.FUENTES
                                pantalla = Pantalla.CONEXIONES
                            },
                            onVolver = { pantalla = Pantalla.INICIO },
                        )
                    }
                    Pantalla.CONEXIONES -> {
                        val conexionesViewModel: ConexionesViewModel = hiltViewModel()
                        val conexionesEstado by conexionesViewModel.estado.collectAsStateWithLifecycle()
                        ConexionesScreen(
                            estado = conexionesEstado,
                            onVolver = { pantalla = volverConexiones },
                            onCrearXtream = conexionesViewModel::crearXtream,
                            onEditarXtream = conexionesViewModel::editarXtream,
                            onCrearM3U = conexionesViewModel::crearM3U,
                            onEditarM3U = conexionesViewModel::editarM3U,
                            onEliminar = conexionesViewModel::eliminar,
                            onActivar = conexionesViewModel::activar,
                            onDesactivar = conexionesViewModel::desactivar,
                            onProbar = conexionesViewModel::probar,
                            onActualizarLista = conexionesViewModel::actualizarLista,
                            onActualizarGuia = conexionesViewModel::actualizarGuia,
                            onCargarDetalle = conexionesViewModel::cargarDetalle,
                            onLimpiarDetalle = conexionesViewModel::limpiarDetalle,
                        )
                    }
                    Pantalla.GUIAS -> {
                        val guiasViewModel: GuiasAdministracionViewModel = hiltViewModel()
                        val guiasEstado by guiasViewModel.estado.collectAsStateWithLifecycle()
                        GuiasAdministracionScreen(
                            estado = guiasEstado,
                            onVolver = { pantalla = Pantalla.INICIO },
                            onCrear = guiasViewModel::crear,
                            onEditar = guiasViewModel::editar,
                            onEliminar = guiasViewModel::eliminar,
                            onCambiarActiva = guiasViewModel::cambiarActiva,
                            onActualizarAhora = guiasViewModel::actualizarAhora,
                        )
                    }
                    Pantalla.OTA -> {
                        val ajustesViewModel: AjustesViewModel = hiltViewModel()
                        val ajustesEstado by ajustesViewModel.estado.collectAsStateWithLifecycle()
                        AjustesScreen(
                            estado = ajustesEstado,
                            onBuscar = ajustesViewModel::buscar,
                            onCambiarCanal = ajustesViewModel::cambiarCanal,
                            onInstalar = ajustesViewModel::instalar,
                            onActualizarPermiso = ajustesViewModel::actualizarPermiso,
                            onOlvidarAviso = ajustesViewModel::olvidarAviso,
                            onVolver = { pantalla = Pantalla.INICIO },
                        )
                    }
                    Pantalla.REPRODUCTOR ->
                        ReproductorScreen(
                            canalId = canalReproduciendo,
                            onVolver = { pantalla = Pantalla.INICIO },
                        )
                }
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun PantallaInicio(
    anchoVentana: WindowWidthSizeClass,
    tema: TemaUi,
    pestana: PestanaInicio,
    onPestana: (PestanaInicio) -> Unit,
    onAlternarTema: () -> Unit,
    onAbrirFuentes: () -> Unit,
    onAbrirConexiones: () -> Unit,
    onAbrirGuias: () -> Unit,
    onAbrirOta: () -> Unit,
    canalEnFoco: Long?,
    estadoCuadricula: LazyGridState,
    onAbrirReproductor: (Long) -> Unit,
) {
    val viewModel: CatalogoViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val criterios by viewModel.criterios.collectAsStateWithLifecycle()
    val grupos by viewModel.grupos.collectAsStateWithLifecycle()
    val paises by viewModel.paises.collectAsStateWithLifecycle()
    val listas by viewModel.listas.collectAsStateWithLifecycle()
    val colecciones by viewModel.colecciones.collectAsStateWithLifecycle()
    val coleccionSeleccionadaId by viewModel.coleccionSeleccionadaId.collectAsStateWithLifecycle()
    val coleccionCanales by viewModel.coleccionCanales.collectAsStateWithLifecycle()
    val perfiles by viewModel.perfiles.collectAsStateWithLifecycle()
    val perfilSeleccionadoId by viewModel.perfilSeleccionadoId.collectAsStateWithLifecycle()
    val listasDePerfil by viewModel.listasDePerfil.collectAsStateWithLifecycle()
    val recientes by viewModel.recientes.collectAsStateWithLifecycle()
    val resultados = viewModel.resultados.collectAsLazyPagingItems()
    val esTv = recordarEsTv()
    LaunchedEffect(pestana) {
        viewModel.fijarSoloFavoritos(pestana == PestanaInicio.FAVORITOS)
    }
    val acciones =
        accionesCatalogo(
            viewModel = viewModel,
            onAbrirFuentes = onAbrirFuentes,
            onAbrirGuia = { onPestana(PestanaInicio.GUIA) },
            onAbrirAjustes = { onPestana(PestanaInicio.AJUSTES) },
            onAlternarTema = onAlternarTema,
            onAbrirReproductor = onAbrirReproductor,
        )
    ShellInicio(
        pestana = pestana,
        esTv = esTv,
        criterios = criterios,
        acciones = acciones,
        onPestana = onPestana,
    ) {
        if (pestana == PestanaInicio.GUIA) {
            ContenidoGuia(
                onAbrirAdministracion = onAbrirGuias,
                onVolver = { onPestana(PestanaInicio.CANALES) },
            )
        } else {
            CatalogoScreen(
                estado = estado,
                anchoVentana = anchoVentana,
                criterios = criterios,
                opciones = OpcionesCatalogo(grupos = grupos, paises = paises),
                listas = listas,
                coleccionesUi =
                    ColeccionesUiState(
                        colecciones = colecciones,
                        seleccionadaId = coleccionSeleccionadaId,
                        canales = coleccionCanales,
                    ),
                perfilesUi =
                    PerfilesUiState(
                        perfiles = perfiles,
                        seleccionadoId = perfilSeleccionadoId,
                        listas = listasDePerfil,
                    ),
                recientes = recientes,
                resultados = resultados,
                tema = tema,
                acciones = acciones,
                pestana = pestana,
                esTv = esTv,
                logoSolicitado = viewModel::logoDe,
                canalEnFoco = canalEnFoco,
                estadoCuadricula = estadoCuadricula,
                onAbrirConexiones = onAbrirConexiones,
                onAbrirGuias = onAbrirGuias,
                onAbrirOta = onAbrirOta,
            )
        }
    }
}

@Composable
private fun ContenidoGuia(
    onAbrirAdministracion: () -> Unit,
    onVolver: () -> Unit,
) {
    val guiaViewModel: GuiaViewModel = hiltViewModel()
    val guiaEstado by guiaViewModel.estado.collectAsStateWithLifecycle()
    val programasFlow by guiaViewModel.programas.collectAsStateWithLifecycle()
    // El ViewModel sobrevive a la navegación: al volver a Guía después de
    // crear o actualizar una fuente hay que releer las fuentes y la guía
    // publicada.
    LaunchedEffect(Unit) { guiaViewModel.recargar() }
    val pendientesAcciones =
        remember(guiaViewModel) {
            PendientesAcciones(
                onBuscar = guiaViewModel::buscarPendientes,
                onAlternarSeleccion = guiaViewModel::alternarSeleccion,
                onSolicitarConfirmarTodas = guiaViewModel::solicitarConfirmarTodas,
                onSolicitarConfirmarSeleccionadas = guiaViewModel::solicitarConfirmarSeleccionadas,
                onSolicitarRevocarSeleccionadas = guiaViewModel::solicitarRevocarSeleccionadas,
                onConfirmarLote = guiaViewModel::confirmarLotePendiente,
                onCancelarLote = guiaViewModel::cancelarLotePendiente,
                onDeshacerLote = guiaViewModel::deshacerLote,
            )
        }
    val cuadriculaAcciones =
        remember(guiaViewModel) {
            CuadriculaAcciones(
                onDiaAnterior = guiaViewModel::diaAnterior,
                onDiaSiguiente = guiaViewModel::diaSiguiente,
                onIrAhora = guiaViewModel::irAhora,
                onSeleccionarCategoria = guiaViewModel::seleccionarCategoria,
                onAlternarSoloFavoritos = guiaViewModel::alternarSoloFavoritos,
            )
        }
    key(programasFlow) {
        val programas = programasFlow.collectAsLazyPagingItems()
        GuiaScreen(
            estado = guiaEstado,
            programas = programas,
            onSeleccionarFuente = guiaViewModel::seleccionarFuente,
            onAbrirCanal = guiaViewModel::abrirCanal,
            onVolverAlListado = guiaViewModel::volverAlListado,
            onAbrirDetalle = guiaViewModel::abrirDetalle,
            onCerrarDetalle = guiaViewModel::cerrarDetalle,
            onConfirmarAsociacion = guiaViewModel::confirmarAsociacion,
            onEditarAsociacion = guiaViewModel::editarAsociacion,
            onRevocarAsociacion = guiaViewModel::revocarAsociacion,
            onReintentar = guiaViewModel::recargar,
            onBuscarCanales = guiaViewModel::buscarCanales,
            logoSolicitado = guiaViewModel::logoDe,
            pendientesAcciones = pendientesAcciones,
            cuadriculaAcciones = cuadriculaAcciones,
            onAbrirAdministracion = onAbrirAdministracion,
            onVolver = onVolver,
            conInsets = false,
        )
    }
}

@Composable
private fun accionesCatalogo(
    viewModel: CatalogoViewModel,
    onAbrirFuentes: () -> Unit,
    onAbrirGuia: () -> Unit,
    onAbrirAjustes: () -> Unit,
    onAlternarTema: () -> Unit,
    onAbrirReproductor: (Long) -> Unit,
): CatalogoAcciones {
    // `ACTION_OPEN_DOCUMENT` es el único mecanismo que produce un
    // grant persistible; `GET_CONTENT` no lo hace y rompería la
    // reapertura de la Lista tras reiniciar el proceso.
    val selector =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.importarDesdeSaf(uri.toString())
        }
    return CatalogoAcciones(
        onImportar = viewModel::importarFixture,
        onAbrirDocumento = { selector.launch(arrayOf("*/*")) },
        onImportarUrl = viewModel::importarDesdeUrl,
        onImportarUrlReiniciar = viewModel::reiniciarImportacionUrl,
        onImportarUrlCancelar = viewModel::cancelarImportacionUrl,
        onActualizar = viewModel::actualizarListaActiva,
        onTexto = viewModel::actualizarTexto,
        onGrupo = viewModel::seleccionarGrupo,
        onPais = viewModel::seleccionarPais,
        onFavoritos = viewModel::alternarFavoritos,
        onLimpiar = viewModel::limpiarCriterios,
        onMostrarOcultos = viewModel::alternarMostrarOcultos,
        onSeleccionarLista = viewModel::seleccionarLista,
        onCrearLista = viewModel::crearLista,
        onRenombrarLista = viewModel::renombrarLista,
        onEliminarLista = viewModel::eliminarLista,
        onCrearCanal = viewModel::crearCanal,
        onEditarNombreCanal = viewModel::editarNombreCanal,
        onEliminarCanal = viewModel::eliminarCanal,
        onReproducir = onAbrirReproductor,
        onAlternarFavorito = viewModel::alternarFavorito,
        onAlternarOculto = viewModel::alternarOculto,
        onMoverCanal = viewModel::moverCanal,
        onModo = viewModel::seleccionarModo,
        onDireccion = viewModel::alternarDireccion,
        onSeleccionarColeccion = viewModel::seleccionarColeccion,
        onCrearColeccion = viewModel::crearColeccion,
        onRenombrarColeccion = viewModel::renombrarColeccion,
        onEliminarColeccion = viewModel::eliminarColeccion,
        onAgregarCanalAColeccion = viewModel::agregarCanalAColeccion,
        onQuitarCanalDeColeccion = viewModel::quitarCanalDeColeccion,
        onMoverCanalEnColeccion = viewModel::moverCanalEnColeccion,
        onSeleccionarPerfil = viewModel::seleccionarPerfil,
        onCrearPerfil = viewModel::crearPerfil,
        onRenombrarPerfil = viewModel::renombrarPerfil,
        onEliminarPerfil = viewModel::eliminarPerfil,
        onAsociarListaAPerfil = viewModel::asociarListaAPerfil,
        onDesasociarListaDePerfil = viewModel::desasociarListaDePerfil,
        onAbrirFuentes = onAbrirFuentes,
        onAbrirGuia = onAbrirGuia,
        onAbrirAjustes = onAbrirAjustes,
        onAlternarTema = onAlternarTema,
        onBorrarHistorial = viewModel::borrarHistorial,
        onBorrarFavoritos = viewModel::borrarFavoritos,
    )
}

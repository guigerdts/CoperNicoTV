package com.copernicotv.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import com.copernicotv.app.R
import com.copernicotv.app.data.CanalBusqueda
import com.copernicotv.app.data.ColeccionCanalResumen
import com.copernicotv.app.data.ColeccionResumen
import com.copernicotv.app.data.CriteriosBusqueda
import com.copernicotv.app.data.GrupoOpcion
import com.copernicotv.app.data.HistorialResumen
import com.copernicotv.app.data.ListaResumen
import com.copernicotv.app.data.PerfilResumen
import com.copernicotv.app.data.ProgresoVista
import com.copernicotv.core.orden.ModoOrden
import com.copernicotv.core.tema.TemaUi

/** Etiqueta del disparador de importación del canario. */
const val TAG_IMPORTAR = "importar-fixture"

/** Etiqueta del disparador de selección de documento SAF. */
const val TAG_ABRIR_DOCUMENTO = "abrir-documento"

/** Etiqueta del disparador de alta de Fuente por URL. */
const val TAG_IMPORTAR_URL = "importar-url"

/** Fase visible dentro del diálogo de importación por URL (E7-T7). */
const val TAG_IMPORTAR_URL_FASE = "importar-url-fase"

/** Línea técnica de avance visible durante la importación (E7-T7). */
const val TAG_IMPORTAR_URL_AVANCE = "importar-url-avance"

/** Botón «Copiar informe» del diálogo de importación por URL (E7-T7). */
const val TAG_IMPORTAR_URL_INFORME = "importar-url-informe"

/** Error con causa dentro del diálogo de importación por URL (E7-T7). */
const val TAG_IMPORTAR_URL_ERROR = "importar-url-error"

/** Éxito con número de canales del diálogo de importación por URL (E7-T7). */
const val TAG_IMPORTAR_URL_EXITO = "importar-url-exito"

/** Sección del informe de la última importación en la pantalla (E7-T7 ronda 7, S49). */
const val TAG_INFORME_IMPORTACION = "informe-importacion"

/** Botón «Copiar informe» del informe sobreviviente (E7-T7 ronda 7, S49). */
const val TAG_INFORME_IMPORTACION_COPIAR = "informe-importacion-copiar"

/** Etiqueta del disparador de Actualización manual de la Lista activa. */
const val TAG_ACTUALIZAR = "actualizar-lista"

/** Etiqueta del resumen de la última Actualización manual. */
const val TAG_RESULTADO_ACTUALIZACION = "resultado-actualizacion"

/** Etiqueta del botón que abre la pantalla de Fuentes. */
const val TAG_FUENTES = "abrir-fuentes"

/** Etiqueta del botón que abre la Guía. */
const val TAG_GUIA = "abrir-guia"

/** Etiqueta del botón que abre Ajustes > Actualizaciones. */
const val TAG_AJUSTES = "abrir-ajustes"

/** Prefijo de las etiquetas de canal del catálogo. */
const val PREFIJO_TAG_CANAL = "canal-"

/** Etiqueta del campo de búsqueda por nombre. */
const val TAG_BUSCAR = "buscar-catalogo"

/** Etiqueta del botón que elimina todos los criterios. */
const val TAG_LIMPIAR = "limpiar-criterios"

/** Etiqueta del selector de País. */
const val TAG_FILTRO_PAIS = "filtro-pais"

/** Prefijo de las etiquetas de las opciones del selector de País. */
const val PREFIJO_TAG_PAIS = "filtro-pais-"

/** Etiqueta del selector de Categoría (Grupo). */
const val TAG_FILTRO_CATEGORIA = "filtro-categoria"

/** Etiqueta del filtro de Favoritos. */
const val TAG_FILTRO_FAVORITOS = "filtro-favoritos"

/** Etiqueta del filtro que incluye Canales ocultos. */
const val TAG_FILTRO_OCULTOS = "filtro-ocultos"

/** Prefijo de las etiquetas de las opciones de Categoría (Grupo). */
const val PREFIJO_TAG_GRUPO = "filtro-grupo-"

/** Etiqueta del estado sin resultados. */
const val TAG_SIN_RESULTADOS = "sin-resultados"

/** Etiqueta del estado de catálogo vacío. */
const val TAG_CATALOGO_VACIO = "catalogo-vacio"

/** Etiqueta del error de carga paginada. */
const val TAG_ERROR_CARGA = "error-carga-catalogo"

/** Etiqueta del botón de reintento de carga. */
const val TAG_REINTENTAR = "reintentar-catalogo"

/** Etiqueta del indicador de carga. */
const val TAG_CARGANDO = "cargando-catalogo"

/** Etiqueta de la lista de resultados del catálogo. */
const val TAG_RESULTADOS = "resultados-catalogo"

/** Etiqueta del mensaje de error de una acción CRUD. */
const val TAG_ERROR_ACCION = "error-accion"

/** Etiqueta del selector de Lista activa. */
const val TAG_LISTA_ACTIVA = "lista-activa"

/** Prefijo de las etiquetas de Lista en el selector. */
const val PREFIJO_TAG_LISTA = "lista-"

/** Etiqueta del botón para crear una Lista. */
const val TAG_NUEVA_LISTA = "nueva-lista"

/** Etiqueta del botón para renombrar la Lista activa. */
const val TAG_RENOMBRAR_LISTA = "renombrar-lista"

/** Etiqueta del botón para eliminar la Lista activa. */
const val TAG_ELIMINAR_LISTA = "eliminar-lista"

/** Aviso de que los controles del catálogo siguen teniendo contenido por debajo. */
const val TAG_MAS_CONTROLES = "mas-controles"

/** Etiqueta del botón para crear un Canal. */
const val TAG_NUEVO_CANAL = "nuevo-canal"

/** Etiqueta del diálogo de acciones de un Canal. */
const val TAG_ACCIONES_CANAL = "acciones-canal"

/** Etiqueta de la acción Favorito. */
const val TAG_ACCION_FAVORITO = "accion-favorito"

/** Etiqueta de la acción Reproducir (E6-T1). */
const val TAG_ACCION_REPRODUCIR = "accion-reproducir"

/** Etiqueta de la acción Ocultar/Mostrar. */
const val TAG_ACCION_OCULTO = "accion-oculto"

/** Etiqueta de la acción Editar. */
const val TAG_ACCION_EDITAR = "accion-editar"

/** Etiqueta de la acción Subir. */
const val TAG_ACCION_SUBIR = "accion-subir"

/** Etiqueta de la acción Bajar. */
const val TAG_ACCION_BAJAR = "accion-bajar"

/** Etiqueta de la acción Eliminar. */
const val TAG_ACCION_ELIMINAR = "accion-eliminar"

/** Etiqueta de la acción Cerrar. */
const val TAG_ACCION_CERRAR = "accion-cerrar"

/** Etiqueta del campo de nombre de los diálogos. */
const val TAG_DIALOGO_NOMBRE = "dialogo-nombre"

/** Etiqueta del campo de URL del diálogo de Canal. */
const val TAG_DIALOGO_URL = "dialogo-url"

/** Etiqueta del botón Guardar de los diálogos. */
const val TAG_DIALOGO_GUARDAR = "dialogo-guardar"

/** Etiqueta del botón Cancelar de los diálogos. */
const val TAG_DIALOGO_CANCELAR = "dialogo-cancelar"

/** Etiqueta del botón de confirmación de borrado. */
const val TAG_CONFIRMAR_ELIMINAR = "confirmar-eliminar"

/** Etiqueta del control de Privacidad de S47 (borrado de Historial/Favoritos). */
const val TAG_PRIVACIDAD = "privacidad"

/** Etiqueta de la acción de borrado del Historial de S47a. */
const val TAG_BORRAR_HISTORIAL = "borrar-historial"

/** Etiqueta de la acción de borrado de Favoritos de S47b. */
const val TAG_BORRAR_FAVORITOS = "borrar-favoritos"

/** Etiqueta del botón que confirma un borrado de S47a/S47b. */
const val TAG_CONFIRMAR_BORRAR = "confirmar-borrar"

/** Etiqueta del selector de modo de ordenación A/B/C. */
const val TAG_MODO = "orden-modo"

/** Etiqueta del botón que invierte la dirección de ordenación. */
const val TAG_DIRECCION = "orden-direccion"

/** Etiqueta del botón que abre el menú de orden y visibilidad (S12). */
const val TAG_MENU_ORDEN = "orden-menu"

/** Prefijo de las etiquetas de cada opción de modo de ordenación. */
const val PREFIJO_TAG_MODO_OPCION = "orden-modo-"

/** Prefijo de las etiquetas de las cabeceras de Grupo. */
const val PREFIJO_TAG_SECCION_GRUPO = "seccion-grupo-"

/** Etiqueta de la sección de acceso rápido de Historial. */
const val TAG_ACCESO_RAPIDO = "acceso-rapido"

/** Prefijo de las etiquetas de cada Canal reciente. */
const val PREFIJO_TAG_RECIENTE = "reciente-"

/** Etiqueta del botón que abre la gestión de Colecciones. */
const val TAG_COLECCIONES = "abrir-colecciones"

/** Etiqueta del botón que abre la gestión de Perfiles. */
const val TAG_PERFILES = "abrir-perfiles"

/** Etiqueta del botón que alterna el tema claro/oscuro (S43, E7-T4). */
const val TAG_TEMA = "alternar-tema"

/** Etiqueta del botón para crear una Colección. */
const val TAG_NUEVA_COLECCION = "nueva-coleccion"

/** Etiqueta del botón para renombrar la Colección seleccionada. */
const val TAG_RENOMBRAR_COLECCION = "renombrar-coleccion"

/** Etiqueta del botón para eliminar la Colección seleccionada. */
const val TAG_ELIMINAR_COLECCION = "eliminar-coleccion"

/** Etiqueta del selector de Colección activa. */
const val TAG_COLECCION_ACTIVA = "coleccion-activa"

/** Prefijo de las etiquetas de Colección en el selector. */
const val PREFIJO_TAG_COLECCION = "coleccion-"

/** Prefijo de las etiquetas de pertenencia Canal↔Colección. */
const val PREFIJO_TAG_COLECCION_CANAL = "coleccion-canal-"

/** Prefijo de la acción Subir dentro de una Colección. */
const val TAG_COLECCION_CANAL_SUBIR = "coleccion-canal-subir-"

/** Prefijo de la acción Bajar dentro de una Colección. */
const val TAG_COLECCION_CANAL_BAJAR = "coleccion-canal-bajar-"

/** Prefijo de la acción Quitar de una Colección. */
const val TAG_COLECCION_CANAL_QUITAR = "coleccion-canal-quitar-"

/** Etiqueta de la acción Agregar a Colección en el diálogo de Canal. */
const val TAG_ACCION_AGREGAR_COLECCION = "accion-agregar-coleccion"

/** Prefijo de las etiquetas de Colección en el diálogo Agregar. */
const val TAG_AGREGAR_A_COLECCION = "agregar-a-coleccion-"

/** Etiqueta del botón para crear un Perfil. */
const val TAG_NUEVO_PERFIL = "nuevo-perfil"

/** Etiqueta del botón para renombrar el Perfil seleccionado. */
const val TAG_RENOMBRAR_PERFIL = "renombrar-perfil"

/** Etiqueta del botón para eliminar el Perfil seleccionado. */
const val TAG_ELIMINAR_PERFIL = "eliminar-perfil"

/** Etiqueta del selector de Perfil activo. */
const val TAG_PERFIL_ACTIVO = "perfil-activo"

/** Prefijo de las etiquetas de Perfil en el selector. */
const val PREFIJO_TAG_PERFIL = "perfil-"

/** Prefijo de las etiquetas de Lista asociada a un Perfil. */
const val PREFIJO_TAG_PERFIL_LISTA = "perfil-lista-"

/** Estado de la gestión de Colecciones que la UI recibe ya resuelto. */
data class ColeccionesUiState(
    val colecciones: List<ColeccionResumen> = emptyList(),
    val seleccionadaId: Long? = null,
    val canales: List<ColeccionCanalResumen> = emptyList(),
)

/** Opciones de filtro disponibles para la Lista activa. */
data class OpcionesCatalogo(
    val grupos: List<GrupoOpcion> = emptyList(),
    val paises: List<String> = emptyList(),
)

/** Estado de la gestión de Perfiles que la UI recibe ya resuelto. */
data class PerfilesUiState(
    val perfiles: List<PerfilResumen> = emptyList(),
    val seleccionadoId: Long? = null,
    val listas: List<Long> = emptyList(),
)

/** Acciones que la pantalla de catálogo delega en el ViewModel. */
data class CatalogoAcciones(
    val onImportar: () -> Unit,
    val onAbrirDocumento: () -> Unit,
    val onImportarUrl: (String, String) -> Unit,
    val onImportarUrlReiniciar: () -> Unit,
    val onImportarUrlCancelar: () -> Unit,
    val onActualizar: () -> Unit,
    val onTexto: (String) -> Unit,
    val onGrupo: (Long?) -> Unit,
    val onPais: (String?) -> Unit,
    val onFavoritos: () -> Unit,
    val onLimpiar: () -> Unit,
    val onMostrarOcultos: () -> Unit,
    val onSeleccionarLista: (Long) -> Unit,
    val onCrearLista: (String) -> Unit,
    val onRenombrarLista: (Long, String) -> Unit,
    val onEliminarLista: (Long) -> Unit,
    val onCrearCanal: (String?, String) -> Unit,
    val onEditarNombreCanal: (Long, String?) -> Unit,
    val onEliminarCanal: (Long) -> Unit,
    val onReproducir: (Long) -> Unit,
    val onAlternarFavorito: (Long) -> Unit,
    val onAlternarOculto: (Long) -> Unit,
    val onMoverCanal: (Long, Int) -> Unit,
    val onModo: (ModoOrden) -> Unit,
    val onDireccion: () -> Unit,
    val onSeleccionarColeccion: (Long?) -> Unit,
    val onCrearColeccion: (String) -> Unit,
    val onRenombrarColeccion: (Long, String) -> Unit,
    val onEliminarColeccion: (Long) -> Unit,
    val onAgregarCanalAColeccion: (Long, Long) -> Unit,
    val onQuitarCanalDeColeccion: (Long) -> Unit,
    val onMoverCanalEnColeccion: (Long, Int) -> Unit,
    val onSeleccionarPerfil: (Long?) -> Unit,
    val onCrearPerfil: (String) -> Unit,
    val onRenombrarPerfil: (Long, String) -> Unit,
    val onEliminarPerfil: (Long) -> Unit,
    val onAsociarListaAPerfil: (Long, Long) -> Unit,
    val onDesasociarListaDePerfil: (Long, Long) -> Unit,
    val onAbrirFuentes: () -> Unit,
    val onAbrirGuia: () -> Unit,
    val onAbrirAjustes: () -> Unit,
    val onAlternarTema: () -> Unit,
    val onBorrarHistorial: () -> Unit,
    val onBorrarFavoritos: () -> Unit,
)

/**
 * Pantalla de inicio: pestañas Canales, Favoritos y Ajustes.
 *
 * Los resultados son tarjetas enfocables: `Centro` o toque reproduce directo y
 * la pulsación larga, el botón `⋯` o la tecla Menú abren las acciones. Todas
 * las acciones de listas y ajustes viven en la pestaña Ajustes.
 */
@Suppress("LongParameterList")
@Composable
fun CatalogoScreen(
    estado: CatalogoUiState,
    anchoVentana: WindowWidthSizeClass,
    criterios: CriteriosBusqueda,
    opciones: OpcionesCatalogo,
    listas: List<ListaResumen>,
    coleccionesUi: ColeccionesUiState,
    perfilesUi: PerfilesUiState,
    recientes: List<HistorialResumen>,
    resultados: LazyPagingItems<CanalBusqueda>,
    tema: TemaUi,
    progresos: Map<Long, ProgresoVista> = emptyMap(),
    acciones: CatalogoAcciones,
    pestana: PestanaInicio = PestanaInicio.CANALES,
    esTv: Boolean = false,
    logoSolicitado: suspend (Long) -> ByteArray? = { null },
    canalEnFoco: Long? = null,
    estadoCuadricula: LazyGridState = rememberLazyGridState(),
    onAbrirConexiones: () -> Unit = {},
    onAbrirGuias: () -> Unit = {},
    onAbrirOta: () -> Unit = {},
) {
    var dialogo by remember { mutableStateOf<DialogoCatalogo?>(null) }
    val listaActiva = listas.firstOrNull { it.activa }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        if (pestana == PestanaInicio.AJUSTES) {
            AjustesHub(
                estado = estado,
                listas = listas,
                tema = tema,
                acciones = acciones,
                onDialogo = { dialogo = it },
                onAbrirConexiones = onAbrirConexiones,
                onAbrirGuias = onAbrirGuias,
                onAbrirOta = onAbrirOta,
            )
        } else {
            InicioCanales(
                pestana = pestana,
                estado = estado,
                anchoVentana = anchoVentana,
                criterios = criterios,
                opciones = opciones,
                listaActiva = listaActiva,
                recientes = recientes,
                progresos = progresos,
                resultados = resultados,
                esTv = esTv,
                logoSolicitado = logoSolicitado,
                canalEnFoco = canalEnFoco,
                estadoCuadricula = estadoCuadricula,
                acciones = acciones,
                onDialogo = { dialogo = it },
                onReproducir = { canal -> acciones.onReproducir(canal.id) },
                onAcciones = { canal -> dialogo = DialogoCatalogo.AccionesCanal(canal) },
            )
        }
    }

    DialogosCatalogo(
        dialogo = dialogo,
        informe = estado.ultimoInformeImportacion,
        acciones = acciones,
        listas = listas,
        coleccionesUi = coleccionesUi,
        perfilesUi = perfilesUi,
        importacionUrl = estado.importacionUrl,
        importando = estado.importando,
        onDialogo = { dialogo = it },
    )
}

/**
 * Diálogos del catálogo, incluido el informe de la última importación (S49):
 * vive fuera de `DialogoCatalogoActivo` para mantener bajo el límite de
 * complejidad de detekt.
 */
@Composable
private fun DialogosCatalogo(
    dialogo: DialogoCatalogo?,
    informe: String?,
    acciones: CatalogoAcciones,
    listas: List<ListaResumen>,
    coleccionesUi: ColeccionesUiState,
    perfilesUi: PerfilesUiState,
    importacionUrl: ImportacionUrlUi?,
    importando: Boolean,
    onDialogo: (DialogoCatalogo?) -> Unit,
) {
    if (dialogo == DialogoCatalogo.InformeImportacion) {
        DialogoInformeImportacion(informe.orEmpty()) { onDialogo(null) }
    }
    DialogoCatalogoActivo(
        dialogo = dialogo,
        acciones = acciones,
        listas = listas,
        coleccionesUi = coleccionesUi,
        perfilesUi = perfilesUi,
        importacionUrl = importacionUrl,
        importando = importando,
        onDialogo = onDialogo,
    )
}

/** True si hay algún criterio de búsqueda activo. */
internal fun hayFiltrosActivos(criterios: CriteriosBusqueda): Boolean =
    criterios.texto.isNotEmpty() ||
        criterios.grupoId != null ||
        criterios.pais != null ||
        criterios.soloFavoritos ||
        criterios.mostrarOcultos

internal fun hayCriteriosParaLimpiar(criterios: CriteriosBusqueda): Boolean =
    criterios.texto.isNotEmpty() ||
        criterios.grupoId != null ||
        criterios.pais != null ||
        criterios.soloFavoritos

/** Alta de Fuente por documento SAF, URL o fixtures de prueba. */
@Composable
internal fun AccionesImportacion(
    estado: CatalogoUiState,
    acciones: CatalogoAcciones,
    onDialogo: (DialogoCatalogo) -> Unit,
) {
    val habilitado = !estado.importando && !estado.actualizando
    Button(
        onClick = acciones.onAbrirDocumento,
        enabled = habilitado,
        modifier = Modifier.testTag(TAG_ABRIR_DOCUMENTO),
    ) {
        Text(stringResource(R.string.catalogo_abrir_documento))
    }
    Button(
        onClick = {
            // Reabrir el diálogo tras un resultado anterior lo deja recién
            // abierto; una importación en curso no se reinicia (E7-T7).
            acciones.onImportarUrlReiniciar()
            onDialogo(DialogoCatalogo.ImportarUrl)
        },
        enabled = habilitado,
        modifier = Modifier.testTag(TAG_IMPORTAR_URL),
    ) {
        Text(stringResource(R.string.catalogo_importar_url))
    }
    Button(
        onClick = acciones.onImportar,
        enabled = habilitado,
        modifier = Modifier.testTag(TAG_IMPORTAR),
    ) {
        Text(stringResource(R.string.catalogo_importar))
    }
}

/**
 * Acción de Actualización manual de la Lista activa (E4-T6).
 *
 * Se separa de `Controles` para mantener esa composición dentro del límite de
 * longitud y para que el resumen de la última Actualización viva junto al
 * disparador que lo produce.
 */
@Composable
internal fun AccionActualizar(
    estado: CatalogoUiState,
    listaActiva: ListaResumen?,
    acciones: CatalogoAcciones,
) {
    Button(
        onClick = acciones.onActualizar,
        enabled = listaActiva != null && !estado.importando && !estado.actualizando,
        modifier = Modifier.testTag(TAG_ACTUALIZAR),
    ) {
        Text(stringResource(R.string.catalogo_actualizar))
    }
    estado.actualizacion?.let { resumen ->
        val error = resumen.error
        val texto =
            if (error != null) {
                stringResource(R.string.catalogo_actualizacion_error, error)
            } else {
                stringResource(
                    R.string.catalogo_actualizacion_ok,
                    resumen.nuevas,
                    resumen.actualizadas,
                    resumen.ausentes,
                    resumen.ambiguas,
                    resumen.observaciones,
                )
            }
        Text(
            text = texto,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag(TAG_RESULTADO_ACTUALIZACION),
        )
    }
}

/**
 * Acceso rápido de S11c: los últimos Canales reproducidos, en el orden
 * persistido `fecha DESC, canalId DESC`.
 *
 * Cada entrada abre el mismo diálogo de acciones que una fila del Catálogo, de
 * modo que el acceso rápido no crea una segunda ruta de interacción. Un Canal
 * sin nombre se presenta como «Sin nombre» (S14).
 */
@Composable
internal fun AccesoRapido(
    recientes: List<HistorialResumen>,
    onCanal: (HistorialResumen) -> Unit,
) {
    if (recientes.isEmpty()) return
    Text(
        text = stringResource(R.string.catalogo_acceso_rapido),
        style = MaterialTheme.typography.titleSmall,
    )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag(TAG_ACCESO_RAPIDO),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        recientes.forEachIndexed { indice, reciente ->
            // S17: tarjetas pequeñas con el texto completo en varias líneas,
            // sin recortar el nombre del Canal.
            val forma = RoundedCornerShape(10.dp)
            Surface(
                shape = forma,
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier =
                    Modifier
                        .widthIn(max = 132.dp)
                        .heightIn(min = 48.dp)
                        .clickable { onCanal(reciente) }
                        .testTag(PREFIJO_TAG_RECIENTE + indice),
            ) {
                Text(
                    text = reciente.nombre ?: stringResource(R.string.catalogo_sin_nombre),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/** Adapta una entrada del Historial al modelo que consume el diálogo de acciones. */
internal fun HistorialResumen.aCanalBusqueda(): CanalBusqueda =
    CanalBusqueda(
        id = canalId,
        nombre = nombre,
        esFavorito = esFavorito,
        estaOculto = estaOculto,
    )

@Suppress("LongMethod", "LongParameterList")
@Composable
private fun DialogoCatalogoActivo(
    dialogo: DialogoCatalogo?,
    acciones: CatalogoAcciones,
    listas: List<ListaResumen>,
    coleccionesUi: ColeccionesUiState,
    perfilesUi: PerfilesUiState,
    importacionUrl: ImportacionUrlUi?,
    importando: Boolean,
    onDialogo: (DialogoCatalogo?) -> Unit,
) {
    when (val actual = dialogo) {
        // Ronda 7 (S49): InformeImportacion se renderiza fuera de este `when`
        // (límite de complejidad de detekt); comparte rama con null.
        null, DialogoCatalogo.InformeImportacion -> Unit
        DialogoCatalogo.NuevaLista ->
            DialogoTexto(
                titulo = stringResource(R.string.catalogo_nueva_lista),
                etiqueta = stringResource(R.string.catalogo_nombre_lista),
                valorInicial = "",
                onGuardar = { nombre ->
                    acciones.onCrearLista(nombre)
                    onDialogo(null)
                },
                onCancelar = { onDialogo(null) },
            )
        is DialogoCatalogo.RenombrarLista ->
            DialogoTexto(
                titulo = stringResource(R.string.catalogo_renombrar_lista),
                etiqueta = stringResource(R.string.catalogo_nombre_lista),
                valorInicial = actual.lista.nombre,
                onGuardar = { nombre ->
                    acciones.onRenombrarLista(actual.lista.id, nombre)
                    onDialogo(null)
                },
                onCancelar = { onDialogo(null) },
            )
        is DialogoCatalogo.EliminarLista ->
            DialogoConfirmar(
                titulo = stringResource(R.string.catalogo_eliminar_lista),
                texto = stringResource(R.string.catalogo_confirmar_eliminar_lista, actual.lista.nombre),
                onConfirmar = {
                    acciones.onEliminarLista(actual.lista.id)
                    onDialogo(null)
                },
                onCancelar = { onDialogo(null) },
            )
        DialogoCatalogo.Colecciones ->
            DialogoColecciones(
                colecciones = coleccionesUi.colecciones,
                seleccionadaId = coleccionesUi.seleccionadaId,
                canales = coleccionesUi.canales,
                onSeleccionar = acciones.onSeleccionarColeccion,
                onNueva = { nombre ->
                    acciones.onCrearColeccion(nombre)
                },
                onRenombrar = { id, nombre ->
                    acciones.onRenombrarColeccion(id, nombre)
                },
                onEliminar = { id ->
                    acciones.onEliminarColeccion(id)
                },
                onSubir = { filaId -> acciones.onMoverCanalEnColeccion(filaId, -1) },
                onBajar = { filaId -> acciones.onMoverCanalEnColeccion(filaId, 1) },
                onQuitar = acciones.onQuitarCanalDeColeccion,
                onCerrar = { onDialogo(null) },
            )
        is DialogoCatalogo.AgregarAColeccion ->
            DialogoAgregarAColeccion(
                canal = actual.canal,
                colecciones = coleccionesUi.colecciones,
                onElegir = { coleccionId ->
                    acciones.onAgregarCanalAColeccion(coleccionId, actual.canal.id)
                    onDialogo(null)
                },
                onCancelar = { onDialogo(null) },
            )
        DialogoCatalogo.Perfiles ->
            DialogoPerfiles(
                perfiles = perfilesUi.perfiles,
                seleccionadoId = perfilesUi.seleccionadoId,
                listas = listas,
                listasDePerfil = perfilesUi.listas,
                onSeleccionar = acciones.onSeleccionarPerfil,
                onNueva = acciones.onCrearPerfil,
                onRenombrar = acciones.onRenombrarPerfil,
                onEliminar = acciones.onEliminarPerfil,
                onAsociar = acciones.onAsociarListaAPerfil,
                onDesasociar = acciones.onDesasociarListaDePerfil,
                onCerrar = { onDialogo(null) },
            )
        DialogoCatalogo.ImportarUrl ->
            DialogoImportarUrl(
                importacion = importacionUrl,
                importando = importando,
                onGuardar = { nombre, url -> acciones.onImportarUrl(nombre, url) },
                onCancelar = { onDialogo(null) },
                onCancelarImportacion = acciones.onImportarUrlCancelar,
            )
        DialogoCatalogo.NuevoCanal ->
            DialogoCanal(
                titulo = stringResource(R.string.catalogo_nuevo_canal),
                nombreInicial = "",
                urlInicial = "",
                onGuardar = { nombre, url ->
                    acciones.onCrearCanal(nombre, url)
                    onDialogo(null)
                },
                onCancelar = { onDialogo(null) },
            )
        is DialogoCatalogo.AccionesCanal ->
            DialogoAccionesCanal(
                canal = actual.canal,
                onReproducir = {
                    acciones.onReproducir(actual.canal.id)
                    onDialogo(null)
                },
                onFavorito = {
                    acciones.onAlternarFavorito(actual.canal.id)
                    onDialogo(null)
                },
                onOculto = {
                    acciones.onAlternarOculto(actual.canal.id)
                    onDialogo(null)
                },
                onEditar = { onDialogo(DialogoCatalogo.EditarCanal(actual.canal)) },
                onAgregarColeccion = { onDialogo(DialogoCatalogo.AgregarAColeccion(actual.canal)) },
                onSubir = {
                    acciones.onMoverCanal(actual.canal.id, -1)
                    onDialogo(null)
                },
                onBajar = {
                    acciones.onMoverCanal(actual.canal.id, 1)
                    onDialogo(null)
                },
                onEliminar = { onDialogo(DialogoCatalogo.EliminarCanal(actual.canal)) },
                onCerrar = { onDialogo(null) },
            )
        is DialogoCatalogo.EditarCanal ->
            DialogoTexto(
                titulo = stringResource(R.string.catalogo_editar),
                etiqueta = stringResource(R.string.catalogo_nombre_canal),
                valorInicial = actual.canal.nombre.orEmpty(),
                onGuardar = { nombre ->
                    acciones.onEditarNombreCanal(actual.canal.id, nombre.takeIf { it.isNotBlank() })
                    onDialogo(null)
                },
                onCancelar = { onDialogo(null) },
            )
        is DialogoCatalogo.EliminarCanal ->
            DialogoEliminarCanal(
                canal = actual.canal,
                acciones = acciones,
                onDialogo = onDialogo,
            )
        is DialogoCatalogo.Privacidad ->
            DialogoPrivacidadRama(
                dialogo = actual,
                acciones = acciones,
                onDialogo = onDialogo,
            )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SelectorLista(
    listas: List<ListaResumen>,
    listaActiva: ListaResumen?,
    onSeleccionar: (Long) -> Unit,
    onNueva: () -> Unit,
    onRenombrar: () -> Unit,
    onEliminar: () -> Unit,
) {
    var expandido by remember { mutableStateOf(false) }
    // H-02: el selector de lista se cortaba en ambos extremos a escala 2.0.
    // FlowRow envuelve el nombre de la lista y sus acciones sin recortar nada.
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            TextButton(
                onClick = { expandido = true },
                modifier = Modifier.testTag(TAG_LISTA_ACTIVA),
            ) {
                Text(
                    text =
                        listaActiva?.let {
                            stringResource(R.string.catalogo_lista_activa, it.nombre)
                        } ?: stringResource(R.string.catalogo_sin_lista),
                )
            }
            DropdownMenu(expanded = expandido, onDismissRequest = { expandido = false }) {
                listas.forEach { lista ->
                    DropdownMenuItem(
                        text = { Text(lista.nombre) },
                        onClick = {
                            onSeleccionar(lista.id)
                            expandido = false
                        },
                        modifier = Modifier.testTag(PREFIJO_TAG_LISTA + lista.id),
                    )
                }
            }
        }
        TextButton(
            onClick = onNueva,
            modifier = Modifier.testTag(TAG_NUEVA_LISTA),
        ) {
            Text(stringResource(R.string.catalogo_nueva_lista))
        }
        TextButton(
            onClick = onRenombrar,
            enabled = listaActiva != null,
            modifier = Modifier.testTag(TAG_RENOMBRAR_LISTA),
        ) {
            Text(stringResource(R.string.catalogo_renombrar_lista))
        }
        TextButton(
            onClick = onEliminar,
            enabled = listaActiva != null,
            modifier = Modifier.testTag(TAG_ELIMINAR_LISTA),
        ) {
            Text(stringResource(R.string.catalogo_eliminar_lista))
        }
    }
}

@Suppress("LongMethod", "LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogoColecciones(
    colecciones: List<ColeccionResumen>,
    seleccionadaId: Long?,
    canales: List<ColeccionCanalResumen>,
    onSeleccionar: (Long?) -> Unit,
    onNueva: (String) -> Unit,
    onRenombrar: (Long, String) -> Unit,
    onEliminar: (Long) -> Unit,
    onSubir: (Long) -> Unit,
    onBajar: (Long) -> Unit,
    onQuitar: (Long) -> Unit,
    onCerrar: () -> Unit,
) {
    val seleccionada = colecciones.firstOrNull { it.id == seleccionadaId }
    var mostrarNueva by remember { mutableStateOf(false) }
    var mostrarRenombrar by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(stringResource(R.string.catalogo_colecciones)) },
        text = {
            Column(
                modifier =
                    Modifier
                        .width(380.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(
                        onClick = { mostrarNueva = true },
                        modifier = Modifier.testTag(TAG_NUEVA_COLECCION),
                    ) {
                        Text(stringResource(R.string.catalogo_nueva_coleccion))
                    }
                    TextButton(
                        onClick = { mostrarRenombrar = true },
                        enabled = seleccionada != null,
                        modifier = Modifier.testTag(TAG_RENOMBRAR_COLECCION),
                    ) {
                        Text(stringResource(R.string.catalogo_renombrar_coleccion))
                    }
                    TextButton(
                        onClick = { seleccionada?.let { onEliminar(it.id) } },
                        enabled = seleccionada != null,
                        modifier = Modifier.testTag(TAG_ELIMINAR_COLECCION),
                    ) {
                        Text(stringResource(R.string.catalogo_eliminar_coleccion))
                    }
                }
                Box {
                    var expandido by remember { mutableStateOf(false) }
                    TextButton(
                        onClick = { expandido = true },
                        modifier = Modifier.testTag(TAG_COLECCION_ACTIVA),
                    ) {
                        Text(
                            seleccionada?.nombre
                                ?: stringResource(R.string.catalogo_sin_coleccion),
                        )
                    }
                    DropdownMenu(expanded = expandido, onDismissRequest = { expandido = false }) {
                        colecciones.forEach { coleccion ->
                            DropdownMenuItem(
                                text = { Text(coleccion.nombre) },
                                onClick = {
                                    onSeleccionar(coleccion.id)
                                    expandido = false
                                },
                                modifier = Modifier.testTag(PREFIJO_TAG_COLECCION + coleccion.id),
                            )
                        }
                    }
                }
                if (colecciones.isEmpty()) {
                    Text(stringResource(R.string.catalogo_sin_colecciones))
                } else if (seleccionada == null) {
                    Text(stringResource(R.string.catalogo_seleccionar_coleccion))
                } else {
                    Text(
                        text = stringResource(R.string.catalogo_canales_coleccion),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (canales.isEmpty()) {
                        Text(stringResource(R.string.catalogo_coleccion_vacia))
                    }
                    canales.forEach { fila ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = fila.nombre ?: stringResource(R.string.catalogo_sin_nombre),
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .testTag(PREFIJO_TAG_COLECCION_CANAL + fila.id),
                            )
                            TextButton(
                                onClick = { onSubir(fila.id) },
                                modifier = Modifier.testTag(TAG_COLECCION_CANAL_SUBIR + fila.id),
                            ) {
                                Text(stringResource(R.string.catalogo_subir))
                            }
                            TextButton(
                                onClick = { onBajar(fila.id) },
                                modifier = Modifier.testTag(TAG_COLECCION_CANAL_BAJAR + fila.id),
                            ) {
                                Text(stringResource(R.string.catalogo_bajar))
                            }
                            TextButton(
                                onClick = { onQuitar(fila.id) },
                                modifier = Modifier.testTag(TAG_COLECCION_CANAL_QUITAR + fila.id),
                            ) {
                                Text(stringResource(R.string.catalogo_quitar))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onCerrar,
                modifier = Modifier.testTag(TAG_ACCION_CERRAR),
            ) {
                Text(stringResource(R.string.catalogo_cerrar))
            }
        },
    )
    if (mostrarNueva) {
        DialogoTexto(
            titulo = stringResource(R.string.catalogo_nueva_coleccion),
            etiqueta = stringResource(R.string.catalogo_nombre_coleccion),
            valorInicial = "",
            onGuardar = { nombre ->
                onNueva(nombre)
                mostrarNueva = false
            },
            onCancelar = { mostrarNueva = false },
        )
    }
    if (mostrarRenombrar && seleccionada != null) {
        DialogoTexto(
            titulo = stringResource(R.string.catalogo_renombrar_coleccion),
            etiqueta = stringResource(R.string.catalogo_nombre_coleccion),
            valorInicial = seleccionada.nombre,
            onGuardar = { nombre ->
                onRenombrar(seleccionada.id, nombre)
                mostrarRenombrar = false
            },
            onCancelar = { mostrarRenombrar = false },
        )
    }
}

@Suppress("LongMethod", "LongParameterList")
@Composable
private fun DialogoAgregarAColeccion(
    canal: CanalBusqueda,
    colecciones: List<ColeccionResumen>,
    onElegir: (Long) -> Unit,
    onCancelar: () -> Unit,
) {
    val nombre = canal.nombre ?: stringResource(R.string.catalogo_sin_nombre)
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(stringResource(R.string.catalogo_agregar_coleccion_titulo, nombre)) },
        text = {
            Column(
                modifier = Modifier.width(320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (colecciones.isEmpty()) {
                    Text(stringResource(R.string.catalogo_sin_colecciones))
                }
                colecciones.forEach { coleccion ->
                    TextButton(
                        onClick = { onElegir(coleccion.id) },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag(TAG_AGREGAR_A_COLECCION + coleccion.id),
                    ) {
                        Text(coleccion.nombre)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onCancelar,
                modifier = Modifier.testTag(TAG_DIALOGO_CANCELAR),
            ) {
                Text(stringResource(R.string.catalogo_cancelar))
            }
        },
    )
}

@Suppress("LongMethod", "LongParameterList")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogoPerfiles(
    perfiles: List<PerfilResumen>,
    seleccionadoId: Long?,
    listas: List<ListaResumen>,
    listasDePerfil: List<Long>,
    onSeleccionar: (Long?) -> Unit,
    onNueva: (String) -> Unit,
    onRenombrar: (Long, String) -> Unit,
    onEliminar: (Long) -> Unit,
    onAsociar: (Long, Long) -> Unit,
    onDesasociar: (Long, Long) -> Unit,
    onCerrar: () -> Unit,
) {
    val seleccionado = perfiles.firstOrNull { it.id == seleccionadoId }
    var mostrarNuevo by remember { mutableStateOf(false) }
    var mostrarRenombrar by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(stringResource(R.string.catalogo_perfiles)) },
        text = {
            Column(
                modifier =
                    Modifier
                        .width(380.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(
                        onClick = { mostrarNuevo = true },
                        modifier = Modifier.testTag(TAG_NUEVO_PERFIL),
                    ) {
                        Text(stringResource(R.string.catalogo_nuevo_perfil))
                    }
                    TextButton(
                        onClick = { mostrarRenombrar = true },
                        enabled = seleccionado != null,
                        modifier = Modifier.testTag(TAG_RENOMBRAR_PERFIL),
                    ) {
                        Text(stringResource(R.string.catalogo_renombrar_perfil))
                    }
                    TextButton(
                        onClick = { seleccionado?.let { onEliminar(it.id) } },
                        enabled = seleccionado != null,
                        modifier = Modifier.testTag(TAG_ELIMINAR_PERFIL),
                    ) {
                        Text(stringResource(R.string.catalogo_eliminar_perfil))
                    }
                }
                Box {
                    var expandido by remember { mutableStateOf(false) }
                    TextButton(
                        onClick = { expandido = true },
                        modifier = Modifier.testTag(TAG_PERFIL_ACTIVO),
                    ) {
                        Text(
                            seleccionado?.nombre
                                ?: stringResource(R.string.catalogo_sin_perfil),
                        )
                    }
                    DropdownMenu(expanded = expandido, onDismissRequest = { expandido = false }) {
                        perfiles.forEach { perfil ->
                            DropdownMenuItem(
                                text = { Text(perfil.nombre) },
                                onClick = {
                                    onSeleccionar(perfil.id)
                                    expandido = false
                                },
                                modifier = Modifier.testTag(PREFIJO_TAG_PERFIL + perfil.id),
                            )
                        }
                    }
                }
                if (perfiles.isEmpty()) {
                    Text(stringResource(R.string.catalogo_sin_perfiles))
                } else if (seleccionado == null) {
                    Text(stringResource(R.string.catalogo_seleccionar_perfil))
                } else {
                    Text(
                        text = stringResource(R.string.catalogo_listas_perfil),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (listas.isEmpty()) {
                        Text(stringResource(R.string.catalogo_sin_listas))
                    }
                    listas.forEach { lista ->
                        val asociada = listasDePerfil.contains(lista.id)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = asociada,
                                onCheckedChange = { marcada ->
                                    if (marcada) {
                                        onAsociar(seleccionado.id, lista.id)
                                    } else {
                                        onDesasociar(seleccionado.id, lista.id)
                                    }
                                },
                                modifier = Modifier.testTag(PREFIJO_TAG_PERFIL_LISTA + lista.id),
                            )
                            Text(lista.nombre)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onCerrar,
                modifier = Modifier.testTag(TAG_ACCION_CERRAR),
            ) {
                Text(stringResource(R.string.catalogo_cerrar))
            }
        },
    )
    if (mostrarNuevo) {
        DialogoTexto(
            titulo = stringResource(R.string.catalogo_nuevo_perfil),
            etiqueta = stringResource(R.string.catalogo_nombre_perfil),
            valorInicial = "",
            onGuardar = { nombre ->
                onNueva(nombre)
                mostrarNuevo = false
            },
            onCancelar = { mostrarNuevo = false },
        )
    }
    if (mostrarRenombrar && seleccionado != null) {
        DialogoTexto(
            titulo = stringResource(R.string.catalogo_renombrar_perfil),
            etiqueta = stringResource(R.string.catalogo_nombre_perfil),
            valorInicial = seleccionado.nombre,
            onGuardar = { nombre ->
                onRenombrar(seleccionado.id, nombre)
                mostrarRenombrar = false
            },
            onCancelar = { mostrarRenombrar = false },
        )
    }
}

@Composable
private fun DialogoTexto(
    titulo: String,
    etiqueta: String,
    valorInicial: String,
    onGuardar: (String) -> Unit,
    onCancelar: () -> Unit,
) {
    var valor by remember(valorInicial) { mutableStateOf(valorInicial) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = {
            OutlinedTextField(
                value = valor,
                onValueChange = { valor = it },
                label = { Text(etiqueta) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag(TAG_DIALOGO_NOMBRE),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onGuardar(valor) },
                enabled = valor.isNotBlank(),
                modifier = Modifier.testTag(TAG_DIALOGO_GUARDAR),
            ) {
                Text(stringResource(R.string.catalogo_guardar))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancelar,
                modifier = Modifier.testTag(TAG_DIALOGO_CANCELAR),
            ) {
                Text(stringResource(R.string.catalogo_cancelar))
            }
        },
    )
}

@Composable
private fun DialogoCanal(
    titulo: String,
    nombreInicial: String,
    urlInicial: String,
    onGuardar: (String?, String) -> Unit,
    onCancelar: () -> Unit,
) {
    var nombre by remember(nombreInicial) { mutableStateOf(nombreInicial) }
    var url by remember(urlInicial) { mutableStateOf(urlInicial) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text(stringResource(R.string.catalogo_nombre_canal)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag(TAG_DIALOGO_NOMBRE),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(R.string.catalogo_url_canal)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag(TAG_DIALOGO_URL),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onGuardar(nombre.takeIf { it.isNotBlank() }, url) },
                enabled = url.isNotBlank(),
                modifier = Modifier.testTag(TAG_DIALOGO_GUARDAR),
            ) {
                Text(stringResource(R.string.catalogo_guardar))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancelar,
                modifier = Modifier.testTag(TAG_DIALOGO_CANCELAR),
            ) {
                Text(stringResource(R.string.catalogo_cancelar))
            }
        },
    )
}

@Composable
private fun DialogoConfirmar(
    titulo: String,
    texto: String,
    etiquetaConfirmar: String = stringResource(R.string.catalogo_eliminar),
    tagConfirmar: String = TAG_CONFIRMAR_ELIMINAR,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = {
            TextButton(
                onClick = onConfirmar,
                modifier = Modifier.testTag(tagConfirmar),
            ) {
                Text(etiquetaConfirmar)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancelar,
                modifier = Modifier.testTag(TAG_DIALOGO_CANCELAR),
            ) {
                Text(stringResource(R.string.catalogo_cancelar))
            }
        },
    )
}

/**
 * Confirmación de borrado de un Canal: el nombre sin texto se presenta como
 * «Sin nombre» (S14).
 */
@Composable
private fun DialogoEliminarCanal(
    canal: CanalBusqueda,
    acciones: CatalogoAcciones,
    onDialogo: (DialogoCatalogo?) -> Unit,
) {
    DialogoConfirmar(
        titulo = stringResource(R.string.catalogo_eliminar),
        texto =
            stringResource(
                R.string.catalogo_confirmar_eliminar_canal,
                canal.nombre ?: stringResource(R.string.catalogo_sin_nombre),
            ),
        onConfirmar = {
            acciones.onEliminarCanal(canal.id)
            onDialogo(null)
        },
        onCancelar = { onDialogo(null) },
    )
}

/**
 * Rama de Privacidad de S47: sin confirmación muestra el menú con los dos
 * borrados; con confirmación pide la confirmación del borrado elegido. Cada
 * acción ejecuta su borrado y conserva la otra tabla (S47a/S47b).
 */
@Composable
private fun DialogoPrivacidadRama(
    dialogo: DialogoCatalogo.Privacidad,
    acciones: CatalogoAcciones,
    onDialogo: (DialogoCatalogo?) -> Unit,
) {
    val confirmar = dialogo.confirmarHistorial
    if (confirmar == null) {
        DialogoPrivacidad(
            onBorrarHistorial = { onDialogo(DialogoCatalogo.Privacidad(confirmarHistorial = true)) },
            onBorrarFavoritos = { onDialogo(DialogoCatalogo.Privacidad(confirmarHistorial = false)) },
            onCancelar = { onDialogo(null) },
        )
    } else {
        val titulo =
            if (confirmar) {
                R.string.catalogo_confirmar_historial_titulo
            } else {
                R.string.catalogo_confirmar_favoritos_titulo
            }
        val texto =
            if (confirmar) {
                R.string.catalogo_confirmar_historial_texto
            } else {
                R.string.catalogo_confirmar_favoritos_texto
            }
        DialogoConfirmar(
            titulo = stringResource(titulo),
            texto = stringResource(texto),
            etiquetaConfirmar = stringResource(R.string.catalogo_borrar),
            tagConfirmar = TAG_CONFIRMAR_BORRAR,
            onConfirmar = {
                if (confirmar) {
                    acciones.onBorrarHistorial()
                } else {
                    acciones.onBorrarFavoritos()
                }
                onDialogo(null)
            },
            onCancelar = { onDialogo(null) },
        )
    }
}

/**
 * Diálogo de Privacidad de S47: dos borrados independientes con conservación
 * cruzada. Abrirlo no borra nada; cada acción pide su propia confirmación.
 */
@Composable
private fun DialogoPrivacidad(
    onBorrarHistorial: () -> Unit,
    onBorrarFavoritos: () -> Unit,
    onCancelar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(stringResource(R.string.catalogo_privacidad_titulo)) },
        text = { Text(stringResource(R.string.catalogo_privacidad_texto)) },
        confirmButton = {
            Column {
                TextButton(
                    onClick = onBorrarHistorial,
                    modifier = Modifier.testTag(TAG_BORRAR_HISTORIAL),
                ) {
                    Text(stringResource(R.string.catalogo_borrar_historial))
                }
                TextButton(
                    onClick = onBorrarFavoritos,
                    modifier = Modifier.testTag(TAG_BORRAR_FAVORITOS),
                ) {
                    Text(stringResource(R.string.catalogo_borrar_favoritos))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancelar,
                modifier = Modifier.testTag(TAG_DIALOGO_CANCELAR),
            ) {
                Text(stringResource(R.string.catalogo_cancelar))
            }
        },
    )
}

@Composable
private fun DialogoAccionesCanal(
    canal: CanalBusqueda,
    onReproducir: () -> Unit,
    onFavorito: () -> Unit,
    onOculto: () -> Unit,
    onEditar: () -> Unit,
    onAgregarColeccion: () -> Unit,
    onSubir: () -> Unit,
    onBajar: () -> Unit,
    onEliminar: () -> Unit,
    onCerrar: () -> Unit,
) {
    val nombre = canal.nombre ?: stringResource(R.string.catalogo_sin_nombre)
    // En TV el diálogo no toma foco por sí solo y la pantalla queda sin foco
    // visible al cambiar de superficie; la primera acción (Reproducir) lo
    // toma al componerse, con el mismo patrón del foco inicial del catálogo
    // y del reproductor (E7-T1).
    val enfoqueReproducir = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(stringResource(R.string.catalogo_acciones_canal, nombre)) },
        text = {
            Column(
                modifier = Modifier.width(320.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LaunchedEffect(Unit) { enfoqueReproducir.requestFocus() }
                TextButton(
                    onClick = onReproducir,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .focusRequester(enfoqueReproducir)
                            .testTag(TAG_ACCION_REPRODUCIR),
                ) {
                    Text(stringResource(R.string.catalogo_reproducir))
                }
                TextButton(
                    onClick = onFavorito,
                    modifier = Modifier.fillMaxWidth().testTag(TAG_ACCION_FAVORITO),
                ) {
                    Text(
                        stringResource(
                            if (canal.esFavorito) R.string.catalogo_quitar_favorito else R.string.catalogo_favorito,
                        ),
                    )
                }
                TextButton(
                    onClick = onOculto,
                    modifier = Modifier.fillMaxWidth().testTag(TAG_ACCION_OCULTO),
                ) {
                    Text(
                        stringResource(
                            if (canal.estaOculto) R.string.catalogo_mostrar else R.string.catalogo_ocultar,
                        ),
                    )
                }
                TextButton(
                    onClick = onEditar,
                    modifier = Modifier.fillMaxWidth().testTag(TAG_ACCION_EDITAR),
                ) {
                    Text(stringResource(R.string.catalogo_editar))
                }
                TextButton(
                    onClick = onAgregarColeccion,
                    modifier = Modifier.fillMaxWidth().testTag(TAG_ACCION_AGREGAR_COLECCION),
                ) {
                    Text(stringResource(R.string.catalogo_agregar_coleccion))
                }
                TextButton(
                    onClick = onSubir,
                    modifier = Modifier.fillMaxWidth().testTag(TAG_ACCION_SUBIR),
                ) {
                    Text(stringResource(R.string.catalogo_subir))
                }
                TextButton(
                    onClick = onBajar,
                    modifier = Modifier.fillMaxWidth().testTag(TAG_ACCION_BAJAR),
                ) {
                    Text(stringResource(R.string.catalogo_bajar))
                }
                TextButton(
                    onClick = onEliminar,
                    modifier = Modifier.fillMaxWidth().testTag(TAG_ACCION_ELIMINAR),
                ) {
                    Text(stringResource(R.string.catalogo_eliminar))
                }
                TextButton(
                    onClick = onCerrar,
                    modifier = Modifier.fillMaxWidth().testTag(TAG_ACCION_CERRAR),
                ) {
                    Text(stringResource(R.string.catalogo_cerrar))
                }
            }
        },
        confirmButton = {},
        modifier = Modifier.testTag(TAG_ACCIONES_CANAL),
    )
}

/** Diálogo abierto en la pantalla de catálogo. */
internal sealed interface DialogoCatalogo {
    data object NuevaLista : DialogoCatalogo

    data class RenombrarLista(val lista: ListaResumen) : DialogoCatalogo

    data class EliminarLista(val lista: ListaResumen) : DialogoCatalogo

    data object Colecciones : DialogoCatalogo

    data class AgregarAColeccion(val canal: CanalBusqueda) : DialogoCatalogo

    data object Perfiles : DialogoCatalogo

    data object ImportarUrl : DialogoCatalogo

    /** Ronda 7 (S49): informe de la última importación, disponible tras cerrar el diálogo. */
    data object InformeImportacion : DialogoCatalogo

    data object NuevoCanal : DialogoCatalogo

    /**
     * S47: diálogo de Privacidad con los dos borrados independientes.
     * `confirmarHistorial` nulo muestra el menú de borrado; no nulo pide la
     * confirmación del borrado correspondiente (S47a o S47b).
     */
    data class Privacidad(val confirmarHistorial: Boolean? = null) : DialogoCatalogo

    data class AccionesCanal(val canal: CanalBusqueda) : DialogoCatalogo

    data class EditarCanal(val canal: CanalBusqueda) : DialogoCatalogo

    data class EliminarCanal(val canal: CanalBusqueda) : DialogoCatalogo
}

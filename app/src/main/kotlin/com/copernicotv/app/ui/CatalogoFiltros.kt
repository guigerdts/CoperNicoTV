package com.copernicotv.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.copernicotv.app.R
import com.copernicotv.app.data.CriteriosBusqueda
import com.copernicotv.app.data.GrupoOpcion
import com.copernicotv.core.orden.DireccionOrden
import com.copernicotv.core.orden.ModoOrden

/** Sufijo de la opción «todos» dentro de un selector de filtro. */
private const val OPCION_TODOS = "todos"

/**
 * Filtros del catálogo (S4/S12): País, Categoría y Favoritos en una sola fila
 * sin huecos; el orden y la visibilidad de ocultos viven en un menú.
 */
@Composable
internal fun FiltrosYOrden(
    criterios: CriteriosBusqueda,
    grupos: List<GrupoOpcion>,
    paises: List<String>,
    onGrupo: (Long?) -> Unit,
    onPais: (String?) -> Unit,
    onFavoritos: () -> Unit,
    onMostrarOcultos: () -> Unit,
    onModo: (ModoOrden) -> Unit,
    onDireccion: () -> Unit,
    mostrarFavoritos: Boolean = true,
) {
    val grupoSeleccionado = grupos.firstOrNull { it.id == criterios.grupoId }?.nombre
    val etiquetaPais =
        criterios.pais?.let { stringResource(R.string.catalogo_pais_opcion, it) }
            ?: stringResource(R.string.catalogo_pais_todos)
    val etiquetaCategoria =
        grupoSeleccionado?.let { stringResource(R.string.catalogo_categoria_opcion, it) }
            ?: stringResource(R.string.catalogo_categoria_todas)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // S12: los tres filtros comparten una fila en todos los anchos y los
        // textos pueden ocupar varias líneas sin recortarse.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                SelectorFiltroDesplegable(
                    etiqueta = etiquetaPais,
                    etiquetaTodos = stringResource(R.string.catalogo_todos_los_paises),
                    seleccionado = criterios.pais != null,
                    opciones = paises.map { pais -> pais to pais },
                    tag = TAG_FILTRO_PAIS,
                    prefijoTagOpcion = PREFIJO_TAG_PAIS,
                    onTodos = { onPais(null) },
                    onOpcion = onPais,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                SelectorFiltroDesplegable(
                    etiqueta = etiquetaCategoria,
                    etiquetaTodos = stringResource(R.string.catalogo_todas_las_categorias),
                    seleccionado = criterios.grupoId != null,
                    opciones = grupos.map { grupo -> grupo.id.toString() to grupo.nombre },
                    tag = TAG_FILTRO_CATEGORIA,
                    prefijoTagOpcion = PREFIJO_TAG_GRUPO,
                    onTodos = { onGrupo(null) },
                    onOpcion = { id -> onGrupo(id.toLongOrNull()) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (mostrarFavoritos) {
                Box(modifier = Modifier.weight(1f)) {
                    FilterChip(
                        selected = criterios.soloFavoritos,
                        onClick = onFavoritos,
                        label = {
                            Text(
                                text = stringResource(R.string.catalogo_favoritos),
                                textAlign = TextAlign.Center,
                            )
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag(TAG_FILTRO_FAVORITOS),
                    )
                }
            }
        }
        MenuOrden(
            modo = criterios.modo,
            direccion = criterios.direccion,
            mostrarOcultos = criterios.mostrarOcultos,
            onModo = onModo,
            onDireccion = onDireccion,
            onMostrarOcultos = onMostrarOcultos,
        )
    }
}

/**
 * Selector desplegable enfocable con D-pad: `Centro` abre el menú y cada
 * opción es un `DropdownMenuItem` enfocable por sí mismo.
 */
@Composable
internal fun SelectorFiltroDesplegable(
    etiqueta: String,
    etiquetaTodos: String,
    seleccionado: Boolean,
    opciones: List<Pair<String, String>>,
    tag: String,
    prefijoTagOpcion: String,
    onTodos: () -> Unit,
    onOpcion: (String) -> Unit,
    modifier: Modifier = Modifier,
    tagTodos: String = prefijoTagOpcion + OPCION_TODOS,
) {
    var expandido by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = seleccionado,
            onClick = { expandido = true },
            label = { Text(etiqueta) },
            modifier = modifier.heightIn(min = 48.dp).testTag(tag),
        )
        DropdownMenu(expanded = expandido, onDismissRequest = { expandido = false }) {
            DropdownMenuItem(
                text = { Text(etiquetaTodos) },
                onClick = {
                    onTodos()
                    expandido = false
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag(tagTodos),
            )
            opciones.forEach { (id, texto) ->
                DropdownMenuItem(
                    text = { Text(texto) },
                    onClick = {
                        onOpcion(id)
                        expandido = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag(prefijoTagOpcion + id),
                )
            }
        }
    }
}

/** Menú único con modo de orden, dirección y mostrar ocultos (S12). */
@Composable
private fun MenuOrden(
    modo: ModoOrden,
    direccion: DireccionOrden,
    mostrarOcultos: Boolean,
    onModo: (ModoOrden) -> Unit,
    onDireccion: () -> Unit,
    onMostrarOcultos: () -> Unit,
) {
    var expandido by remember { mutableStateOf(false) }
    val etiquetaDireccion =
        stringResource(
            if (direccion == DireccionOrden.ASCENDENTE) {
                R.string.catalogo_ascendente
            } else {
                R.string.catalogo_descendente
            },
        )
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expandido = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(TAG_MENU_ORDEN),
        ) {
            Text(
                text =
                    stringResource(
                        R.string.catalogo_orden_resumen,
                        stringResource(textoModo(modo)),
                        etiquetaDireccion,
                    ),
                textAlign = TextAlign.Center,
            )
        }
        DropdownMenu(expanded = expandido, onDismissRequest = { expandido = false }) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp).testTag(TAG_MODO),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ModoOrden.entries.forEach { opcion ->
                    FilterChip(
                        selected = modo == opcion,
                        onClick = { onModo(opcion) },
                        label = { Text(stringResource(textoModo(opcion))) },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag(PREFIJO_TAG_MODO_OPCION + opcion.codigo),
                    )
                }
                FilterChip(
                    selected = mostrarOcultos,
                    onClick = onMostrarOcultos,
                    label = { Text(stringResource(R.string.catalogo_mostrar_ocultos)) },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(TAG_FILTRO_OCULTOS),
                )
                TextButton(
                    onClick = onDireccion,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(TAG_DIRECCION),
                ) {
                    Text(text = etiquetaDireccion)
                }
            }
        }
    }
}

private fun textoModo(modo: ModoOrden): Int =
    when (modo) {
        ModoOrden.MANUAL -> R.string.catalogo_modo_manual
        ModoOrden.NOMBRE -> R.string.catalogo_modo_nombre
        ModoOrden.GRUPO -> R.string.catalogo_modo_grupo
        ModoOrden.RECIENTES -> R.string.catalogo_modo_recientes
    }

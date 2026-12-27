package com.copernicotv.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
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
import com.copernicotv.app.data.CriteriosBusqueda
import com.copernicotv.app.data.GrupoOpcion
import com.copernicotv.core.orden.DireccionOrden
import com.copernicotv.core.orden.ModoOrden

/** Sufijo de la opción «todos» dentro de un selector de filtro. */
private const val OPCION_TODOS = "todos"

@OptIn(ExperimentalLayoutApi::class)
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
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // S4: País y Categoría comparten una sola fila en todos los anchos.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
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
                )
            }
        }
        // H-02: el resto de filtros se reparte en varias líneas y ninguno se
        // recorta a escala 2.0.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (mostrarFavoritos) {
                FilterChip(
                    selected = criterios.soloFavoritos,
                    onClick = onFavoritos,
                    label = { Text(stringResource(R.string.catalogo_favoritos)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_FILTRO_FAVORITOS),
                )
            }
            FilterChip(
                selected = criterios.mostrarOcultos,
                onClick = onMostrarOcultos,
                label = { Text(stringResource(R.string.catalogo_mostrar_ocultos)) },
                modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_FILTRO_OCULTOS),
            )
            SelectorOrden(
                modo = criterios.modo,
                direccion = criterios.direccion,
                onModo = onModo,
                onDireccion = onDireccion,
            )
        }
    }
}

/**
 * Selector desplegable enfocable con D-pad: `Centro` abre el menú y cada
 * opción es un `DropdownMenuItem` enfocable por sí mismo.
 */
@Composable
private fun SelectorFiltroDesplegable(
    etiqueta: String,
    etiquetaTodos: String,
    seleccionado: Boolean,
    opciones: List<Pair<String, String>>,
    tag: String,
    prefijoTagOpcion: String,
    onTodos: () -> Unit,
    onOpcion: (String) -> Unit,
) {
    var expandido by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = seleccionado,
            onClick = { expandido = true },
            label = { Text(etiqueta) },
            modifier = Modifier.heightIn(min = 48.dp).testTag(tag),
        )
        DropdownMenu(expanded = expandido, onDismissRequest = { expandido = false }) {
            DropdownMenuItem(
                text = { Text(etiquetaTodos) },
                onClick = {
                    onTodos()
                    expandido = false
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag(prefijoTagOpcion + OPCION_TODOS),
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

@Composable
private fun SelectorOrden(
    modo: ModoOrden,
    direccion: DireccionOrden,
    onModo: (ModoOrden) -> Unit,
    onDireccion: () -> Unit,
) {
    Row(
        modifier = Modifier.testTag(TAG_MODO),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModoOrden.entries.forEach { opcion ->
            FilterChip(
                selected = modo == opcion,
                onClick = { onModo(opcion) },
                label = { Text(stringResource(textoModo(opcion))) },
                modifier = Modifier.testTag(PREFIJO_TAG_MODO_OPCION + opcion.codigo),
            )
        }
        TextButton(
            onClick = onDireccion,
            modifier = Modifier.testTag(TAG_DIRECCION),
        ) {
            Text(
                text =
                    stringResource(
                        if (direccion == DireccionOrden.ASCENDENTE) {
                            R.string.catalogo_ascendente
                        } else {
                            R.string.catalogo_descendente
                        },
                    ),
            )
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

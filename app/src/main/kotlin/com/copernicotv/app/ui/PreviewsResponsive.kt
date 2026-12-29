package com.copernicotv.app.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.copernicotv.app.data.CanalBusqueda
import com.copernicotv.app.data.CanalCuadricula
import com.copernicotv.app.data.CanalGuia
import com.copernicotv.app.data.CriteriosBusqueda
import com.copernicotv.app.data.GrupoOpcion
import com.copernicotv.app.data.ProgramaActual
import com.copernicotv.app.data.ProgramaGuia
import com.copernicotv.core.orden.DireccionOrden
import com.copernicotv.core.orden.ModoOrden
import java.time.Instant
import java.time.LocalDate

/**
 * Previews responsivos (S13): teléfono vertical y horizontal, tableta, TV y
 * letra grande para comprobar que ningún texto se corta y las medidas se
 * adaptan sin abrir un emulador.
 */
private val DIA_PREVIEW: LocalDate = LocalDate.of(2026, 12, 28)
private val AHORA_PREVIEW: Instant = Instant.parse("2026-12-28T14:30:00Z")

private val CRITERIOS_PREVIEW: CriteriosBusqueda =
    CriteriosBusqueda(
        pais = "Argentina",
        grupoId = 1L,
        soloFavoritos = true,
        modo = ModoOrden.NOMBRE,
        direccion = DireccionOrden.DESCENDENTE,
        mostrarOcultos = true,
    )
private val GRUPOS_PREVIEW: List<GrupoOpcion> =
    listOf(GrupoOpcion(1L, "Deportes"), GrupoOpcion(2L, "Noticias"))
private val PAISES_PREVIEW: List<String> = listOf("Argentina", "México")

private fun canalPreview(grupoNombre: String? = null): CanalBusqueda =
    CanalBusqueda(
        id = 1L,
        nombre = "Canal Demo con nombre largo",
        esFavorito = true,
        estaOculto = false,
        grupoNombre = grupoNombre,
    ).apply {
        programaActual =
            ProgramaActual(
                titulo = "Programa actual con un título largo",
                inicio = AHORA_PREVIEW.minusSeconds(1_800),
                fin = AHORA_PREVIEW.plusSeconds(1_800),
            )
    }

private fun programasPreview(canalId: Long): List<ProgramaGuia> =
    listOf(
        ProgramaGuia(
            id = canalId * 10 + 1,
            canalId = canalId,
            channelIdTexto = "canal-$canalId",
            titulo = "Aviso",
            inicio = Instant.parse("2026-12-28T12:00:00Z"),
            fin = Instant.parse("2026-12-28T12:10:00Z"),
            descripcion = null,
        ),
        ProgramaGuia(
            id = canalId * 10 + 2,
            canalId = canalId,
            channelIdTexto = "canal-$canalId",
            titulo = "Noticiero del mediodía con un título largo para probar el corte",
            inicio = Instant.parse("2026-12-28T12:10:00Z"),
            fin = Instant.parse("2026-12-28T14:00:00Z"),
            descripcion = null,
        ),
        ProgramaGuia(
            id = canalId * 10 + 3,
            canalId = canalId,
            channelIdTexto = "canal-$canalId",
            titulo = "Partido",
            inicio = Instant.parse("2026-12-28T14:00:00Z"),
            fin = Instant.parse("2026-12-28T16:00:00Z"),
            descripcion = null,
        ),
    )

private fun filaCuadriculaPreview(
    canalId: Long,
    nombre: String,
): CanalCuadricula =
    CanalCuadricula(
        canal =
            CanalGuia(
                canalId = canalId,
                nombre = nombre,
                channelIdTexto = "canal-$canalId",
                fuenteGuiaId = 1L,
                generacionId = 1L,
            ),
        categoria = "Deportes",
        favorito = canalId == 1L,
        programas = programasPreview(canalId),
    )

private fun cuadriculaPreview(): GuiaUiState =
    GuiaUiState(
        cargando = false,
        diaSeleccionado = DIA_PREVIEW,
        cuadricula =
            listOf(
                filaCuadriculaPreview(1L, "Canal Uno"),
                filaCuadriculaPreview(2L, "Canal Dos"),
            ),
    )

private val ACCIONES_CUADRICULA_PREVIEW: CuadriculaAcciones =
    CuadriculaAcciones(
        onDiaAnterior = {},
        onDiaSiguiente = {},
        onIrAhora = {},
        onSeleccionarCategoria = {},
        onAlternarSoloFavoritos = {},
    )

private val ACCIONES_CATALOGO_PREVIEW: CatalogoAcciones =
    CatalogoAcciones(
        onImportar = {},
        onAbrirDocumento = {},
        onImportarUrl = { _, _ -> },
        onImportarUrlReiniciar = {},
        onImportarUrlCancelar = {},
        onActualizar = {},
        onTexto = { _ -> },
        onGrupo = { _ -> },
        onPais = { _ -> },
        onFavoritos = {},
        onLimpiar = {},
        onMostrarOcultos = {},
        onSeleccionarLista = { _ -> },
        onCrearLista = { _ -> },
        onRenombrarLista = { _, _ -> },
        onEliminarLista = { _ -> },
        onCrearCanal = { _, _ -> },
        onEditarNombreCanal = { _, _ -> },
        onEliminarCanal = { _ -> },
        onReproducir = { _ -> },
        onAlternarFavorito = { _ -> },
        onAlternarOculto = { _ -> },
        onMoverCanal = { _, _ -> },
        onModo = { _ -> },
        onDireccion = {},
        onSeleccionarColeccion = { _ -> },
        onCrearColeccion = { _ -> },
        onRenombrarColeccion = { _, _ -> },
        onEliminarColeccion = { _ -> },
        onAgregarCanalAColeccion = { _, _ -> },
        onQuitarCanalDeColeccion = { _ -> },
        onMoverCanalEnColeccion = { _, _ -> },
        onSeleccionarPerfil = { _ -> },
        onCrearPerfil = { _ -> },
        onRenombrarPerfil = { _, _ -> },
        onEliminarPerfil = { _ -> },
        onAsociarListaAPerfil = { _, _ -> },
        onDesasociarListaDePerfil = { _, _ -> },
        onAbrirFuentes = {},
        onAbrirGuia = {},
        onAbrirAjustes = {},
        onAlternarTema = {},
        onBorrarHistorial = {},
        onBorrarFavoritos = {},
    )

@Composable
private fun VistaCuadriculaPreview(esTv: Boolean) {
    CoperNicoTheme(esTv = esTv) {
        Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            CuadriculaHoraria(
                estado = cuadriculaPreview(),
                ahora = AHORA_PREVIEW,
                acciones = ACCIONES_CUADRICULA_PREVIEW,
                logoSolicitado = { null },
                onAbrirCanal = {},
                onAbrirDetalle = {},
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun VistaFiltrosPreview() {
    CoperNicoTheme(esTv = false) {
        Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            FiltrosYOrden(
                criterios = CRITERIOS_PREVIEW,
                grupos = GRUPOS_PREVIEW,
                paises = PAISES_PREVIEW,
                onGrupo = {},
                onPais = {},
                onFavoritos = {},
                onMostrarOcultos = {},
                onModo = {},
                onDireccion = {},
            )
        }
    }
}

@Composable
private fun VistaTarjetaPreview(esTv: Boolean) {
    CoperNicoTheme(esTv = esTv) {
        Box(modifier = Modifier.padding(12.dp)) {
            TarjetaCanal(
                canal = canalPreview(),
                indice = 0,
                esTv = esTv,
                logoSolicitado = { null },
                ahoraMs = AHORA_PREVIEW.toEpochMilli(),
                focoSolicitado = false,
                onReproducir = {},
                onAcciones = {},
            )
        }
    }
}

@Composable
private fun VistaTarjetaPosterPreview() {
    CoperNicoTheme(esTv = false) {
        Box(modifier = Modifier.padding(12.dp)) {
            TarjetaCanalPoster(
                canal = canalPreview(grupoNombre = "⭐ TELESERIES"),
                indice = 0,
                logoSolicitado = { null },
                focoSolicitado = false,
                onReproducir = {},
                onAcciones = {},
            )
        }
    }
}

@Composable
private fun VistaShellPreview(
    pestana: PestanaInicio,
    esTv: Boolean,
) {
    CoperNicoTheme(esTv = esTv) {
        ShellInicio(
            pestana = pestana,
            esTv = esTv,
            criterios = CriteriosBusqueda(texto = "canal"),
            acciones = ACCIONES_CATALOGO_PREVIEW,
            onPestana = {},
        ) {
            Text("Contenido de ${pestana.name}")
        }
    }
}

@Preview(name = "Guía · Teléfono vertical", widthDp = 360, heightDp = 640, showBackground = true)
@Composable
internal fun PreviewGuiaTelefonoVertical() {
    VistaCuadriculaPreview(esTv = false)
}

@Preview(name = "Guía · Teléfono horizontal", widthDp = 720, heightDp = 360, showBackground = true)
@Composable
internal fun PreviewGuiaTelefonoHorizontal() {
    VistaCuadriculaPreview(esTv = false)
}

@Preview(name = "Guía · Tableta", widthDp = 800, heightDp = 600, showBackground = true)
@Composable
internal fun PreviewGuiaTableta() {
    VistaCuadriculaPreview(esTv = false)
}

@Preview(
    name = "Guía · TV",
    widthDp = 1280,
    heightDp = 720,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION,
    showBackground = true,
)
@Composable
internal fun PreviewGuiaTv() {
    VistaCuadriculaPreview(esTv = true)
}

@Preview(name = "Guía · Letra grande", widthDp = 360, heightDp = 700, fontScale = 2f, showBackground = true)
@Composable
internal fun PreviewGuiaLetraGrande() {
    VistaCuadriculaPreview(esTv = false)
}

@Preview(name = "Filtros · Teléfono", widthDp = 360, heightDp = 260, showBackground = true)
@Composable
internal fun PreviewFiltrosTelefono() {
    VistaFiltrosPreview()
}

@Preview(name = "Filtros · Horizontal", widthDp = 720, heightDp = 260, showBackground = true)
@Composable
internal fun PreviewFiltrosHorizontal() {
    VistaFiltrosPreview()
}

@Preview(name = "Filtros · Tableta", widthDp = 800, heightDp = 260, showBackground = true)
@Composable
internal fun PreviewFiltrosTableta() {
    VistaFiltrosPreview()
}

@Preview(
    name = "Filtros · TV",
    widthDp = 1280,
    heightDp = 260,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION,
    showBackground = true,
)
@Composable
internal fun PreviewFiltrosTv() {
    VistaFiltrosPreview()
}

@Preview(name = "Filtros · Letra grande", widthDp = 360, heightDp = 380, fontScale = 2f, showBackground = true)
@Composable
internal fun PreviewFiltrosLetraGrande() {
    VistaFiltrosPreview()
}

@Preview(name = "Tarjeta · Teléfono", widthDp = 180, heightDp = 240, showBackground = true)
@Composable
internal fun PreviewTarjetaTelefono() {
    VistaTarjetaPreview(esTv = false)
}

@Preview(name = "Tarjeta · Tableta", widthDp = 260, heightDp = 240, showBackground = true)
@Composable
internal fun PreviewTarjetaTableta() {
    VistaTarjetaPreview(esTv = false)
}

@Preview(
    name = "Tarjeta · TV",
    widthDp = 320,
    heightDp = 240,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION,
    showBackground = true,
)
@Composable
internal fun PreviewTarjetaTv() {
    VistaTarjetaPreview(esTv = true)
}

@Preview(name = "Tarjeta · Letra grande", widthDp = 200, heightDp = 340, fontScale = 2f, showBackground = true)
@Composable
internal fun PreviewTarjetaLetraGrande() {
    VistaTarjetaPreview(esTv = false)
}

@Preview(name = "Tarjeta póster · Teléfono", widthDp = 180, heightDp = 340, showBackground = true)
@Composable
internal fun PreviewTarjetaPosterTelefono() {
    VistaTarjetaPosterPreview()
}

@Preview(name = "Inicio · Teléfono vertical", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
internal fun PreviewInicioTelefonoVertical() {
    VistaShellPreview(pestana = PestanaInicio.CANALES, esTv = false)
}

@Preview(name = "Inicio · Teléfono horizontal", widthDp = 720, heightDp = 360, showBackground = true)
@Composable
internal fun PreviewInicioTelefonoHorizontal() {
    VistaShellPreview(pestana = PestanaInicio.CANALES, esTv = false)
}

@Preview(name = "Inicio · Tableta", widthDp = 800, heightDp = 1000, showBackground = true)
@Composable
internal fun PreviewInicioTableta() {
    VistaShellPreview(pestana = PestanaInicio.GUIA, esTv = false)
}

@Preview(
    name = "Inicio · TV",
    widthDp = 1280,
    heightDp = 720,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION,
    showBackground = true,
)
@Composable
internal fun PreviewInicioTv() {
    VistaShellPreview(pestana = PestanaInicio.CANALES, esTv = true)
}

@Preview(name = "Inicio · Letra grande", widthDp = 360, heightDp = 800, fontScale = 2f, showBackground = true)
@Composable
internal fun PreviewInicioLetraGrande() {
    VistaShellPreview(pestana = PestanaInicio.CANALES, esTv = false)
}

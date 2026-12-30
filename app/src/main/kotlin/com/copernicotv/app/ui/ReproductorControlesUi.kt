package com.copernicotv.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.copernicotv.app.R
import com.copernicotv.app.player.EstadoPistas
import com.copernicotv.app.player.EstadoReproductor
import com.copernicotv.app.player.ModoAspecto
import com.copernicotv.app.player.SALTO_BUSQUEDA_MS
import com.copernicotv.app.player.TipoPista
import kotlin.math.roundToInt

/** Medidas de la barra de progreso fina sobre el video (S14), en dp. */
private const val GROSOR_BARRA_PROGRESO_DP = 4
private const val ALTURA_BARRA_PROGRESO_DP = 12
private const val RADIO_PUNTO_PROGRESO_DP = 5

/** Icono vectorial de un control, con el tamaño táctil que define `BotonControl`. */
@Composable
internal fun IconoControl(
    recurso: Int,
    tint: Color = Color.Unspecified,
) {
    Icon(
        painter = painterResource(recurso),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(24.dp),
    )
}

/** Logo del Canal en la zona superior (S7); no ocupa espacio si no está disponible. */
@Composable
internal fun LogoBarraSuperior(logo: ByteArray?) {
    val bitmap = remember(logo) { logo?.let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size) } }
    if (bitmap == null) return
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier =
            Modifier
                .padding(start = 8.dp)
                .size(36.dp)
                .clip(RoundedCornerShape(6.dp)),
    )
}

/** Canal, fase, programa actual y programa siguiente de la zona superior. */
@Composable
internal fun DatosBarraSuperior(
    datos: ReproductorUiState.Listo,
    fase: EstadoReproductor,
    modifier: Modifier = Modifier,
    capitulosVistos: Int? = null,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = datos.nombre ?: stringResource(R.string.catalogo_sin_nombre),
            color = ColoresVideo.texto,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = etiquetaFase(fase),
            color = ColoresVideo.textoSecundario,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.testTag(TAG_REPRODUCTOR_FASE),
        )
        capitulosVistos?.let { cantidad ->
            Text(
                text = stringResource(R.string.reproductor_capitulos_vistos, cantidad),
                color = ColoresVideo.textoSecundario,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.testTag(TAG_REPRODUCTOR_CAPITULOS_VISTOS),
            )
        }
        datos.programaActual?.let { programa ->
            Text(
                text =
                    stringResource(
                        R.string.reproductor_programa_actual,
                        programa.titulo,
                        horaTexto(programa.inicio),
                        horaTexto(programa.fin),
                    ),
                color = ColoresVideo.texto.copy(alpha = 0.9f),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        datos.programaSiguiente?.let { siguiente ->
            Text(
                text =
                    stringResource(
                        R.string.reproductor_programa_siguiente,
                        siguiente.titulo,
                        horaTexto(siguiente.inicio),
                        horaTexto(siguiente.fin),
                    ),
                color = ColoresVideo.textoSecundario,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Fracción 0..1 del avance del contenido, segura ante duraciones desconocidas. */
internal fun fraccionProgreso(
    posicion: Long,
    duracion: Long,
): Float {
    if (duracion <= 0L) return 0f
    return (posicion.toDouble() / duracion.toDouble()).toFloat().coerceIn(0f, 1f)
}

/** Pista fina de progreso: línea base, tramo avanzado y punto de posición. */
@Composable
internal fun BarraProgresoFina(fraccion: Float) {
    Canvas(modifier = Modifier.fillMaxWidth().height(ALTURA_BARRA_PROGRESO_DP.dp)) {
        val grosor = GROSOR_BARRA_PROGRESO_DP.dp.toPx()
        val centroY = size.height / 2f
        drawLine(
            color = ColoresVideo.texto.copy(alpha = 0.3f),
            start = Offset(0f, centroY),
            end = Offset(size.width, centroY),
            strokeWidth = grosor,
            cap = StrokeCap.Round,
        )
        if (fraccion <= 0f) return@Canvas
        val fin = size.width * fraccion
        drawLine(
            color = ColoresVideo.azul,
            start = Offset(0f, centroY),
            end = Offset(fin, centroY),
            strokeWidth = grosor,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = ColoresVideo.texto,
            radius = RADIO_PUNTO_PROGRESO_DP.dp.toPx(),
            center = Offset(fin, centroY),
        )
    }
}

/**
 * Controles del reproductor (S18): `−10 s`, play/pausa y `+10 s` centrados en
 * una fila; el resto en una fila de iconos. En TV en vivo, o sin búsqueda
 * disponible, los saltos no se muestran.
 */
@Composable
internal fun FilaBotones(
    fase: EstadoReproductor,
    modo: ModoAspecto,
    secundariosVisibles: Boolean,
    puedeBuscar: Boolean,
    esVivo: Boolean,
    zapeo: ZapeoEstado,
    pistas: EstadoPistas,
    enfoques: EnfoquesControles,
    acciones: AccionesReproductor,
    alAbrirPanel: (TipoPista) -> Unit,
    esTelevision: Boolean,
) {
    val mostrarSaltos = mostrarSaltosReproductor(esVivo, puedeBuscar, secundariosVisibles)
    val mostrarAudio = secundariosVisibles && mostrarSelectorAudio(pistas)
    val mostrarSubtitulos = secundariosVisibles && mostrarSelectorSubtitulos(pistas)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilaTransporte(
            fase = fase,
            zapeo = zapeo,
            enfoques = enfoques,
            acciones = acciones,
            mostrarSaltos = mostrarSaltos,
            mostrarAudio = mostrarAudio,
            mostrarSubtitulos = mostrarSubtitulos,
            esTelevision = esTelevision,
            secundariosVisibles = secundariosVisibles,
        )
        FilaIconos(
            modo = modo,
            secundariosVisibles = secundariosVisibles,
            zapeo = zapeo,
            pistas = pistas,
            mostrarAudio = mostrarAudio,
            mostrarSubtitulos = mostrarSubtitulos,
            mostrarSaltos = mostrarSaltos,
            enfoques = enfoques,
            acciones = acciones,
            alAbrirPanel = alAbrirPanel,
        )
    }
}

/** Fila central: `−10 s`, play/pausa y `+10 s` cuando hay búsqueda disponible. */
@Composable
private fun FilaTransporte(
    fase: EstadoReproductor,
    zapeo: ZapeoEstado,
    enfoques: EnfoquesControles,
    acciones: AccionesReproductor,
    mostrarSaltos: Boolean,
    mostrarAudio: Boolean,
    mostrarSubtitulos: Boolean,
    esTelevision: Boolean,
    secundariosVisibles: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mostrarSaltos) {
            BotonControl(
                etiqueta = stringResource(R.string.reproductor_retroceder),
                tag = TAG_REPRODUCTOR_RETROCEDER,
                onClick = { acciones.alDesplazar(-SALTO_BUSQUEDA_MS) },
                modifier =
                    Modifier
                        .focusRequester(enfoques.retroceder)
                        .focusProperties {
                            right = enfoques.alternar
                            up = if (esTelevision) enfoques.volumenBajar else FocusRequester.Default
                            down =
                                enfoqueAbajoTransporte(
                                    secundariosVisibles = secundariosVisibles,
                                    aplica = zapeo.tieneAnterior,
                                    destino = enfoques.anterior,
                                    enfoques = enfoques,
                                )
                        },
            ) { IconoControl(R.drawable.ic_reproductor_retroceder) }
        }
        BotonControl(
            etiqueta =
                stringResource(
                    if (fase == EstadoReproductor.REPRODUCIENDO) {
                        R.string.reproductor_pausar
                    } else {
                        R.string.reproductor_play
                    },
                ),
            tag = TAG_REPRODUCTOR_ALTERNAR,
            onClick = acciones.alAlternar,
            destacado = true,
            modifier =
                Modifier
                    .focusRequester(enfoques.alternar)
                    .focusProperties {
                        left = if (mostrarSaltos) enfoques.retroceder else FocusRequester.Default
                        right = if (mostrarSaltos) enfoques.avanzar else FocusRequester.Default
                        up = enfoqueArribaAlternar(esTelevision, zapeo, secundariosVisibles, enfoques)
                        down = enfoqueAbajoAlternar(mostrarAudio, mostrarSubtitulos, enfoques)
                    },
        ) {
            IconoControl(
                recurso =
                    if (fase == EstadoReproductor.REPRODUCIENDO) {
                        R.drawable.ic_reproductor_pausa
                    } else {
                        R.drawable.ic_reproductor_play
                    },
            )
        }
        if (mostrarSaltos) {
            BotonControl(
                etiqueta = stringResource(R.string.reproductor_avanzar),
                tag = TAG_REPRODUCTOR_AVANZAR,
                onClick = { acciones.alDesplazar(SALTO_BUSQUEDA_MS) },
                modifier =
                    Modifier
                        .focusRequester(enfoques.avanzar)
                        .focusProperties {
                            left = enfoques.alternar
                            up = if (esTelevision) enfoques.volumenBajar else FocusRequester.Default
                            down =
                                enfoqueAbajoTransporte(
                                    secundariosVisibles = secundariosVisibles,
                                    aplica = zapeo.tieneSiguiente,
                                    destino = enfoques.siguiente,
                                    enfoques = enfoques,
                                )
                        },
            ) { IconoControl(R.drawable.ic_reproductor_avanzar) }
        }
    }
}

/** Fila de iconos: zapeo, aspecto, pistas y el control de secundarios (S17b/S18). */
@Composable
private fun FilaIconos(
    modo: ModoAspecto,
    secundariosVisibles: Boolean,
    zapeo: ZapeoEstado,
    pistas: EstadoPistas,
    mostrarAudio: Boolean,
    mostrarSubtitulos: Boolean,
    mostrarSaltos: Boolean,
    enfoques: EnfoquesControles,
    acciones: AccionesReproductor,
    alAbrirPanel: (TipoPista) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // E6-T6: el zapeo es primario y permanece siempre visible; se
        // deshabilita en los límites sin envolver la navegación.
        BotonAnterior(zapeo, secundariosVisibles, mostrarSaltos, enfoques, acciones)
        BotonSiguiente(zapeo, secundariosVisibles, mostrarSaltos, enfoques, acciones)
        if (secundariosVisibles) {
            BotonAspecto(modo, zapeo, mostrarAudio, mostrarSubtitulos, mostrarSaltos, enfoques, acciones)
        }
        if (mostrarAudio) {
            BotonAudio(pistas, mostrarSubtitulos, enfoques, alAbrirPanel)
        }
        if (mostrarSubtitulos) {
            BotonSubtitulos(pistas, mostrarAudio, enfoques, alAbrirPanel)
        }
        BotonSecundarios(secundariosVisibles, zapeo, mostrarAudio, mostrarSubtitulos, enfoques, acciones)
    }
}

@Composable
private fun BotonAnterior(
    zapeo: ZapeoEstado,
    secundariosVisibles: Boolean,
    mostrarSaltos: Boolean,
    enfoques: EnfoquesControles,
    acciones: AccionesReproductor,
) {
    BotonControl(
        etiqueta = stringResource(R.string.reproductor_anterior),
        tag = TAG_REPRODUCTOR_ANTERIOR,
        onClick = acciones.alZapearAnterior,
        habilitado = zapeo.tieneAnterior,
        modifier =
            Modifier
                .focusRequester(enfoques.anterior)
                .focusProperties {
                    right =
                        when {
                            zapeo.tieneSiguiente -> enfoques.siguiente
                            secundariosVisibles -> enfoques.aspecto
                            else -> enfoques.secundarios
                        }
                    up = if (mostrarSaltos) enfoques.retroceder else FocusRequester.Default
                },
    ) { IconoControl(R.drawable.ic_reproductor_anterior) }
}

@Composable
private fun BotonSiguiente(
    zapeo: ZapeoEstado,
    secundariosVisibles: Boolean,
    mostrarSaltos: Boolean,
    enfoques: EnfoquesControles,
    acciones: AccionesReproductor,
) {
    BotonControl(
        etiqueta = stringResource(R.string.reproductor_siguiente),
        tag = TAG_REPRODUCTOR_SIGUIENTE,
        onClick = acciones.alZapearSiguiente,
        habilitado = zapeo.tieneSiguiente,
        modifier =
            Modifier
                .focusRequester(enfoques.siguiente)
                .focusProperties {
                    left = if (zapeo.tieneAnterior) enfoques.anterior else FocusRequester.Default
                    right = if (secundariosVisibles) enfoques.aspecto else enfoques.secundarios
                    up = if (mostrarSaltos) enfoques.avanzar else FocusRequester.Default
                },
    ) { IconoControl(R.drawable.ic_reproductor_siguiente) }
}

@Composable
private fun BotonAspecto(
    modo: ModoAspecto,
    zapeo: ZapeoEstado,
    mostrarAudio: Boolean,
    mostrarSubtitulos: Boolean,
    mostrarSaltos: Boolean,
    enfoques: EnfoquesControles,
    acciones: AccionesReproductor,
) {
    BotonControl(
        etiqueta =
            stringResource(
                R.string.reproductor_aspecto_estado,
                stringResource(modo.recursoEtiqueta()),
            ),
        etiquetaAccion = stringResource(R.string.reproductor_aspecto),
        tag = TAG_REPRODUCTOR_ASPECTO,
        onClick = acciones.alCambiarModo,
        modifier =
            Modifier
                .focusRequester(enfoques.aspecto)
                .focusProperties {
                    left =
                        when {
                            zapeo.tieneSiguiente -> enfoques.siguiente
                            zapeo.tieneAnterior -> enfoques.anterior
                            else -> FocusRequester.Default
                        }
                    right =
                        when {
                            mostrarAudio -> enfoques.audio
                            mostrarSubtitulos -> enfoques.subtitulos
                            else -> enfoques.secundarios
                        }
                    up = if (mostrarSaltos) enfoques.avanzar else FocusRequester.Default
                },
    ) { IconoControl(R.drawable.ic_reproductor_aspecto) }
}

@Composable
private fun BotonAudio(
    pistas: EstadoPistas,
    mostrarSubtitulos: Boolean,
    enfoques: EnfoquesControles,
    alAbrirPanel: (TipoPista) -> Unit,
) {
    BotonControl(
        etiqueta = textoAudioActual(pistas),
        etiquetaAccion = stringResource(R.string.reproductor_selector_audio),
        tag = TAG_REPRODUCTOR_AUDIO,
        onClick = { alAbrirPanel(TipoPista.AUDIO) },
        modifier =
            Modifier
                .focusRequester(enfoques.audio)
                .focusProperties {
                    left = enfoques.aspecto
                    right = if (mostrarSubtitulos) enfoques.subtitulos else enfoques.secundarios
                    up = enfoques.alternar
                },
    ) { IconoControl(R.drawable.ic_reproductor_audio) }
}

@Composable
private fun BotonSubtitulos(
    pistas: EstadoPistas,
    mostrarAudio: Boolean,
    enfoques: EnfoquesControles,
    alAbrirPanel: (TipoPista) -> Unit,
) {
    BotonControl(
        etiqueta = textoSubtitulosActual(pistas),
        etiquetaAccion = stringResource(R.string.reproductor_selector_subtitulos),
        tag = TAG_REPRODUCTOR_SUBTITULOS,
        onClick = { alAbrirPanel(TipoPista.SUBTITULOS) },
        modifier =
            Modifier
                .focusRequester(enfoques.subtitulos)
                .focusProperties {
                    left = if (mostrarAudio) enfoques.audio else enfoques.aspecto
                    right = enfoques.secundarios
                    up = enfoques.alternar
                },
    ) { IconoControl(R.drawable.ic_reproductor_subtitulos) }
}

@Composable
private fun BotonSecundarios(
    secundariosVisibles: Boolean,
    zapeo: ZapeoEstado,
    mostrarAudio: Boolean,
    mostrarSubtitulos: Boolean,
    enfoques: EnfoquesControles,
    acciones: AccionesReproductor,
) {
    BotonControl(
        etiqueta =
            stringResource(
                if (secundariosVisibles) {
                    R.string.reproductor_secundarios_desc_ocultar
                } else {
                    R.string.reproductor_secundarios_desc_mostrar
                },
            ),
        tag = TAG_REPRODUCTOR_SECUNDARIOS,
        onClick = acciones.alAlternarSecundarios,
        modifier =
            Modifier
                .focusRequester(enfoques.secundarios)
                .focusProperties {
                    left =
                        when {
                            mostrarSubtitulos -> enfoques.subtitulos
                            mostrarAudio -> enfoques.audio
                            secundariosVisibles -> enfoques.aspecto
                            zapeo.tieneSiguiente -> enfoques.siguiente
                            zapeo.tieneAnterior -> enfoques.anterior
                            else -> FocusRequester.Default
                        }
                    up = enfoques.alternar
                },
    ) { IconoControl(R.drawable.ic_reproductor_secundarios) }
}

/** Foco de bajada desde los saltos hacia la fila de iconos. */
private fun enfoqueAbajoTransporte(
    secundariosVisibles: Boolean,
    aplica: Boolean,
    destino: FocusRequester,
    enfoques: EnfoquesControles,
): FocusRequester =
    when {
        !secundariosVisibles -> FocusRequester.Default
        aplica -> destino
        else -> enfoques.aspecto
    }

/** Foco de subida desde play/pausa: en TV va al volumen, en móvil al zapeo. */
private fun enfoqueArribaAlternar(
    esTelevision: Boolean,
    zapeo: ZapeoEstado,
    secundariosVisibles: Boolean,
    enfoques: EnfoquesControles,
): FocusRequester =
    when {
        esTelevision -> enfoques.volumenBajar
        zapeo.tieneSiguiente -> enfoques.siguiente
        zapeo.tieneAnterior -> enfoques.anterior
        secundariosVisibles -> enfoques.aspecto
        else -> FocusRequester.Default
    }

/** Foco de bajada desde play/pausa hacia la primera pista disponible. */
private fun enfoqueAbajoAlternar(
    mostrarAudio: Boolean,
    mostrarSubtitulos: Boolean,
    enfoques: EnfoquesControles,
): FocusRequester =
    when {
        mostrarAudio -> enfoques.audio
        mostrarSubtitulos -> enfoques.subtitulos
        else -> FocusRequester.Default
    }

/**
 * Fila de volumen (E6-T6): bajar, valor porcentual visible y subir. Solo se
 * muestra en TV (S18); en móvil el volumen se ajusta con el gesto vertical.
 * El paso y los límites son reglas puras de [limitarVolumen]; Media3 es la
 * única verdad del nivel aplicado a la salida.
 */
@Composable
internal fun FilaVolumen(
    volumen: Float,
    enfoques: EnfoquesControles,
    acciones: AccionesReproductor,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BotonControl(
            etiqueta = stringResource(R.string.reproductor_volumen_bajar),
            tag = TAG_REPRODUCTOR_VOLUMEN_BAJAR,
            onClick = acciones.alBajarVolumen,
            modifier =
                Modifier
                    .focusRequester(enfoques.volumenBajar)
                    .focusProperties {
                        right = enfoques.volumenSubir
                        down = enfoques.alternar
                    },
        ) { IconoControl(R.drawable.ic_reproductor_volumen_bajar) }
        Text(
            text = stringResource(R.string.reproductor_volumen_valor, (volumen * 100).roundToInt()),
            color = ColoresVideo.texto,
            style = MaterialTheme.typography.labelMedium,
            modifier =
                Modifier
                    .padding(horizontal = 8.dp)
                    .testTag(TAG_REPRODUCTOR_VOLUMEN_VALOR),
        )
        BotonControl(
            etiqueta = stringResource(R.string.reproductor_volumen_subir),
            tag = TAG_REPRODUCTOR_VOLUMEN_SUBIR,
            onClick = acciones.alSubirVolumen,
            modifier =
                Modifier
                    .focusRequester(enfoques.volumenSubir)
                    .focusProperties {
                        left = enfoques.volumenBajar
                        down = enfoques.alternar
                    },
        ) { IconoControl(R.drawable.ic_reproductor_volumen_subir) }
    }
}

/** Indicador efímero del gesto vertical de volumen o brillo (S18). */
@Composable
internal fun IndicadorGesto(
    lado: LadoGesto,
    valor: Float,
) {
    val texto =
        when (lado) {
            LadoGesto.VOLUMEN ->
                stringResource(R.string.reproductor_gesto_volumen, porcentajeGesto(valor))
            LadoGesto.BRILLO ->
                stringResource(R.string.reproductor_gesto_brillo, porcentajeGesto(valor))
        }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = texto,
            color = ColoresVideo.texto,
            style = MaterialTheme.typography.titleMedium,
            modifier =
                Modifier
                    .testTag(TAG_REPRODUCTOR_GESTO_INDICADOR)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

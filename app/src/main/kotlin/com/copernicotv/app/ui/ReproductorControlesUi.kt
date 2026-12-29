package com.copernicotv.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.copernicotv.app.player.EstadoReproductor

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

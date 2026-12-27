package com.copernicotv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.copernicotv.core.tema.PaletaTema
import com.copernicotv.core.tema.TemaUi
import androidx.tv.material3.ColorScheme as ColorSchemeTv
import androidx.tv.material3.MaterialTheme as MaterialThemeTv
import androidx.tv.material3.darkColorScheme as darkColorSchemeTv
import androidx.tv.material3.lightColorScheme as lightColorSchemeTv

/** Base de la escala de TV: la tipografía por defecto de Material 3. */
private val tipografiaBase: Typography = Typography()

/**
 * Escala tipográfica de TV de DC-11 (umbrales mínimos de P2).
 *
 * La shell de TV comparte pantallas con el móvil, y la tipografía por
 * defecto de Material 3 queda por debajo de los mínimos de legibilidad a
 * 10 pies: cuerpo ≥ 18 sp, título de elemento ≥ 24 sp, encabezado de
 * sección ≥ 32 sp y metadatos ≥ 16 sp. Esta escala solo se aplica en TV
 * dentro de `CoperNicoTheme`; el móvil conserva la tipografía por defecto
 * hasta la adaptación de E7-T3. `CanarioFocoDpadTvTest` verifica los
 * valores contra DC-11.
 *
 * La base se declara antes: las propiedades top-level se inicializan en
 * orden de declaración y `TipografiaTv` la consume al componerse.
 */
val TipografiaTv: Typography =
    tipografiaBase.copy(
        headlineMedium = tipografiaBase.headlineMedium.copy(fontSize = 32.sp),
        titleLarge = tipografiaBase.titleLarge.copy(fontSize = 28.sp),
        titleMedium = tipografiaBase.titleMedium.copy(fontSize = 24.sp),
        titleSmall = tipografiaBase.titleSmall.copy(fontSize = 18.sp),
        bodyLarge = tipografiaBase.bodyLarge.copy(fontSize = 18.sp),
        bodyMedium = tipografiaBase.bodyMedium.copy(fontSize = 18.sp),
        bodySmall = tipografiaBase.bodySmall.copy(fontSize = 16.sp),
        labelSmall = tipografiaBase.labelSmall.copy(fontSize = 16.sp),
        labelMedium = tipografiaBase.labelMedium.copy(fontSize = 16.sp),
    )

/**
 * Colores del rediseño traducidos a Compose desde [PaletaTema] (S3).
 *
 * Es la única puerta de entrada a los colores de la app: los componentes usan
 * estos tokens o el `MaterialTheme.colorScheme` derivado de ellos, nunca un
 * `Color(...)` suelto.
 */
@Immutable
data class ColoresCoperNico(
    val fondo: Color,
    val superficie: Color,
    val superficieVariante: Color,
    val azul: Color,
    val rojo: Color,
    val texto: Color,
    val textoSecundario: Color,
    val panel: Color,
    val borde: Color,
    val brillo: Color,
    val velo: Color,
    val degradado: Brush,
    val esClaro: Boolean,
)

/** Construye los colores de Compose a partir de la paleta de `:core`. */
internal fun coloresDe(
    paleta: PaletaTema,
    esClaro: Boolean,
): ColoresCoperNico =
    ColoresCoperNico(
        fondo = Color(paleta.fondo),
        superficie = Color(paleta.superficie),
        superficieVariante = Color(paleta.superficieVariante),
        azul = Color(paleta.azul),
        rojo = Color(paleta.rojo),
        texto = Color(paleta.texto),
        textoSecundario = Color(paleta.textoSecundario),
        panel = Color(paleta.panel),
        borde = Color(paleta.borde),
        brillo = Color(paleta.brillo),
        velo = Color(paleta.velo),
        degradado =
            Brush.verticalGradient(
                listOf(Color(paleta.degradadoInicio), Color(paleta.degradadoFin)),
            ),
        esClaro = esClaro,
    )

/** Colores activos del tema; los consumen componentes que necesitan tokens extra. */
val LocalColoresCoperNico = staticCompositionLocalOf { coloresDe(PaletaTema.OSCURO, esClaro = false) }

/** Acceso corto a los tokens del rediseño: `CoperNicoTema.colores`. */
object CoperNicoTema {
    val colores: ColoresCoperNico
        @Composable
        @ReadOnlyComposable
        get() = LocalColoresCoperNico.current
}

/**
 * Tokens para los controles superpuestos al video: siempre la paleta oscura
 * para que el texto y los iconos se lean tanto en tema oscuro como claro.
 */
val ColoresVideo: ColoresCoperNico = coloresDe(PaletaTema.OSCURO, esClaro = false)

/**
 * Panel translúcido estándar: fondo de panel al 78 %, borde fino y esquinas
 * redondeadas (S3). El brillo azul suave se añade con [CoperNicoTema.colores].
 */
@Composable
fun Modifier.panelCoperNico(shape: Shape = RoundedCornerShape(16.dp)): Modifier {
    val colores = CoperNicoTema.colores
    return this
        .clip(shape)
        .background(colores.panel)
        .border(1.dp, colores.borde, shape)
}

/** Esquema Material 3 derivado de la paleta: todos los roles salen de tokens. */
internal fun esquemaM3(
    paleta: PaletaTema,
    esClaro: Boolean,
): ColorScheme {
    val fondo = Color(paleta.fondo)
    val superficie = Color(paleta.superficie)
    val variante = Color(paleta.superficieVariante)
    val azul = Color(paleta.azul)
    val rojo = Color(paleta.rojo)
    val texto = Color(paleta.texto)
    val secundario = Color(paleta.textoSecundario)
    val sobreAzul = Color(paleta.sobreAzul)
    val sobreRojo = Color(paleta.sobreRojo)
    val base = if (esClaro) lightColorScheme() else darkColorScheme()
    return base.copy(
        primary = azul,
        onPrimary = sobreAzul,
        primaryContainer = variante,
        onPrimaryContainer = texto,
        inversePrimary = azul,
        secondary = azul,
        onSecondary = sobreAzul,
        secondaryContainer = variante,
        onSecondaryContainer = texto,
        tertiary = rojo,
        onTertiary = sobreRojo,
        tertiaryContainer = variante,
        onTertiaryContainer = texto,
        background = fondo,
        onBackground = texto,
        surface = superficie,
        onSurface = texto,
        surfaceVariant = variante,
        onSurfaceVariant = secundario,
        surfaceTint = azul,
        inverseSurface = texto,
        inverseOnSurface = fondo,
        error = rojo,
        onError = sobreRojo,
        errorContainer = variante,
        onErrorContainer = texto,
        outline = secundario,
        outlineVariant = secundario.copy(alpha = 0.35f),
        scrim = Color(paleta.velo),
        surfaceBright = if (esClaro) superficie else variante,
        surfaceDim = if (esClaro) variante else fondo,
        surfaceContainer = variante,
        surfaceContainerHigh = variante,
        surfaceContainerHighest = variante,
        surfaceContainerLow = superficie,
        surfaceContainerLowest = superficie,
    )
}

/** Esquema Compose for TV derivado de la misma paleta (S3). */
internal fun esquemaTv(
    paleta: PaletaTema,
    esClaro: Boolean,
): ColorSchemeTv {
    val fondo = Color(paleta.fondo)
    val superficie = Color(paleta.superficie)
    val variante = Color(paleta.superficieVariante)
    val azul = Color(paleta.azul)
    val rojo = Color(paleta.rojo)
    val texto = Color(paleta.texto)
    val secundario = Color(paleta.textoSecundario)
    val sobreAzul = Color(paleta.sobreAzul)
    val sobreRojo = Color(paleta.sobreRojo)
    val borde = Color(paleta.borde)
    val velo = Color(paleta.velo)
    return if (esClaro) {
        lightColorSchemeTv(
            primary = azul,
            onPrimary = sobreAzul,
            primaryContainer = variante,
            onPrimaryContainer = texto,
            inversePrimary = azul,
            secondary = azul,
            onSecondary = sobreAzul,
            secondaryContainer = variante,
            onSecondaryContainer = texto,
            tertiary = rojo,
            onTertiary = sobreRojo,
            tertiaryContainer = variante,
            onTertiaryContainer = texto,
            background = fondo,
            onBackground = texto,
            surface = superficie,
            onSurface = texto,
            surfaceVariant = variante,
            onSurfaceVariant = secundario,
            surfaceTint = azul,
            inverseSurface = texto,
            inverseOnSurface = fondo,
            error = rojo,
            onError = sobreRojo,
            errorContainer = variante,
            onErrorContainer = texto,
            border = borde,
            borderVariant = borde,
            scrim = velo,
        )
    } else {
        darkColorSchemeTv(
            primary = azul,
            onPrimary = sobreAzul,
            primaryContainer = variante,
            onPrimaryContainer = texto,
            inversePrimary = azul,
            secondary = azul,
            onSecondary = sobreAzul,
            secondaryContainer = variante,
            onSecondaryContainer = texto,
            tertiary = rojo,
            onTertiary = sobreRojo,
            tertiaryContainer = variante,
            onTertiaryContainer = texto,
            background = fondo,
            onBackground = texto,
            surface = superficie,
            onSurface = texto,
            surfaceVariant = variante,
            onSurfaceVariant = secundario,
            surfaceTint = azul,
            inverseSurface = texto,
            inverseOnSurface = fondo,
            error = rojo,
            onError = sobreRojo,
            errorContainer = variante,
            onErrorContainer = texto,
            border = borde,
            borderVariant = borde,
            scrim = velo,
        )
    }
}

/**
 * Tema del canario (S43): claro u oscuro, apto para TV y móvil.
 *
 * En TV (E7-T1) la shell vive bajo `androidx.tv.material3.MaterialTheme`
 * (Compose for TV); el contenido sigue en Material 3 para que las pantallas
 * compartidas no cambien, con la escala tipográfica de DC-11 aplicada solo
 * en TV (E7-T2). El parámetro `tema` (E7-T4) elige el esquema de color en
 * ambas ramas sin duplicarlas; el default conserva el oscuro previo. Desde el
 * rediseño (S3) ambos esquemas salen de la paleta única `PaletaTema` y el
 * contenido se dibuja sobre el degradado de fondo azul oscuro→negro.
 */
@Composable
fun CoperNicoTheme(
    esTv: Boolean,
    tema: TemaUi = TemaUi.POR_DEFECTO,
    contenido: @Composable () -> Unit,
) {
    val claro = tema == TemaUi.CLARO
    val paleta = PaletaTema.de(tema)
    val colores = remember(paleta, claro) { coloresDe(paleta, claro) }
    val esquema = remember(paleta, claro) { esquemaM3(paleta, claro) }
    val esquemaTv = remember(paleta, claro) { esquemaTv(paleta, claro) }
    CompositionLocalProvider(LocalColoresCoperNico provides colores) {
        MaterialTheme(colorScheme = esquema) {
            val conFondo: @Composable () -> Unit = {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(colores.degradado),
                ) {
                    contenido()
                }
            }
            if (esTv) {
                MaterialTheme(typography = TipografiaTv) {
                    MaterialThemeTv(colorScheme = esquemaTv) { conFondo() }
                }
            } else {
                conFondo()
            }
        }
    }
}

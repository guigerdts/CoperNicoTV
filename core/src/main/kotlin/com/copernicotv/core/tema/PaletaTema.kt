package com.copernicotv.core.tema

/**
 * Tokens de color del rediseño visual (S3): fuente única de la paleta.
 *
 * Los valores son ARGB de 32 bits (mismo formato que `android.graphics.Color`)
 * para que el módulo `:core` siga sin depender de Android. La UI los traduce a
 * `Color` en un solo lugar (`CoperNicoTheme`).
 */
data class PaletaTema(
    val fondo: Long,
    val superficie: Long,
    val superficieVariante: Long,
    val azul: Long,
    val rojo: Long,
    val texto: Long,
    val textoSecundario: Long,
    val panel: Long,
    val borde: Long,
    val brillo: Long,
    val degradadoInicio: Long,
    val degradadoFin: Long,
    val sobreAzul: Long,
    val sobreRojo: Long,
    val velo: Long,
) {
    companion object {
        /**
         * Tema oscuro (por defecto): fondo `#0A0B14`, superficie `#141627`,
         * azul eléctrico `#00A8FF`, rojo `#FF1744`, texto `#FFFFFF` y
         * secundario `#A9AEC7`.
         */
        val OSCURO =
            PaletaTema(
                fondo = 0xFF0A0B14,
                superficie = 0xFF141627,
                superficieVariante = 0xFF1C1F35,
                azul = 0xFF00A8FF,
                rojo = 0xFFFF1744,
                texto = 0xFFFFFFFF,
                textoSecundario = 0xFFA9AEC7,
                // 78 % de opacidad: dentro del rango 70–85 % de los paneles.
                panel = 0xC7141627,
                borde = 0x4D00A8FF,
                brillo = 0x6600A8FF,
                degradadoInicio = 0xFF10213D,
                degradadoFin = 0xFF000000,
                // Texto oscuro sobre azul/rojo: el blanco no llega a 4.5:1
                // sobre estos acentos oscuros.
                sobreAzul = 0xFF04121C,
                sobreRojo = 0xFF0A0B14,
                velo = 0xFF000000,
            )

        /**
         * Tema claro: mismos roles que el oscuro con valores adaptados para
         * mantener contraste AA sobre superficies claras.
         */
        val CLARO =
            PaletaTema(
                fondo = 0xFFF2F5FB,
                superficie = 0xFFFFFFFF,
                superficieVariante = 0xFFE7ECF7,
                azul = 0xFF0068D6,
                rojo = 0xFFC81E3C,
                texto = 0xFF0B0D18,
                textoSecundario = 0xFF4A5168,
                panel = 0xC7FFFFFF,
                borde = 0x400068D6,
                brillo = 0x330068D6,
                degradadoInicio = 0xFFDCE8F8,
                degradadoFin = 0xFFF2F5FB,
                sobreAzul = 0xFFFFFFFF,
                sobreRojo = 0xFFFFFFFF,
                velo = 0xFF000000,
            )

        /** Paleta correspondiente al tema elegido por el usuario. */
        fun de(tema: TemaUi): PaletaTema = if (tema == TemaUi.CLARO) CLARO else OSCURO
    }
}

package com.copernicotv.app.data

import com.copernicotv.app.crypto.AlmacenClaveDatos
import com.copernicotv.app.crypto.ClavesApp
import com.copernicotv.core.crypto.CifradoAes
import com.copernicotv.core.crypto.ResultadoDescifrado
import com.copernicotv.core.hmac.EstadoIndiceHmac
import com.copernicotv.core.hmac.FaseIndiceHmac
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

/** Estado apreciado del sobre de la clave de datos de sesión, sin escribir nada. */
enum class EstadoClaveDatos {
    /** La raíz AES `copernicotv.aes.v1` no existe: el sobre no puede desprotegerse. */
    SIN_RAIZ_AES,

    /** La raíz AES existe pero nunca se persistió sobre de clave de datos. */
    SOBRE_AUSENTE,

    /** El sobre existe y se desprotege con la raíz AES presente. */
    DESPROTEGIBLE,

    /** El sobre existe pero la autenticación falla con la raíz AES presente. */
    SOBRE_NO_DESPROTEGIBLE,
}

/**
 * Diagnóstico de solo lectura de una recuperación del índice HMAC
 * (mejora #9, S2).
 *
 * Informa lo necesario para decidir el camino de recuperación sin materializar
 * ninguna clave ni escribir sobre alguno:
 *
 * - reimportación: falta la raíz AES o la clave de datos no se desprotege;
 * - reconstrucción: claves y sobre están sanos y solo falta el índice HMAC.
 */
data class DiagnosticoRecuperacion(
    val fase: FaseIndiceHmac,
    val aesPresente: Boolean,
    val claveDatos: EstadoClaveDatos,
    val claveHmacActivaPresente: Boolean,
    val generacionActiva: Int,
) {
    /** Sin raíz o sin clave de datos legible, la única salida es reimportar. */
    val requiereReimportacion: Boolean
        get() = claveDatos != EstadoClaveDatos.DESPROTEGIBLE

    /** La reconstrucción del índice puede intentarse. */
    val puedeReconstruir: Boolean
        get() = !requiereReimportacion
}

/**
 * Diagnóstico de solo lectura de la recuperación HMAC (mejora #9, S2).
 *
 * Nunca invoca [ClavesApp.claveAes] ni `ClavesDatos.clave()`: usa las lecturas
 * no creativas de [ClavesApp] y el sobre persistido tal cual. Si la raíz AES
 * falta, `claveAes` la generaría y `ClavesDatos.clave()` regeneraría la clave
 * de datos y reescribiría el sobre, destruyendo la posibilidad de
 * diagnosticar la pérdida real.
 */
@Singleton
class DiagnosticoRecuperacionHmac
    @Inject
    constructor(
        private val claves: ClavesApp,
        private val almacen: AlmacenClaveDatos,
    ) {
        /**
         * Diagnostica el estado del índice [estado] sin crear, borrar ni
         * sustituir claves ni sobre alguno.
         */
        fun diagnosticar(estado: EstadoIndiceHmac): DiagnosticoRecuperacion {
            val aesPresente = claves.contieneClaveAes()
            val claveDatos =
                when {
                    !aesPresente -> EstadoClaveDatos.SIN_RAIZ_AES
                    else -> apreciarSobre(claves.claveAesExistente())
                }
            return DiagnosticoRecuperacion(
                fase = estado.fase,
                aesPresente = aesPresente,
                claveDatos = claveDatos,
                claveHmacActivaPresente = claves.contieneClaveHmac(estado.generacionActiva),
                generacionActiva = estado.generacionActiva,
            )
        }

        private fun apreciarSobre(raiz: SecretKey?): EstadoClaveDatos {
            val sobre = almacen.leer() ?: return EstadoClaveDatos.SOBRE_AUSENTE
            if (raiz == null) return EstadoClaveDatos.SOBRE_NO_DESPROTEGIBLE
            return when (CifradoAes.descifrar(raiz, AAD_ENVUELTA, sobre)) {
                is ResultadoDescifrado.Ok -> EstadoClaveDatos.DESPROTEGIBLE
                is ResultadoDescifrado.Fallo -> EstadoClaveDatos.SOBRE_NO_DESPROTEGIBLE
            }
        }

        private companion object {
            /** Mismo AAD con el que `ClavesDatos` envuelve el sobre persistido. */
            val AAD_ENVUELTA = CifradoAes.aad("ClavesDatos", "envuelta")
        }
    }

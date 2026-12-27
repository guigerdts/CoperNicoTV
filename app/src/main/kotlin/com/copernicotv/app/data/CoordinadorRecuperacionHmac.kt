package com.copernicotv.app.data

import com.copernicotv.app.crypto.ClavesApp
import com.copernicotv.app.crypto.ClavesOperativas
import com.copernicotv.core.hmac.EstadoIndiceHmac
import com.copernicotv.core.hmac.FaseIndiceHmac
import com.copernicotv.core.hmac.HmacPendiente
import com.copernicotv.core.hmac.MotivoTransicion
import com.copernicotv.core.hmac.ResultadoTransicion
import com.copernicotv.core.m3u.ImportadorM3U
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Foto completa de la recuperación para la UI: estado, diagnóstico y pendientes. */
data class SituacionRecuperacion(
    val estado: EstadoIndiceHmac,
    val diagnostico: DiagnosticoRecuperacion,
    val pendientes: List<HmacPendiente>,
)

/** Resultado de intentar preparar/ejecutar la recuperación (mejora #9, S3). */
sealed interface ResultadoPreparacion {
    /** La acción no se invocó y el índice quedó intacto. */
    data class SinConfirmacion(
        val estado: EstadoIndiceHmac,
    ) : ResultadoPreparacion

    /** Falta la raíz AES o la clave de datos: el camino es reimportar. */
    data class RequiereReimportacion(
        val diagnostico: DiagnosticoRecuperacion,
    ) : ResultadoPreparacion

    /** La fase actual no permite preparar la recuperación. */
    data class FaseInvalida(
        val fase: FaseIndiceHmac,
    ) : ResultadoPreparacion

    /** La transición de máquina o la pasada rechazaron la operación. */
    data class Rechazada(
        val motivo: MotivoTransicion,
    ) : ResultadoPreparacion

    /** La pasada terminó; el estado final es operativo o bloqueado parcial. */
    data class Completada(
        val estado: EstadoIndiceHmac,
    ) : ResultadoPreparacion
}

/** Valor original aportado por el usuario para reingresar una fila pendiente. */
data class ValorReingreso(
    val entidad: String,
    val entidadId: Long,
    val columna: String,
    val valorOriginal: String,
)

/** Fila que no pudo reingresarse, con el motivo tipado del reconstructor. */
data class RechazoReingreso(
    val valor: ValorReingreso,
    val motivo: String,
)

/** Resultado de reingresar un lote de valores aportados por el usuario. */
data class ResultadoReingresoLote(
    val resueltos: Int,
    val rechazados: List<RechazoReingreso>,
    val estado: EstadoIndiceHmac,
)

/** Resultado de reimportar una Lista durante la recuperación (mejora #9, S6). */
sealed interface ResultadoReimportacion {
    /** Sin confirmación explícita no se tocó índice, claves ni catálogo. */
    data class SinConfirmacion(
        val diagnostico: DiagnosticoRecuperacion,
    ) : ResultadoReimportacion

    /** La fase actual no admite reimportación. */
    data class FaseInvalida(
        val fase: FaseIndiceHmac,
    ) : ResultadoReimportacion

    /** La transición de máquina rechazó el inicio de la generación objetivo. */
    data class Rechazada(
        val motivo: MotivoTransicion,
    ) : ResultadoReimportacion

    /** El texto no aportó canales o la aplicación falló en la Actualización. */
    data class Fallida(
        val codigo: String?,
    ) : ResultadoReimportacion

    /** La Lista se reconcilió en la generación objetivo sin borrar filas. */
    data class Aplicada(
        val generacionObjetivo: Int,
        val estado: EstadoIndiceHmac,
        val resumen: ResumenActualizacion,
    ) : ResultadoReimportacion
}

/**
 * Coordina la recuperación del índice HMAC (mejora #9, S1–S6).
 *
 * a) Consulta la situación sin efectos: la [DiagnosticoRecuperacionHmac] de
 * solo lectura no materializa claves.
 * b) Sin confirmación explícita ([prepararRecuperacion] con `confirmado`
 * en falso) no se ejecuta `iniciarReconstruccion` ni `reconstruir`.
 * c) Con confirmación y claves sanas, inicia la reconstrucción con una
 * generación objetivo nueva (`generacionActiva + 1`) y ejecuta la pasada; si
 * la recuperación ya estaba en curso, retoma la pasada con la misma
 * generación objetivo (idempotente).
 * d) Si falta la raíz AES o la clave de datos, no inicia nada y avisa que el
 * camino es la reimportación por lista/fuente (S6).
 * e) La reimportación confirmada incorpora la raíz HMAC de la generación
 * objetivo, sella el texto aportado con esa generación y reconcilia la Lista
 * por el camino normal de Actualización: conserva favoritos, historial y
 * ocultaciones y nunca borra filas.
 *
 * La recuperación nunca borra filas ni claves antiguas: el reingreso y la
 * reimportación son las operaciones que cierran pendientes.
 */
@Singleton
class CoordinadorRecuperacionHmac
    @Inject
    internal constructor(
        private val indice: IndiceHmacRepositorio,
        private val reconstructor: ReconstructorIndiceHmac,
        private val diagnostico: DiagnosticoRecuperacionHmac,
        private val claves: ClavesApp,
        private val operativas: ClavesOperativas,
        private val actualizacion: ActualizacionRepositorio,
    ) {
        /** Estado, diagnóstico de solo lectura y pendientes persistidos. */
        suspend fun situacion(ahora: Instant = Instant.now()): SituacionRecuperacion {
            val estado = indice.estado(ahora)
            return SituacionRecuperacion(
                estado = estado,
                diagnostico = diagnostico.diagnosticar(estado),
                pendientes = indice.pendientes(),
            )
        }

        /**
         * Prepara y ejecuta la recuperación solo con confirmación explícita.
         *
         * En `recuperacion_pendiente` inicia una generación objetivo nueva; en
         * `recuperacion_en_curso` retoma la pasada. En cualquier fase con
         * reimportación necesaria devuelve [ResultadoPreparacion.RequiereReimportacion]
         * sin tocar estado ni claves.
         */
        suspend fun prepararRecuperacion(
            confirmado: Boolean,
            ahora: Instant = Instant.now(),
        ): ResultadoPreparacion {
            val estado = indice.estado(ahora)
            if (!confirmado) return ResultadoPreparacion.SinConfirmacion(estado)
            return when (estado.fase) {
                FaseIndiceHmac.RECUPERACION_PENDIENTE -> {
                    val actual = diagnostico.diagnosticar(estado)
                    if (actual.requiereReimportacion) {
                        return ResultadoPreparacion.RequiereReimportacion(actual)
                    }
                    val generacionObjetivo = estado.generacionActiva + 1
                    when (val inicio = indice.iniciarReconstruccion(generacionObjetivo, ahora)) {
                        is ResultadoTransicion.Rechazada -> ResultadoPreparacion.Rechazada(inicio.motivo)
                        is ResultadoTransicion.Ok -> ejecutar(ahora)
                    }
                }

                FaseIndiceHmac.RECUPERACION_EN_CURSO -> {
                    val actual = diagnostico.diagnosticar(estado)
                    if (actual.requiereReimportacion) {
                        return ResultadoPreparacion.RequiereReimportacion(actual)
                    }
                    ejecutar(ahora)
                }

                FaseIndiceHmac.OPERATIVO, FaseIndiceHmac.BLOQUEADO_PARCIAL -> ResultadoPreparacion.FaseInvalida(estado.fase)
            }
        }

        /**
         * Reingreso funcional de una fila pendiente con un valor original
         * aportado por el usuario. Delega en [ReconstructorIndiceHmac.reingresar],
         * que restaura cifrado y sobre y cierra en `operativo` al resolver la
         * última pendiente.
         */
        suspend fun reingresar(
            pendiente: HmacPendiente,
            valorOriginal: String,
            ahora: Instant = Instant.now(),
        ): ResultadoReingreso =
            reconstructor.reingresar(
                entidad = pendiente.entidad,
                entidadId = pendiente.entidadId,
                columna = pendiente.columna,
                valorOriginal = valorOriginal,
                ahora = ahora,
            )

        /**
         * Drena varios reingresos en orden. Cada valor se intenta una vez y los
         * rechazos quedan tipados sin abortar el resto del lote; el estado
         * devuelto es el último aceptado por el reconstructor.
         */
        suspend fun reingresarPendientes(
            valores: List<ValorReingreso>,
            ahora: Instant = Instant.now(),
        ): ResultadoReingresoLote {
            var resueltos = 0
            val rechazados = ArrayList<RechazoReingreso>()
            var estado = indice.estado(ahora)
            for (valor in valores) {
                when (
                    val resultado =
                        reconstructor.reingresar(
                            entidad = valor.entidad,
                            entidadId = valor.entidadId,
                            columna = valor.columna,
                            valorOriginal = valor.valorOriginal,
                            ahora = ahora,
                        )
                ) {
                    is ResultadoReingreso.Ok -> {
                        resueltos += 1
                        estado = resultado.estado
                    }
                    is ResultadoReingreso.Rechazada -> rechazados += RechazoReingreso(valor, resultado.motivo)
                }
            }
            return ResultadoReingresoLote(resueltos, rechazados, estado)
        }

        /**
         * Reimporta una Lista desde el flujo M3U aportado por el usuario (S6).
         *
         * El flujo se parsea en streaming sin cargar el documento completo en
         * memoria y lo cierra el llamador. Sin confirmación no toca nada: ni
         * índice, ni claves AES/HMAC, ni catálogo. Con confirmación abre la
         * generación objetivo si la recuperación está pendiente, incorpora la
         * raíz HMAC de esa generación, sella lo leído con su clave operativa y
         * aplica la reconciliación de Actualización sobre las filas existentes:
         * las que coinciden se actualizan en su sitio (conservando favoritos,
         * historial y ocultaciones) y las ausentes se conservan intactas.
         */
        suspend fun reimportarLista(
            listaId: Long,
            entrada: InputStream,
            confirmado: Boolean,
            ahora: Instant = Instant.now(),
        ): ResultadoReimportacion {
            val estado = indice.estado(ahora)
            if (!confirmado) return ResultadoReimportacion.SinConfirmacion(diagnostico.diagnosticar(estado))
            return when (val generacion = generacionParaReimportar(estado, ahora)) {
                is GeneracionReimportacion.NoPermitida -> ResultadoReimportacion.FaseInvalida(generacion.fase)
                is GeneracionReimportacion.Rechazada -> ResultadoReimportacion.Rechazada(generacion.motivo)
                is GeneracionReimportacion.Lista -> importarEnGeneracion(listaId, generacion.generacion, entrada, ahora)
            }
        }

        private suspend fun generacionParaReimportar(
            estado: EstadoIndiceHmac,
            ahora: Instant,
        ): GeneracionReimportacion =
            when (estado.fase) {
                FaseIndiceHmac.RECUPERACION_PENDIENTE -> {
                    val objetivo = estado.generacionActiva + 1
                    when (val inicio = indice.iniciarReconstruccion(objetivo, ahora)) {
                        is ResultadoTransicion.Rechazada -> GeneracionReimportacion.Rechazada(inicio.motivo)
                        is ResultadoTransicion.Ok -> GeneracionReimportacion.Lista(objetivo)
                    }
                }
                FaseIndiceHmac.RECUPERACION_EN_CURSO ->
                    estado.generacionObjetivo
                        ?.let(GeneracionReimportacion::Lista)
                        ?: GeneracionReimportacion.NoPermitida(estado.fase)
                FaseIndiceHmac.OPERATIVO, FaseIndiceHmac.BLOQUEADO_PARCIAL ->
                    GeneracionReimportacion.NoPermitida(estado.fase)
            }

        private suspend fun importarEnGeneracion(
            listaId: Long,
            generacionObjetivo: Int,
            entrada: InputStream,
            ahora: Instant,
        ): ResultadoReimportacion {
            val raizObjetivo = claves.crearClaveHmac(generacionObjetivo)
            val claveOperativa = operativas.hmacOperativa(raizObjetivo)
            val importado =
                withContext(Dispatchers.IO) {
                    ImportadorM3U.importar(
                        entrada = entrada,
                        claveHmac = claveOperativa,
                        generacionHmac = generacionObjetivo,
                    )
                }
            if (importado.canales.isEmpty()) {
                return ResultadoReimportacion.Fallida(importado.errores.firstOrNull()?.codigo?.codigo)
            }
            val resumen = actualizacion.actualizarConImportado(listaId, importado)
            resumen.error?.let { return ResultadoReimportacion.Fallida(it) }
            return ResultadoReimportacion.Aplicada(
                generacionObjetivo = generacionObjetivo,
                estado = indice.estado(ahora),
                resumen = resumen,
            )
        }

        private suspend fun ejecutar(ahora: Instant): ResultadoPreparacion =
            when (val resultado = reconstructor.reconstruir(ahora)) {
                is ResultadoReconstruccion.Ok -> ResultadoPreparacion.Completada(resultado.estado)
                is ResultadoReconstruccion.Rechazada -> ResultadoPreparacion.Rechazada(resultado.motivo)
            }
    }

/** Generación objetivo que la reimportación puede usar según la fase actual. */
private sealed interface GeneracionReimportacion {
    data class Lista(val generacion: Int) : GeneracionReimportacion

    data class NoPermitida(val fase: FaseIndiceHmac) : GeneracionReimportacion

    data class Rechazada(val motivo: MotivoTransicion) : GeneracionReimportacion
}

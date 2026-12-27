package com.copernicotv.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.copernicotv.app.data.AbrirDocumento
import com.copernicotv.app.data.CoordinadorRecuperacionHmac
import com.copernicotv.app.data.DiagnosticoRecuperacion
import com.copernicotv.app.data.ListaReimportable
import com.copernicotv.app.data.ReimportacionListasRepositorio
import com.copernicotv.app.data.ResultadoPreparacion
import com.copernicotv.app.data.ResultadoReimportacion
import com.copernicotv.app.data.ResultadoReingreso
import com.copernicotv.app.data.tieneContenidoNoBlanco
import com.copernicotv.core.hmac.FaseIndiceHmac
import com.copernicotv.core.hmac.HmacPendiente
import com.copernicotv.core.hmac.MotivoTransicion
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import javax.inject.Inject

/** Reimportación elegida a la espera de confirmación explícita. */
data class ReimportacionPendiente(
    val lista: ListaReimportable,
    val uri: Uri,
)

/** Último resultado de una acción de recuperación, en forma tipada. */
sealed interface AvisoRecuperacion {
    data object RecuperacionCompletada : AvisoRecuperacion

    data class RecuperacionPendiente(
        val filasPendientes: Int,
    ) : AvisoRecuperacion

    data class RequiereReimportacion(
        val diagnostico: DiagnosticoRecuperacion,
    ) : AvisoRecuperacion

    data object FaseInvalida : AvisoRecuperacion

    data class Rechazada(
        val motivo: MotivoTransicion,
    ) : AvisoRecuperacion

    data class ReimportacionAplicada(
        val lista: String,
        val nuevas: Int,
        val actualizadas: Int,
    ) : AvisoRecuperacion

    data class ReimportacionFallida(
        val codigo: String?,
    ) : AvisoRecuperacion

    data object ReimportacionNoPermitida : AvisoRecuperacion

    data object ArchivoIlegible : AvisoRecuperacion

    data object ReingresoAplicado : AvisoRecuperacion

    data class ReingresoRechazado(
        val motivo: String,
    ) : AvisoRecuperacion

    data class Error(
        val detalle: String?,
    ) : AvisoRecuperacion
}

/** Clave estable de una fila pendiente para guardar su borrador en pantalla. */
typealias ClaveReingreso = Triple<String, Long, String>

/** Estado de la pantalla de recuperación del índice HMAC (mejora #9, S7). */
data class RecuperacionHmacUiState(
    val cargando: Boolean = true,
    val fase: FaseIndiceHmac? = null,
    val diagnostico: DiagnosticoRecuperacion? = null,
    val pendientes: List<HmacPendiente> = emptyList(),
    val listas: List<ListaReimportable> = emptyList(),
    val borradores: Map<ClaveReingreso, String> = emptyMap(),
    val trabajando: Boolean = false,
    val confirmacionPreparacion: Boolean = false,
    val reimportacionPendiente: ReimportacionPendiente? = null,
    val aviso: AvisoRecuperacion? = null,
) {
    /** Falta la raíz AES o la clave de datos: solo la reimportación recupera el catálogo. */
    val requiereReimportacion: Boolean
        get() = diagnostico?.requiereReimportacion == true

    /** La fase admite abrir o retomar la recuperación. */
    val enRecuperacion: Boolean
        get() = fase == FaseIndiceHmac.RECUPERACION_PENDIENTE || fase == FaseIndiceHmac.RECUPERACION_EN_CURSO

    /** El botón «Preparar recuperación» puede habilitarse con las claves actuales. */
    val puedePreparar: Boolean
        get() = !cargando && !trabajando && enRecuperacion && diagnostico?.puedeReconstruir == true

    /** El camino de reimportación está disponible mientras la recuperación siga abierta. */
    val puedeReimportar: Boolean
        get() = !cargando && !trabajando && enRecuperacion && listas.isNotEmpty()
}

/**
 * ViewModel de la recuperación del índice HMAC (mejora #9, S7).
 *
 * Toda acción que modifica estado, claves o catálogo exige un paso explícito
 * de confirmación en el estado: [solicitarPreparacion] /
 * [confirmarPreparacion] y [elegirArchivoParaLista] / [confirmarReimportacion].
 * Las lecturas de situación y listas son de solo lectura y no crean claves.
 */
@HiltViewModel
class RecuperacionHmacViewModel
    @Inject
    constructor(
        private val coordinador: CoordinadorRecuperacionHmac,
        private val listas: ReimportacionListasRepositorio,
        private val archivos: AbrirDocumento,
    ) : ViewModel() {
        private val mutable = MutableStateFlow(RecuperacionHmacUiState())

        val estado: StateFlow<RecuperacionHmacUiState> = mutable.asStateFlow()

        init {
            recargar()
        }

        /** Relee situación, pendientes y listas sin modificar índice ni claves. */
        fun recargar() {
            viewModelScope.launch {
                try {
                    refrescar(aviso = null)
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (error: Exception) {
                    mutable.update {
                        it.copy(cargando = false, trabajando = false, aviso = AvisoRecuperacion.Error(error.message))
                    }
                }
            }
        }

        /** Abre la confirmación explícita de preparar la recuperación. */
        fun solicitarPreparacion() {
            if (!mutable.value.puedePreparar) return
            mutable.update { it.copy(confirmacionPreparacion = true, aviso = null) }
        }

        /** Cierra la confirmación sin ejecutar nada. */
        fun cancelarConfirmacion() {
            mutable.update { it.copy(confirmacionPreparacion = false) }
        }

        /** Ejecuta la recuperación solo si la confirmación estaba abierta. */
        fun confirmarPreparacion() {
            val actual = mutable.value
            if (!actual.confirmacionPreparacion || actual.trabajando) return
            mutable.update { it.copy(confirmacionPreparacion = false, trabajando = true, aviso = null) }
            viewModelScope.launch {
                try {
                    val aviso = avisoDePreparacion(coordinador.prepararRecuperacion(confirmado = true))
                    refrescar(aviso)
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (error: Exception) {
                    mutable.update {
                        it.copy(trabajando = false, aviso = AvisoRecuperacion.Error(error.message))
                    }
                }
            }
        }

        /** Guarda el borrador del valor original de una fila pendiente. */
        fun cambiarBorrador(
            pendiente: HmacPendiente,
            valor: String,
        ) {
            mutable.update { it.copy(borradores = it.borradores + (pendiente.claveUnica to valor)) }
        }

        /** Reingresa una fila pendiente con el valor original escrito por el usuario. */
        fun reingresarPendiente(pendiente: HmacPendiente) {
            val actual = mutable.value
            if (actual.trabajando) return
            val valor = actual.borradores[pendiente.claveUnica]?.trim().orEmpty()
            if (valor.isEmpty()) return
            mutable.update { it.copy(trabajando = true, aviso = null) }
            viewModelScope.launch {
                try {
                    val aviso =
                        when (val resultado = coordinador.reingresar(pendiente, valor)) {
                            is ResultadoReingreso.Ok -> AvisoRecuperacion.ReingresoAplicado
                            is ResultadoReingreso.Rechazada -> AvisoRecuperacion.ReingresoRechazado(resultado.motivo)
                        }
                    refrescar(aviso, borradores = mutable.value.borradores - pendiente.claveUnica)
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (error: Exception) {
                    mutable.update {
                        it.copy(trabajando = false, aviso = AvisoRecuperacion.Error(error.message))
                    }
                }
            }
        }

        /**
         * Comprueba en streaming que el archivo M3U elegido para una Lista
         * tiene contenido y deja la reimportación pendiente de confirmación.
         * No toca el índice ni el catálogo.
         */
        fun elegirArchivoParaLista(
            listaId: Long,
            uri: Uri,
        ) {
            val actual = mutable.value
            if (!actual.puedeReimportar || actual.reimportacionPendiente != null) return
            val lista = actual.listas.firstOrNull { it.id == listaId } ?: return
            mutable.update { it.copy(trabajando = true, aviso = null) }
            viewModelScope.launch {
                try {
                    val legible =
                        withContext(Dispatchers.IO) {
                            archivos.abrir(uri)?.use { flujo -> flujo.tieneContenidoNoBlanco() } == true
                        }
                    if (!legible) {
                        mutable.update { it.copy(trabajando = false, aviso = AvisoRecuperacion.ArchivoIlegible) }
                        return@launch
                    }
                    mutable.update {
                        it.copy(
                            trabajando = false,
                            reimportacionPendiente = ReimportacionPendiente(lista, uri),
                        )
                    }
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (error: Exception) {
                    mutable.update {
                        it.copy(trabajando = false, aviso = AvisoRecuperacion.Error(error.message))
                    }
                }
            }
        }

        /** Descarta la reimportación preparada sin ejecutarla. */
        fun cancelarReimportacion() {
            mutable.update { it.copy(reimportacionPendiente = null) }
        }

        /** Ejecuta la reimportación confirmada de la Lista elegida. */
        fun confirmarReimportacion() {
            val actual = mutable.value
            val pendiente = actual.reimportacionPendiente ?: return
            if (actual.trabajando) return
            mutable.update { it.copy(reimportacionPendiente = null, trabajando = true, aviso = null) }
            viewModelScope.launch {
                try {
                    val aviso =
                        withContext(Dispatchers.IO) {
                            val flujo = archivos.abrir(pendiente.uri)
                            if (flujo == null) {
                                AvisoRecuperacion.ArchivoIlegible
                            } else {
                                flujo.use { entrada -> avisoDeReimportacion(pendiente, entrada) }
                            }
                        }
                    refrescar(aviso)
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (error: Exception) {
                    mutable.update {
                        it.copy(trabajando = false, aviso = AvisoRecuperacion.Error(error.message))
                    }
                }
            }
        }

        /** Limpia el último aviso de la pantalla. */
        fun olvidarAviso() {
            mutable.update { it.copy(aviso = null) }
        }

        private suspend fun refrescar(
            aviso: AvisoRecuperacion?,
            borradores: Map<ClaveReingreso, String>? = null,
        ) {
            val situacion = coordinador.situacion()
            val listasReimportables = cargarListas()
            mutable.update { estado ->
                estado.copy(
                    cargando = false,
                    trabajando = false,
                    fase = situacion.estado.fase,
                    diagnostico = situacion.diagnostico,
                    pendientes = situacion.pendientes,
                    listas = listasReimportables,
                    borradores = borradores ?: estado.borradores,
                    aviso = aviso,
                )
            }
        }

        private suspend fun avisoDeReimportacion(
            pendiente: ReimportacionPendiente,
            entrada: InputStream,
        ): AvisoRecuperacion =
            when (
                val resultado =
                    coordinador.reimportarLista(
                        listaId = pendiente.lista.id,
                        entrada = entrada,
                        confirmado = true,
                    )
            ) {
                is ResultadoReimportacion.Aplicada ->
                    AvisoRecuperacion.ReimportacionAplicada(
                        lista = pendiente.lista.nombre,
                        nuevas = resultado.resumen.nuevas,
                        actualizadas = resultado.resumen.actualizadas,
                    )
                is ResultadoReimportacion.Fallida -> AvisoRecuperacion.ReimportacionFallida(resultado.codigo)
                is ResultadoReimportacion.FaseInvalida,
                is ResultadoReimportacion.Rechazada,
                is ResultadoReimportacion.SinConfirmacion,
                -> AvisoRecuperacion.ReimportacionNoPermitida
            }

        private suspend fun cargarListas(): List<ListaReimportable> = listas.listar()

        private fun avisoDePreparacion(resultado: ResultadoPreparacion): AvisoRecuperacion =
            when (resultado) {
                is ResultadoPreparacion.Completada ->
                    if (resultado.estado.fase == FaseIndiceHmac.OPERATIVO) {
                        AvisoRecuperacion.RecuperacionCompletada
                    } else {
                        AvisoRecuperacion.RecuperacionPendiente(resultado.estado.filasPendientes.toInt())
                    }
                is ResultadoPreparacion.RequiereReimportacion ->
                    AvisoRecuperacion.RequiereReimportacion(resultado.diagnostico)
                is ResultadoPreparacion.Rechazada -> AvisoRecuperacion.Rechazada(resultado.motivo)
                is ResultadoPreparacion.FaseInvalida -> AvisoRecuperacion.FaseInvalida
                is ResultadoPreparacion.SinConfirmacion -> AvisoRecuperacion.FaseInvalida
            }
    }

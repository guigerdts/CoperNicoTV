package com.copernicotv.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import com.copernicotv.app.data.AsociacionRepositorio
import com.copernicotv.app.data.AsociacionVista
import com.copernicotv.app.data.CanalCuadricula
import com.copernicotv.app.data.CanalGuia
import com.copernicotv.app.data.CanalGuiaFila
import com.copernicotv.app.data.CanalOpcion
import com.copernicotv.app.data.CargadorLogo
import com.copernicotv.app.data.GuiaRepositorio
import com.copernicotv.app.data.ProgramaGuia
import com.copernicotv.app.data.ResultadoLote
import com.copernicotv.core.epg.ClaseCoincidencia
import com.copernicotv.core.epg.EstadoAsociacion
import com.copernicotv.core.epg.ventanaDia
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/** Fuente de guía expuesta a la UI sin sus columnas cifradas. */
data class FuenteGuiaOpcion(
    val id: Long,
    val nombre: String,
    /** Estado de la última actualización: sin actualizar, correcta o con error. */
    val estado: String,
    val ultimaActualizacionEn: Instant?,
    val ultimoErrorCodigo: String?,
)

/** Acción en lote pendiente de confirmación en el diálogo (S10). */
enum class AccionLote {
    CONFIRMAR_TODAS,
    CONFIRMAR_SELECCIONADAS,
    REVOCAR_SELECCIONADAS,
}

/** Lote de Asociaciones listo para confirmar tras mostrar su cantidad (S10). */
data class LotePendiente(
    val accion: AccionLote,
    val ids: List<Long>,
    val cantidad: Int,
)

/** Avance de una operación en lote sobre Asociaciones (S10). */
data class ProgresoLote(
    val hechos: Int,
    val total: Int,
)

/** Resultado visible de una operación en lote; habilita «Deshacer» (S10). */
data class ResultadoLoteUi(
    val afectadas: Int,
    val puedeDeshacer: Boolean,
)

/** Estado de la pantalla de Guía (E5-T5). */
data class GuiaUiState(
    val cargando: Boolean = true,
    val fuentes: List<FuenteGuiaOpcion> = emptyList(),
    val fuenteSeleccionadaId: Long? = null,
    val canales: List<CanalGuiaFila> = emptyList(),
    val pendientes: List<AsociacionVista> = emptyList(),
    /** Coincidencia exacta o dudosa de cada pendiente (S10). */
    val clasePendientes: Map<Long, ClaseCoincidencia> = emptyMap(),
    /** Texto del buscador de pendientes (S10). */
    val consultaPendientes: String = "",
    /** Pendientes marcadas con la casilla para operar en lote (S10). */
    val seleccionadas: Set<Long> = emptySet(),
    /** Lote a la espera de confirmación con su cantidad ya calculada (S10). */
    val lotePendiente: LotePendiente? = null,
    /** Avance mientras corre una operación en lote (S10). */
    val progresoLote: ProgresoLote? = null,
    /** Resultado de la última operación en lote, con «Deshacer» (S10). */
    val resultadoLote: ResultadoLoteUi? = null,
    val canalesCatalogo: List<CanalOpcion> = emptyList(),
    /** El selector acotado tiene más resultados que los mostrados (H-05). */
    val hayMasCanales: Boolean = false,
    /** Día local visible en la cuadrícula horaria (S6). */
    val diaSeleccionado: LocalDate? = null,
    /** Filas de la cuadrícula horaria del día elegido (S6). */
    val cuadricula: List<CanalCuadricula> = emptyList(),
    /** Categoría activa del filtro de la cuadrícula; `null` muestra todas (S6). */
    val categoriaFiltro: String? = null,
    /** Solo Canales favoritos en la cuadrícula (S6). */
    val soloFavoritos: Boolean = false,
    /** Contador que pide a la UI desplazarse hasta «ahora» (S6). */
    val irAhoraSolicitado: Int = 0,
    val canalSeleccionado: CanalGuia? = null,
    val detalle: ProgramaGuia? = null,
    val error: String? = null,
)

/**
 * Pantalla de Guía (E5-T5).
 *
 * La lista principal muestra actual/siguiente por Canal (S25); abrir un Canal
 * crea la vista temporal paginada de 24 h (S26); el detalle muestra título,
 * inicio, fin y descripción en hora local (S28). Las Asociaciones `propuesta`,
 * `sospechosa` o `ausente` se ofrecen para resolución manual (S27d/S27e).
 */
@Suppress("TooManyFunctions")
@HiltViewModel
class GuiaViewModel
    @Inject
    constructor(
        private val guia: GuiaRepositorio,
        private val asociaciones: AsociacionRepositorio,
        private val logo: CargadorLogo,
    ) : ViewModel() {
        private val _estado = MutableStateFlow(GuiaUiState())
        val estado: StateFlow<GuiaUiState> = _estado.asStateFlow()

        private val _programas: MutableStateFlow<Flow<PagingData<ProgramaGuia>>> =
            MutableStateFlow(flowOf(PagingData.empty()))
        val programas: StateFlow<Flow<PagingData<ProgramaGuia>>> = _programas.asStateFlow()

        /** Reloj inyectable para pruebas de ventana temporal. */
        internal var reloj: () -> Instant = Instant::now

        /** Zona horaria de la cuadrícula; inyectable para pruebas de día local. */
        internal var zona: ZoneId = ZoneId.systemDefault()

        init {
            cargar()
        }

        fun recargar() {
            cargar()
        }

        /** Logo del Canal bajo demanda para las tarjetas de pendientes (S10). */
        suspend fun logoDe(canalId: Long): ByteArray? = logo.cargar(canalId)

        fun seleccionarFuente(fuenteGuiaId: Long) {
            ultimoLote = null
            _estado.update {
                it.copy(
                    fuenteSeleccionadaId = fuenteGuiaId,
                    canalSeleccionado = null,
                    seleccionadas = emptySet(),
                    lotePendiente = null,
                    resultadoLote = null,
                    cuadricula = emptyList(),
                )
            }
            _programas.value = flowOf(PagingData.empty())
            cargar()
        }

        fun buscarPendientes(consulta: String) {
            _estado.update { it.copy(consultaPendientes = consulta) }
        }

        /** Marca o desmarca una pendiente; ignora ids que ya no están pendientes. */
        fun alternarSeleccion(id: Long) {
            _estado.update { estado ->
                if (estado.pendientes.none { it.id == id }) return@update estado
                val seleccion = estado.seleccionadas
                val nuevas = if (id in seleccion) seleccion - id else seleccion + id
                estado.copy(seleccionadas = nuevas)
            }
        }

        /** Prepara «Confirmar todas» incluyendo solo las coincidencias exactas. */
        fun solicitarConfirmarTodas() {
            val estado = _estado.value
            val ids =
                estado.pendientes
                    .filter { estado.clasePendientes[it.id] == ClaseCoincidencia.EXACTA }
                    .map { it.id }
            if (ids.isEmpty()) return
            _estado.update {
                it.copy(lotePendiente = LotePendiente(AccionLote.CONFIRMAR_TODAS, ids, ids.size))
            }
        }

        fun solicitarConfirmarSeleccionadas() {
            solicitarSobreSeleccion(AccionLote.CONFIRMAR_SELECCIONADAS)
        }

        fun solicitarRevocarSeleccionadas() {
            solicitarSobreSeleccion(AccionLote.REVOCAR_SELECCIONADAS)
        }

        private fun solicitarSobreSeleccion(accion: AccionLote) {
            val estado = _estado.value
            val ids = estado.pendientes.map { it.id }.filter { it in estado.seleccionadas }
            if (ids.isEmpty()) return
            _estado.update { it.copy(lotePendiente = LotePendiente(accion, ids, ids.size)) }
        }

        fun cancelarLotePendiente() {
            _estado.update { it.copy(lotePendiente = null) }
        }

        /** Ejecuta el lote confirmado, muestra progreso y recarga la guía al terminar. */
        fun confirmarLotePendiente() {
            val lote = _estado.value.lotePendiente ?: return
            _estado.update {
                it.copy(
                    lotePendiente = null,
                    progresoLote = ProgresoLote(0, lote.cantidad),
                    error = null,
                )
            }
            viewModelScope.launch {
                try {
                    val progreso: (Int, Int) -> Unit = { hechos, total ->
                        _estado.update { it.copy(progresoLote = ProgresoLote(hechos, total)) }
                    }
                    val resultado =
                        when (lote.accion) {
                            AccionLote.CONFIRMAR_TODAS, AccionLote.CONFIRMAR_SELECCIONADAS ->
                                asociaciones.confirmarLote(lote.ids, progreso)
                            AccionLote.REVOCAR_SELECCIONADAS ->
                                asociaciones.revocarLote(lote.ids, progreso)
                        }
                    ultimoLote = resultado
                    _estado.update {
                        it.copy(
                            resultadoLote = ResultadoLoteUi(resultado.afectadas, resultado.puedeDeshacer),
                            progresoLote = null,
                            seleccionadas = it.seleccionadas - lote.ids.toSet(),
                        )
                    }
                    cargar()
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (_: Exception) {
                    _estado.update { it.copy(progresoLote = null, error = ERROR_ASOCIACION) }
                }
            }
        }

        /** Restaura las Asociaciones tal como estaban antes del último lote. */
        fun deshacerLote() {
            val resultado = ultimoLote ?: return
            viewModelScope.launch {
                try {
                    asociaciones.restaurarLote(resultado)
                    ultimoLote = null
                    _estado.update { it.copy(resultadoLote = null) }
                    cargar()
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (_: Exception) {
                    _estado.update { it.copy(error = ERROR_ASOCIACION) }
                }
            }
        }

        private var ultimoLote: ResultadoLote? = null

        /** Cambia el día de la cuadrícula y recarga sus programas (S6). */
        fun seleccionarDia(dia: LocalDate) {
            if (_estado.value.diaSeleccionado == dia) return
            _estado.update { it.copy(diaSeleccionado = dia) }
            recargarCuadricula()
        }

        fun diaAnterior() {
            seleccionarDia((_estado.value.diaSeleccionado ?: hoyLocal()).minusDays(1))
        }

        fun diaSiguiente() {
            seleccionarDia((_estado.value.diaSeleccionado ?: hoyLocal()).plusDays(1))
        }

        /**
         * Vuelve al día de hoy y pide a la UI desplazarse a la línea de «ahora»
         * (S6). Recarga la programación porque pudo actualizarse mientras se
         * miraba otro día.
         */
        fun irAhora() {
            _estado.update {
                it.copy(
                    diaSeleccionado = hoyLocal(),
                    irAhoraSolicitado = it.irAhoraSolicitado + 1,
                )
            }
            recargarCuadricula()
        }

        /** Elige la categoría del filtro; la misma categoría la desactiva (S6). */
        fun seleccionarCategoria(categoria: String?) {
            _estado.update {
                val nueva = categoria?.takeIf { valor -> valor.isNotBlank() }
                it.copy(categoriaFiltro = if (it.categoriaFiltro == nueva) null else nueva)
            }
        }

        fun alternarSoloFavoritos() {
            _estado.update { it.copy(soloFavoritos = !it.soloFavoritos) }
        }

        private var trabajoCuadricula: Job? = null

        private fun recargarCuadricula() {
            val dia = _estado.value.diaSeleccionado ?: hoyLocal()
            val seleccionada = _estado.value.fuenteSeleccionadaId
            trabajoCuadricula?.cancel()
            trabajoCuadricula =
                viewModelScope.launch {
                    try {
                        val ventana = ventanaDia(dia, zona)
                        val filas =
                            if (seleccionada != null) {
                                guia.cuadricula(seleccionada, ventana.inicio, ventana.fin)
                            } else {
                                emptyList()
                            }
                        if (_estado.value.diaSeleccionado == dia) {
                            _estado.update { it.copy(cuadricula = filas) }
                        }
                    } catch (cancelacion: CancellationException) {
                        throw cancelacion
                    } catch (_: Exception) {
                        _estado.update { it.copy(error = ERROR_CARGA) }
                    }
                }
        }

        private fun hoyLocal(): LocalDate = reloj().atZone(zona).toLocalDate()

        fun abrirCanal(canal: CanalGuia) {
            _estado.update { it.copy(canalSeleccionado = canal, detalle = null) }
            viewModelScope.launch {
                val ahora = reloj()
                val hasta = ahora.plus(VENTANA_HORAS, ChronoUnit.HOURS)
                val flujo =
                    guia.paginado(
                        canalId = canal.canalId,
                        desde = ahora,
                        hasta = hasta,
                        fuenteGuiaId = _estado.value.fuenteSeleccionadaId,
                    )
                _programas.value = flujo ?: flowOf(PagingData.empty())
            }
        }

        fun volverAlListado() {
            _estado.update { it.copy(canalSeleccionado = null, detalle = null) }
            _programas.value = flowOf(PagingData.empty())
        }

        fun abrirDetalle(programa: ProgramaGuia) {
            _estado.update { it.copy(detalle = programa) }
        }

        fun cerrarDetalle() {
            _estado.update { it.copy(detalle = null) }
        }

        fun confirmarAsociacion(id: Long) {
            mutarAsociacion { asociaciones.confirmar(id) }
        }

        fun editarAsociacion(
            id: Long,
            nuevoCanalId: Long,
        ) {
            mutarAsociacion { asociaciones.editar(id, nuevoCanalId) }
        }

        fun revocarAsociacion(id: Long) {
            mutarAsociacion { asociaciones.revocar(id) }
        }

        private fun mutarAsociacion(operacion: suspend () -> AsociacionVista?) {
            viewModelScope.launch {
                try {
                    operacion()
                    ultimoLote = null
                    _estado.update { it.copy(resultadoLote = null, lotePendiente = null) }
                    cargar()
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (_: Exception) {
                    _estado.update { it.copy(error = ERROR_ASOCIACION) }
                }
            }
        }

        private fun cargar() {
            viewModelScope.launch {
                _estado.update { it.copy(cargando = true, error = null) }
                try {
                    val fuentes =
                        guia.fuentesGuia().map {
                            FuenteGuiaOpcion(
                                id = it.id,
                                nombre = it.nombre,
                                estado = it.estado.orEmpty(),
                                ultimaActualizacionEn = it.ultimaActualizacionEn,
                                ultimoErrorCodigo = it.ultimoErrorCodigo,
                            )
                        }
                    val seleccionada =
                        _estado.value.fuenteSeleccionadaId
                            ?.takeIf { id -> fuentes.any { it.id == id } }
                            ?: fuentes.firstOrNull()?.id
                    val ahora = reloj()
                    val canales =
                        if (seleccionada != null) {
                            // Repara propuestas heurísticas heredadas antes de
                            // listar; sin esto una guía ya publicada sigue
                            // apareciendo vacía hasta reimportar el XMLTV.
                            asociaciones.confirmarPropuestasUnicas(seleccionada)
                            guia.canalesConGuia(seleccionada, ahora)
                        } else {
                            emptyList()
                        }
                    val dia = _estado.value.diaSeleccionado ?: hoyLocal()
                    val ventana = ventanaDia(dia, zona)
                    val cuadricula =
                        if (seleccionada != null) {
                            guia.cuadricula(seleccionada, ventana.inicio, ventana.fin)
                        } else {
                            emptyList()
                        }
                    val pendientes =
                        if (seleccionada != null) {
                            asociaciones.listar(seleccionada).filter { it.estado in ESTADOS_POR_RESOLVER }
                        } else {
                            emptyList()
                        }
                    val clases = asociaciones.clasificar(pendientes)
                    val idsPendientes = pendientes.map { it.id }.toSet()
                    _estado.update { actual ->
                        val diaVigente = actual.diaSeleccionado ?: dia
                        actual.copy(
                            cargando = false,
                            fuentes = fuentes,
                            fuenteSeleccionadaId = seleccionada,
                            canales = canales,
                            pendientes = pendientes,
                            clasePendientes = clases,
                            seleccionadas = actual.seleccionadas intersect idsPendientes,
                            diaSeleccionado = diaVigente,
                            cuadricula = if (diaVigente == dia) cuadricula else actual.cuadricula,
                            error = null,
                        )
                    }
                    if (_estado.value.diaSeleccionado != dia) {
                        recargarCuadricula()
                    }
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (_: Exception) {
                    _estado.update { it.copy(cargando = false, error = ERROR_CARGA) }
                }
            }
        }

        /**
         * Búsqueda incremental del selector de Asociación (H-05, S14).
         *
         * Cancela la consulta anterior antes de lanzar la siguiente: una
         * escritura rápida nunca deja resultados viejos compitiendo con los
         * nuevos. El retardo agrupa pulsaciones y evita una consulta por tecla.
         */
        fun buscarCanales(consulta: String) {
            busqueda?.cancel()
            busqueda =
                viewModelScope.launch {
                    delay(RETARDO_BUSQUEDA_MS)
                    try {
                        val pagina = asociaciones.canalesCatalogo(consulta)
                        _estado.update {
                            it.copy(canalesCatalogo = pagina.opciones, hayMasCanales = pagina.hayMas)
                        }
                    } catch (cancelacion: CancellationException) {
                        throw cancelacion
                    } catch (_: Exception) {
                        _estado.update { it.copy(canalesCatalogo = emptyList(), hayMasCanales = false) }
                    }
                }
        }

        private var busqueda: Job? = null

        private companion object {
            const val VENTANA_HORAS = 24L
            const val RETARDO_BUSQUEDA_MS = 250L
            const val ERROR_CARGA = "guia_carga_fallida"
            const val ERROR_ASOCIACION = "guia_asociacion_fallida"

            /**
             * Estados que la pantalla ofrece para resolver (S27d/S27e).
             *
             * `PROPUESTA` nace de la heurística por `tvg-id`; sin incluirla, una
             * guía publicada correctamente queda invisible para el usuario.
             */
            val ESTADOS_POR_RESOLVER =
                setOf(
                    EstadoAsociacion.PROPUESTA,
                    EstadoAsociacion.SOSPECHOSA,
                    EstadoAsociacion.AUSENTE,
                )
        }
    }

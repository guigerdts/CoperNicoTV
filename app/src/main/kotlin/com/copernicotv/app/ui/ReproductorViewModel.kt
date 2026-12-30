package com.copernicotv.app.ui

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.copernicotv.app.data.BusquedaCatalogoRepositorio
import com.copernicotv.app.data.DiagnosticoRepositorio
import com.copernicotv.app.data.FavoritosRepositorio
import com.copernicotv.app.data.HistorialRepositorio
import com.copernicotv.app.data.PreferenciasReproduccion
import com.copernicotv.app.data.ProgramaActual
import com.copernicotv.app.data.RepositorioPreferenciasPista
import com.copernicotv.app.data.RepositorioPreferenciasReproduccion
import com.copernicotv.app.data.ReproductorRepositorio
import com.copernicotv.app.data.ResultadoStream
import com.copernicotv.app.player.AccionesImagen
import com.copernicotv.app.player.DiagnosticoReproductor
import com.copernicotv.app.player.DireccionZapeo
import com.copernicotv.app.player.EstadoPistas
import com.copernicotv.app.player.EstadoReproductor
import com.copernicotv.app.player.EstadoSesion
import com.copernicotv.app.player.FabricaConectividad
import com.copernicotv.app.player.ModoAspecto
import com.copernicotv.app.player.PASO_VOLUMEN
import com.copernicotv.app.player.PistaDisponible
import com.copernicotv.app.player.PoliticaReintentos
import com.copernicotv.app.player.PreferenciaPista
import com.copernicotv.app.player.PreferenciasPista
import com.copernicotv.app.player.RegistroHistorial
import com.copernicotv.app.player.SesionMedia3
import com.copernicotv.app.player.canalVecino
import com.copernicotv.app.player.construirDiagnostico
import com.copernicotv.app.player.limitarVolumen
import com.copernicotv.app.player.sanearUrl
import com.copernicotv.core.player.ConfiguracionImagen
import com.copernicotv.core.player.ProtocoloStream
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado de la pantalla de reproducción (E6-T1, ampliado en E6-T2). */
sealed interface ReproductorUiState {
    data object Cargando : ReproductorUiState

    /**
     * Canal resuelto y con su sesión Media3 abierta.
     *
     * La URL original no vive en este estado: solo se conserva su versión
     * saneada (esquema, host y puerto). Un log accidental del estado no puede
     * exponer la credencial del flujo (S57a).
     */
    data class Listo(
        val canalId: Long,
        val nombre: String?,
        val urlSaneada: String,
        val protocolo: ProtocoloStream,
        val programaActual: ProgramaActual? = null,
        val programaSiguiente: ProgramaActual? = null,
        val logo: ByteArray? = null,
    ) : ReproductorUiState {
        override fun toString(): String = "Listo(canalId=$canalId, protocolo=$protocolo)"
    }

    data class Error(val codigo: String) : ReproductorUiState
}

/**
 * Disponibilidad de zapeo del Canal activo (E6-T6).
 *
 * Se calcula contra el universo visible del Catálogo: un Canal sin anterior o
 * sin siguiente deshabilita su botón en lugar de envolver la navegación.
 */
data class ZapeoEstado(
    val tieneAnterior: Boolean = false,
    val tieneSiguiente: Boolean = false,
)

/**
 * Dueño de la sesión Media3 de un Canal (E6-T2).
 *
 * La sesión se crea una sola vez por Canal y sobrevive a los cambios de
 * configuración porque vive en el ViewModel, no en la composición. La pantalla
 * solo adjunta su superficie: rotar, cambiar de modo de aspecto o redimensionar
 * nunca recrea el motor ni reinicia la posición.
 */
@Suppress("TooManyFunctions")
@HiltViewModel
class ReproductorViewModel
    @Inject
    constructor(
        private val repositorio: ReproductorRepositorio,
        private val busqueda: BusquedaCatalogoRepositorio,
        @ApplicationContext private val contexto: Context,
        private val preferenciasPista: RepositorioPreferenciasPista,
        private val preferenciasReproduccion: RepositorioPreferenciasReproduccion,
        private val politicaReintentos: PoliticaReintentos,
        private val fabricaConectividad: FabricaConectividad,
        private val configuracionImagen: ConfiguracionImagen,
        private val registroDiagnosticos: DiagnosticoRepositorio,
        private val historial: HistorialRepositorio,
        private val favoritos: FavoritosRepositorio,
    ) : ViewModel() {
        private val _estado = MutableStateFlow<ReproductorUiState>(ReproductorUiState.Cargando)
        val estado: StateFlow<ReproductorUiState> = _estado.asStateFlow()

        private val _sesionEstado = MutableStateFlow(EstadoSesion())
        val sesionEstado: StateFlow<EstadoSesion> = _sesionEstado.asStateFlow()

        private val _estadoPistas = MutableStateFlow(EstadoPistas())
        val estadoPistas: StateFlow<EstadoPistas> = _estadoPistas.asStateFlow()

        private val _diagnostico = MutableStateFlow(DiagnosticoReproductor())
        val diagnostico: StateFlow<DiagnosticoReproductor> = _diagnostico.asStateFlow()

        private val _modoAspecto = MutableStateFlow(ModoAspecto.AJUSTAR)
        val modoAspecto: StateFlow<ModoAspecto> = _modoAspecto.asStateFlow()

        private val _controlesSecundariosVisibles = MutableStateFlow(true)
        val controlesSecundariosVisibles: StateFlow<Boolean> = _controlesSecundariosVisibles.asStateFlow()

        /** Volumen vigente en la escala 0..1 de Media3; no se persiste (E6-T6). */
        private val _volumen = MutableStateFlow(VOLUMEN_INICIAL)
        val volumen: StateFlow<Float> = _volumen.asStateFlow()

        /**
         * Brillo del reproductor en la escala 0..1 (S18). Solo superpone un
         * velo sobre el video: no cambia el brillo del sistema ni se persiste.
         */
        private val _brillo = MutableStateFlow(BRILLO_INICIAL)
        val brillo: StateFlow<Float> = _brillo.asStateFlow()

        /** Favorito del Canal vigente, para el botón de la zona superior (S7). */
        private val _esFavorito = MutableStateFlow(false)
        val esFavorito: StateFlow<Boolean> = _esFavorito.asStateFlow()

        /**
         * Contador de solicitudes de re-attach de la superficie (E7-T10, S5).
         *
         * El nivel RESTAURAR_SUPERFICIE de la escalera lo incrementa; la
         * pantalla observa el valor y, cuando cambia, desconecta y vuelve a
         * conectar el reproductor en la vista. Un contador evita depender de
         * instancias booleanas que ya estén en el valor objetivo.
         */
        private val _solicitudSuperficie = MutableStateFlow(0)
        val solicitudSuperficie: StateFlow<Int> = _solicitudSuperficie.asStateFlow()

        /** Acciones externas de la escalera de imagen que viven en la pantalla o aquí (S5). */
        private val accionesImagen =
            object : AccionesImagen {
                override fun restaurarSuperficie() {
                    _solicitudSuperficie.value += 1
                }

                override fun reconstruirSesion(posicionMs: Long) {
                    reconstruir(posicionMs)
                }
            }

        /** Disponibilidad de zapeo del Canal activo (E6-T6). */
        private val _zapeo = MutableStateFlow(ZapeoEstado())
        val zapeo: StateFlow<ZapeoEstado> = _zapeo.asStateFlow()

        /** Motor de la sesión activa; `null` mientras no hay sesión abierta. */
        val motor: ExoPlayer?
            get() = sesion?.reproductor

        private var sesion: SesionMedia3? = null
        private var canalCargado: Long? = null
        private var ultimoCanalId: Long? = null

        /**
         * Marca de entrada en el Historial de la sesión vigente (H-01). Vive en
         * el ViewModel, así que las recomposiciones de la pantalla no la tocan.
         */
        private val registroHistorial = RegistroHistorial()
        private var carga: Job? = null
        private var recolector: Job? = null
        private var recolectorPistas: Job? = null
        private var preferenciasActuales = PreferenciasPista()
        private var protocoloActual: ProtocoloStream? = null
        private var urlReproduccionActual: String? = null
        private var urlSaneadaActual: String? = null
        private var ultimoError: String? = null

        /**
         * Resuelve el Canal y abre su sesión. Es idempotente por Canal: una
         * recomposición o una actividad recreada no vuelven a abrir el motor.
         */
        fun cargar(canalId: Long) {
            // Una carga en curso para el mismo Canal ya es dueña de la sesión:
            // repetirla la liberaría y reiniciaría el presupuesto de S20.
            if (canalCargado == canalId && (sesion != null || carga?.isActive == true)) return
            ultimoCanalId = canalId
            canalCargado = canalId
            carga?.cancel()
            carga =
                viewModelScope.launch {
                    cerrarSesion()
                    _esFavorito.value = false
                    _estado.value = ReproductorUiState.Cargando
                    when (val resultado = repositorio.resolver(canalId)) {
                        is ResultadoStream.Ok -> {
                            val urlSaneada = sanearUrl(resultado.stream.url)
                            urlReproduccionActual = resultado.stream.url
                            protocoloActual = resultado.stream.protocolo
                            urlSaneadaActual = urlSaneada
                            ultimoError = null
                            val datos =
                                ReproductorUiState.Listo(
                                    canalId = resultado.stream.canalId,
                                    nombre = resultado.stream.nombre,
                                    urlSaneada = urlSaneada,
                                    protocolo = resultado.stream.protocolo,
                                )
                            actualizarDiagnostico(_sesionEstado.value, _estadoPistas.value)
                            preferenciasActuales =
                                runCatching { preferenciasPista.leer() }
                                    .getOrDefault(PreferenciasPista())
                            val reproduccion =
                                runCatching { preferenciasReproduccion.leer() }
                                    .getOrDefault(PreferenciasReproduccion())
                            _modoAspecto.value = reproduccion.modoAspecto
                            _controlesSecundariosVisibles.value = reproduccion.controlesSecundariosVisibles
                            val nueva =
                                abrirSesion(
                                    resultado.stream.url,
                                    resultado.stream.protocolo,
                                    preferenciasActuales,
                                    canalId = resultado.stream.canalId,
                                )
                            // El volumen vigente sobrevive al zapeo: la sesión
                            // nueva hereda el nivel actual (E6-T6).
                            nueva.fijarVolumen(_volumen.value)
                            // La fila de diagnóstico persistente abre con la
                            // sesión (E7-T10, S6a): sobrevive al cierre del
                            // reproductor.
                            registroDiagnosticos.abrir(
                                resultado.stream.canalId,
                                resultado.stream.nombre,
                                resultado.stream.url,
                            )
                            // Si la sesión falló antes de publicar el Canal, el
                            // error definitivo ya ganó: no lo pisamos con Listo.
                            if (sesion === nueva) {
                                _estado.value = datos
                                refrescarZapeo(resultado.stream.canalId)
                                cargarExtras(resultado.stream.canalId)
                            }
                        }
                        is ResultadoStream.Error -> {
                            _diagnostico.value =
                                DiagnosticoReproductor(
                                    fase = EstadoReproductor.ERROR,
                                    ultimoError = resultado.codigo,
                                )
                            _estado.value = ReproductorUiState.Error(resultado.codigo)
                            canalCargado = null
                        }
                    }
                }
        }

        /** Alterna play y pausa de la sesión activa. */
        fun alternar() {
            sesion?.alternar()
        }

        /** Reintenta abrir el Canal vigente tras un error definitivo. */
        fun reintentar() {
            val id = ultimoCanalId ?: return
            if (carga?.isActive == true) return
            cargar(id)
        }

        /** Alterna el Favorito del Canal vigente sin salir de la reproducción (S7). */
        fun alternarFavorito() {
            val canalId = canalCargado ?: return
            val nuevo = !_esFavorito.value
            _esFavorito.value = nuevo
            viewModelScope.launch {
                val resultado =
                    runCatching {
                        if (nuevo) favoritos.agregar(canalId) else favoritos.quitar(canalId)
                    }
                if (canalCargado == canalId && resultado.isFailure) {
                    _esFavorito.value = !nuevo
                }
            }
        }

        /** Zapea al Canal siguiente del Catálogo sin salir de la pantalla (E6-T6). */
        fun zapearSiguiente() = zapear(DireccionZapeo.SIGUIENTE)

        /** Zapea al Canal anterior del Catálogo sin salir de la pantalla (E6-T6). */
        fun zapearAnterior() = zapear(DireccionZapeo.ANTERIOR)

        /** Sube el volumen un paso, acotado a la escala de Media3 (E6-T6). */
        fun subirVolumen() = fijarVolumen(_volumen.value + PASO_VOLUMEN)

        /** Baja el volumen un paso, acotado a la escala de Media3 (E6-T6). */
        fun bajarVolumen() = fijarVolumen(_volumen.value - PASO_VOLUMEN)

        /** Fija el volumen y lo aplica a la sesión activa; no se persiste. */
        fun fijarVolumen(valor: Float) {
            val nuevo = limitarVolumen(valor)
            _volumen.value = nuevo
            sesion?.fijarVolumen(nuevo)
        }

        /** Fija el brillo del reproductor en 0..1 (S18), sin tocar el sistema. */
        fun fijarBrillo(valor: Float) {
            _brillo.value = limitarVolumen(valor)
        }

        /**
         * Consulta el universo de zapeo y carga el Canal vecino.
         *
         * El destino se calcula con el Canal vigente al resolverse la consulta,
         * de modo que dos zapeos consecutivos avanzan en orden. En los límites
         * de navegación o sin Canal cargado no hay destino: no se toca la
         * sesión y [cargar] reutiliza toda la maquinaria de sustitución.
         */
        private fun zapear(direccion: DireccionZapeo) {
            viewModelScope.launch {
                val vecinos = runCatching { busqueda.idsZapeo() }.getOrDefault(emptyList())
                val vigente = canalCargado ?: return@launch
                val destino = canalVecino(vecinos, vigente, direccion) ?: return@launch
                cargar(destino)
            }
        }

        /**
         * Recalcula la disponibilidad de zapeo tras una carga Ok.
         *
         * El guard contra `canalCargado` evita que un refresco en vuelo de un
         * zapeo anterior pise el estado del Canal actual (E6-T6).
         */
        private fun refrescarZapeo(canalId: Long) {
            viewModelScope.launch {
                val vecinos = runCatching { busqueda.idsZapeo() }.getOrDefault(emptyList())
                val programa =
                    runCatching { busqueda.programasActuales(listOf(canalId))[canalId] }.getOrNull()
                if (canalCargado != canalId) return@launch
                _zapeo.value =
                    ZapeoEstado(
                        tieneAnterior = canalVecino(vecinos, canalId, DireccionZapeo.ANTERIOR) != null,
                        tieneSiguiente = canalVecino(vecinos, canalId, DireccionZapeo.SIGUIENTE) != null,
                    )
                val vigente = _estado.value
                if (vigente is ReproductorUiState.Listo && vigente.canalId == canalId) {
                    _estado.value = vigente.copy(programaActual = programa)
                }
            }
        }

        /**
         * Carga los datos de la zona superior y el Favorito del Canal vigente
         * (S7): logo, programa siguiente y estado de Favorito. Cada dato llega
         * en su propio hilo para que una descarga lenta no frene a los demás.
         */
        private fun cargarExtras(canalId: Long) {
            viewModelScope.launch {
                val favorito = runCatching { favoritos.esFavorito(canalId) }.getOrDefault(false)
                if (canalCargado == canalId) _esFavorito.value = favorito
            }
            viewModelScope.launch {
                val logo = runCatching { busqueda.logoDe(canalId) }.getOrNull()
                if (canalCargado == canalId) {
                    actualizarListo(canalId) { it.copy(logo = logo) }
                }
            }
            viewModelScope.launch {
                val siguiente =
                    runCatching { busqueda.programasSiguientes(listOf(canalId))[canalId] }.getOrNull()
                if (canalCargado == canalId) {
                    actualizarListo(canalId) { it.copy(programaSiguiente = siguiente) }
                }
            }
        }

        private fun actualizarListo(
            canalId: Long,
            transformar: (ReproductorUiState.Listo) -> ReproductorUiState.Listo,
        ) {
            val vigente = _estado.value
            if (vigente is ReproductorUiState.Listo && vigente.canalId == canalId) {
                _estado.value = transformar(vigente)
            }
        }

        /** Desplaza la posición actual (positivo avanza, negativo retrocede). */
        fun desplazar(desplazamientoMs: Long) {
            sesion?.desplazar(desplazamientoMs)
        }

        /** Busca una posición absoluta del contenido. */
        fun buscarA(posicionMs: Long) {
            sesion?.buscarA(posicionMs)
        }

        /** Selecciona una pista de audio y la guarda como preferencia (D3). */
        fun seleccionarAudio(pista: PistaDisponible) {
            sesion?.seleccionarAudio(pista)
            guardarPreferencias(
                preferenciasActuales.copy(audio = PreferenciaPista.Pista(pista.idioma, pista.etiqueta)),
            )
        }

        /** Devuelve el audio a la selección automática y lo guarda (D3). */
        fun usarAudioAutomatico() {
            sesion?.usarAudioAutomatico()
            guardarPreferencias(preferenciasActuales.copy(audio = PreferenciaPista.Automatica))
        }

        /** Selecciona una pista de subtítulos y la guarda como preferencia (D3). */
        fun seleccionarSubtitulos(pista: PistaDisponible) {
            sesion?.seleccionarSubtitulos(pista)
            guardarPreferencias(
                preferenciasActuales.copy(subtitulos = PreferenciaPista.Pista(pista.idioma, pista.etiqueta)),
            )
        }

        /** Desactiva los subtítulos y guarda esa preferencia (S44). */
        fun desactivarSubtitulos() {
            sesion?.desactivarSubtitulos()
            guardarPreferencias(preferenciasActuales.copy(subtitulos = PreferenciaPista.Desactivada))
        }

        /** Devuelve los subtítulos a la selección automática y lo guarda (D3). */
        fun usarSubtitulosAutomaticos() {
            sesion?.usarSubtitulosAutomaticos()
            guardarPreferencias(preferenciasActuales.copy(subtitulos = PreferenciaPista.Automatica))
        }

        /** Avanza al siguiente modo de aspecto y lo guarda como preferencia global (S44b). */
        fun alternarModoAspecto() {
            val nuevo = _modoAspecto.value.siguiente()
            _modoAspecto.value = nuevo
            persistirReproduccion(
                PreferenciasReproduccion(
                    modoAspecto = nuevo,
                    controlesSecundariosVisibles = _controlesSecundariosVisibles.value,
                ),
            )
        }

        /** Fija la visibilidad de los controles secundarios fijos y la guarda (S17b). */
        fun fijarControlesSecundarios(visibles: Boolean) {
            _controlesSecundariosVisibles.value = visibles
            persistirReproduccion(
                PreferenciasReproduccion(
                    modoAspecto = _modoAspecto.value,
                    controlesSecundariosVisibles = visibles,
                ),
            )
        }

        /** Cierra la sesión al salir de la pantalla y permite reabrir el Canal. */
        fun cerrar() {
            carga?.cancel()
            carga = null
            cerrarSesion()
            canalCargado = null
            _zapeo.value = ZapeoEstado()
            _esFavorito.value = false
            _brillo.value = BRILLO_INICIAL
            if (_estado.value !is ReproductorUiState.Error) {
                _estado.value = ReproductorUiState.Cargando
            }
        }

        /** Solo para pruebas: sesión viva de la pantalla. */
        @VisibleForTesting
        fun sesionActual(): SesionMedia3? = sesion

        /**
         * Reconstruye la sesión completa preservando la posición (E7-T10, S5).
         *
         * Es el último nivel de la escalera de imagen: cierra la sesión
         * actual y abre una nueva con la misma URL y preferencias. Los datos
         * de la sesión se capturan ANTES de cerrarla, porque `cerrarSesion`
         * limpia las referencias; el canal cargado se olvida para que la
         * nueva apertura no se detecte como carga repetida. La URL es la
         * cruda de reproducción, no la saneada de diagnóstico: `sanearUrl`
         * reduce la dirección a esquema/host/puerto para mostrarla en
         * pantalla y una sesión reconstruida con ella no apuntaría al
         * stream real.
         */
        fun reconstruir(posicionMs: Long) {
            val url = urlReproduccionActual ?: return
            val protocolo = protocoloActual ?: return
            val preferencias = preferenciasActuales
            val canalIdReconstruido = canalCargado
            val estadoPrevio = _estado.value as? ReproductorUiState.Listo
            val nombreReconstruido = estadoPrevio?.nombre
            val urlSaneadaPrevia = urlSaneadaActual
            cerrarSesion(conservarDiagnostico = true)
            canalCargado = null
            _estado.value = ReproductorUiState.Cargando
            abrirSesion(url, protocolo, preferencias, posicionInicialMs = posicionMs, canalId = canalIdReconstruido)
            // La sesión reconstruida tiene su propia fila de diagnóstico.
            registroDiagnosticos.abrir(canalIdReconstruido, nombreReconstruido, url)
            // La reconstrucción de imagen no debe dejar la pantalla en «Cargando»
            // ni perder el Canal vigente para el zapeo y el diagnóstico.
            canalCargado = canalIdReconstruido
            if (canalIdReconstruido != null) {
                _estado.value =
                    estadoPrevio ?: ReproductorUiState.Listo(
                        canalId = canalIdReconstruido,
                        nombre = nombreReconstruido,
                        urlSaneada = urlSaneadaPrevia ?: sanearUrl(url),
                        protocolo = protocolo,
                    )
            }
        }

        /** Solo para pruebas: fuerza la ruta de reconstrucción sin tocar la escalera. */
        @VisibleForTesting
        fun reconstruirSesionParaPruebas(posicionMs: Long) {
            reconstruir(posicionMs)
        }

        override fun onCleared() {
            carga?.cancel()
            cerrarSesion()
        }

        private fun abrirSesion(
            url: String,
            protocolo: ProtocoloStream,
            preferencias: PreferenciasPista,
            posicionInicialMs: Long = 0L,
            canalId: Long? = null,
        ): SesionMedia3 {
            // Cada sesión nueva vuelve a ganarse su entrada en el Historial:
            // una reconstrucción también es una reproducción real (H-01).
            registroHistorial.reiniciar()
            val nueva =
                SesionMedia3(
                    contexto,
                    url,
                    protocolo,
                    preferencias,
                    politica = politicaReintentos,
                    conectividad = fabricaConectividad.crear(),
                    configuracionImagen = configuracionImagen,
                    posicionInicialMs = posicionInicialMs,
                    accionesImagen = accionesImagen,
                )
            sesion = nueva
            recolector?.cancel()
            recolector =
                viewModelScope.launch {
                    nueva.estado.collect { estadoSesion ->
                        // Un callback de la sesión anterior no debe tocar la nueva (E6-T4).
                        if (sesion !== nueva) return@collect
                        _sesionEstado.value = estadoSesion
                        estadoSesion.codigoError?.let { ultimoError = it }
                        actualizarDiagnostico(estadoSesion, _estadoPistas.value)
                        if (registroHistorial.alReproducir(estadoSesion.estado)) {
                            // H-01: el Historial se escribe con el primer
                            // REPRODUCIENDO real (READY y `isPlaying`), no al
                            // abrir la sesión ni al recomponer la pantalla.
                            canalId?.let { id -> viewModelScope.launch { runCatching { historial.registrar(id) } } }
                        }
                        if (estadoSesion.estado == EstadoReproductor.TERMINADO) {
                            // Fin de stream: la fila se cierra aunque la
                            // sesión siga viva hasta el zapeo siguiente.
                            registroDiagnosticos.cerrar()
                        }
                        if (estadoSesion.estado == EstadoReproductor.ERROR) {
                            _estado.value =
                                ReproductorUiState.Error(estadoSesion.codigoError ?: "error_reproduccion")
                            // La sesión se cierra, pero el diagnóstico queda
                            // congelado para la pantalla de error (E6-T5).
                            cerrarSesion(conservarDiagnostico = true)
                        }
                    }
                }
            recolectorPistas?.cancel()
            recolectorPistas =
                viewModelScope.launch {
                    nueva.estadoPistas.collect { pistas ->
                        if (sesion !== nueva) return@collect
                        _estadoPistas.value = pistas
                        actualizarDiagnostico(_sesionEstado.value, pistas)
                        preferenciasActuales =
                            PreferenciasPista(
                                audio = pistas.preferenciaAudio,
                                subtitulos = pistas.preferenciaSubtitulos,
                            )
                    }
                }
            return nueva
        }

        private fun guardarPreferencias(preferencias: PreferenciasPista) {
            preferenciasActuales = preferencias
            viewModelScope.launch {
                runCatching { preferenciasPista.guardar(preferencias) }
            }
        }

        private fun persistirReproduccion(preferencias: PreferenciasReproduccion) {
            viewModelScope.launch {
                runCatching { preferenciasReproduccion.guardar(preferencias) }
            }
        }

        private fun actualizarDiagnostico(
            estadoSesion: EstadoSesion,
            pistas: EstadoPistas,
        ) {
            registroDiagnosticos.observar(estadoSesion, pistas)
            _diagnostico.value =
                construirDiagnostico(
                    protocolo = protocoloActual,
                    url = urlSaneadaActual,
                    estado = estadoSesion,
                    pistas = pistas,
                    ultimoError = ultimoError,
                    canalId = canalCargado,
                )
        }

        private fun cerrarSesion(conservarDiagnostico: Boolean = false) {
            // La sesión deja de ser la vigente antes de cancelar los recolectores:
            // así una entrega en vuelo no puede escribir estado de la anterior.
            val anterior = sesion
            sesion = null
            recolector?.cancel()
            recolector = null
            recolectorPistas?.cancel()
            recolectorPistas = null
            anterior?.liberar()
            // La fila de la sesión cerrada termina aquí (E7-T10, S6a): zapeo,
            // reconstrucción, abandono o error definitivo, cada cierre se
            // registra una sola vez.
            registroDiagnosticos.cerrar()
            _sesionEstado.value = EstadoSesion()
            _estadoPistas.value = EstadoPistas()
            if (!conservarDiagnostico) {
                _diagnostico.value = DiagnosticoReproductor()
            }
            protocoloActual = null
            urlReproduccionActual = null
            urlSaneadaActual = null
            ultimoError = null
        }

        private companion object {
            const val VOLUMEN_INICIAL = 1.0f
            const val BRILLO_INICIAL = 1.0f
        }
    }

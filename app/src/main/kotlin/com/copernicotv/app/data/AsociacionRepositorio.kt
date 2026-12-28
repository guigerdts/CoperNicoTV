package com.copernicotv.app.data

import androidx.room.withTransaction
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.dao.AsociacionConDetalle
import com.copernicotv.app.data.db.entities.AsociacionEntity
import com.copernicotv.app.data.db.entities.CanalEntity
import com.copernicotv.core.epg.ActualizacionAsociacion
import com.copernicotv.core.epg.AsociacionActual
import com.copernicotv.core.epg.CanalAsociable
import com.copernicotv.core.epg.ClaseCoincidencia
import com.copernicotv.core.epg.ClasificadorAsociaciones
import com.copernicotv.core.epg.EstadoAsociacion
import com.copernicotv.core.epg.HuellaAsociacion
import com.copernicotv.core.epg.ObservacionCanalGuia
import com.copernicotv.core.epg.OperacionesAsociacion
import com.copernicotv.core.epg.OrigenAsociacion
import com.copernicotv.core.epg.ResultadoHuella
import com.copernicotv.core.epg.SenalesFuertes
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Opción de Canal para resolver una Asociación. */
data class CanalOpcion(
    val id: Long,
    val nombre: String?,
)

/** Página acotada de opciones de Canal para el selector (H-05). */
data class PaginaCanales(
    val opciones: List<CanalOpcion>,
    val hayMas: Boolean,
)

/** Asociación con el nombre del Canal para la pantalla de resolución. */
data class AsociacionVista(
    val id: Long,
    val canalId: Long,
    val canalNombre: String?,
    val channelIdTexto: String,
    val fuenteGuiaId: Long,
    val estado: EstadoAsociacion,
    val origen: OrigenAsociacion,
    val huellaVersion: Int,
    val huellaValor: String?,
    val confirmadaEn: Instant?,
    val ultimaObservacion: Instant,
    /** `tvg-id` declarado por el Canal del catálogo (S10). */
    val canalTvgId: String? = null,
    /** Nombres normalizados del canal en la guía, para comparar lado a lado (S10). */
    val nombresGuia: List<String> = emptyList(),
)

/**
 * Resultado de una operación en lote con la instantánea necesaria para
 * deshacerla (S10). [anteriores] conserva las filas tal como estaban antes de
 * la operación; restaurarlas devuelve la guía al estado previo.
 */
data class ResultadoLote(
    val afectadas: Int,
    val anteriores: List<AsociacionEntity>,
) {
    val puedeDeshacer: Boolean get() = anteriores.isNotEmpty()
}

/**
 * Operaciones manuales de Asociación (E5-T4, DC-06).
 *
 * La reconfirmación no vuelve a parsear XMLTV: recalcula la huella desde las
 * señales persistidas. Confirmar, editar y revocar escriben en una sola fila;
 * la UI agrupa la acción que el usuario elige.
 */
@Singleton
class AsociacionRepositorio
    @Inject
    constructor(
        private val db: AppDatabase,
    ) {
        /** Reloj inyectable para pruebas de persistencia. */
        internal var reloj: () -> Instant = Instant::now

        suspend fun listar(fuenteGuiaId: Long): List<AsociacionVista> =
            db.asociacionDao().porFuenteConDetalle(fuenteGuiaId).map { fila -> fila.aVista() }

        suspend fun porId(id: Long): AsociacionVista? =
            db.asociacionDao().porId(id)?.let { fila ->
                fila.aVista(db.canalDao().porId(fila.canalId))
            }

        /**
         * Clasifica las pendientes en coincidencias exactas o dudosas (S10).
         *
         * Usa la misma regla de unicidad de `tvg-id` que la heurística: solo
         * las exactas entran en «Confirmar todas».
         */
        suspend fun clasificar(pendientes: List<AsociacionVista>): Map<Long, ClaseCoincidencia> {
            if (pendientes.isEmpty()) return emptyMap()
            val agrupados =
                ClasificadorAsociaciones.agruparPorTvgId(
                    db.canalDao().todosConTvgId().map { canal -> CanalAsociable(canal.id, canal.tvgId) },
                )
            return pendientes.associate { vista ->
                vista.id to
                    ClasificadorAsociaciones.clasificar(
                        canalId = vista.canalId,
                        canalTvgId = vista.canalTvgId,
                        channelIdTexto = vista.channelIdTexto,
                        canalesPorTvgId = agrupados,
                    )
            }
        }

        /** Confirma varias Asociaciones en una transacción, por bloques, con progreso (S10). */
        suspend fun confirmarLote(
            ids: List<Long>,
            onProgreso: (hechos: Int, total: Int) -> Unit = { _, _ -> },
        ): ResultadoLote =
            aplicarLote(ids, onProgreso) { existente, ahora ->
                OperacionesAsociacion.confirmar(existente, observacionDe(existente), ahora)
            }

        /** Revoca varias Asociaciones en una transacción, por bloques, con progreso (S10). */
        suspend fun revocarLote(
            ids: List<Long>,
            onProgreso: (hechos: Int, total: Int) -> Unit = { _, _ -> },
        ): ResultadoLote =
            aplicarLote(ids, onProgreso) { existente, ahora ->
                OperacionesAsociacion.revocar(existente, ahora)
            }

        /** Deshace una operación en lote restaurando las filas previas en una transacción. */
        suspend fun restaurarLote(resultado: ResultadoLote) {
            if (resultado.anteriores.isEmpty()) return
            db.withTransaction {
                resultado.anteriores.chunked(TAMANO_BLOQUE).forEach { bloque ->
                    db.asociacionDao().actualizarTodos(bloque)
                }
            }
        }

        /**
         * Aplica una transición sobre [ids] dentro de una única transacción.
         *
         * Procesa por bloques para no retener una lista gigante en memoria y
         * notifica el avance tras cada bloque; la UI puede mostrar el progreso
         * sin sentir que la app se traba con miles de canales.
         */
        private suspend fun aplicarLote(
            ids: List<Long>,
            onProgreso: (hechos: Int, total: Int) -> Unit,
            operacion: (AsociacionActual, Instant) -> ActualizacionAsociacion,
        ): ResultadoLote {
            val objetivo = ids.distinct()
            if (objetivo.isEmpty()) return ResultadoLote(0, emptyList())
            val ahora = reloj()
            val anteriores = mutableListOf<AsociacionEntity>()
            var afectadas = 0
            var procesadas = 0
            onProgreso(0, objetivo.size)
            db.withTransaction {
                for (bloque in objetivo.chunked(TAMANO_BLOQUE)) {
                    val filas = db.asociacionDao().porIds(bloque)
                    val actualizaciones = mutableListOf<AsociacionEntity>()
                    for (fila in filas) {
                        val nueva = operacion(fila.aModelo(), ahora).aEntidad(ahora)
                        if (nueva.estado != fila.estado) {
                            anteriores += fila
                            actualizaciones += nueva
                        }
                    }
                    if (actualizaciones.isNotEmpty()) {
                        db.asociacionDao().actualizarTodos(actualizaciones)
                        afectadas += actualizaciones.size
                    }
                    procesadas += bloque.size
                    onProgreso(procesadas, objetivo.size)
                }
            }
            return ResultadoLote(afectadas, anteriores)
        }

        /**
         * Confirma propuestas heurísticas heredadas cuando el `tvg-id` del
         * Canal coincide de forma única con el `channel id` de la guía.
         *
         * Las importaciones nuevas ya crean la Asociación confirmada; esto
         * repara guías publicadas antes de ese cambio sin pedir al usuario que
         * vuelva a descargar el XMLTV ni que confirme cada fila. Las
         * coincidencias ambiguas, manuales, revocadas o sospechosas se dejan
         * intactas. Devuelve cuántas filas se confirmaron.
         */
        suspend fun confirmarPropuestasUnicas(fuenteGuiaId: Long): Int {
            val canales = db.canalDao().todosConTvgId()
            val porTvgId =
                ClasificadorAsociaciones.agruparPorTvgId(
                    canales.map { canal -> CanalAsociable(canal.id, canal.tvgId) },
                )
            val tvgPorCanal = canales.associate { canal -> canal.id to canal.tvgId }
            val ahora = reloj()
            var confirmadas = 0
            val propuestas =
                db.asociacionDao().porFuente(fuenteGuiaId).filter { fila ->
                    fila.estado == EstadoAsociacion.PROPUESTA.valor &&
                        fila.origen == OrigenAsociacion.HEURISTICA.valor
                }
            for (fila in propuestas) {
                val exacta =
                    ClasificadorAsociaciones.clasificar(
                        canalId = fila.canalId,
                        canalTvgId = tvgPorCanal[fila.canalId],
                        channelIdTexto = fila.channelIdTexto,
                        canalesPorTvgId = porTvgId,
                    ) == ClaseCoincidencia.EXACTA
                if (exacta) {
                    val existente = fila.aModelo()
                    val actualizacion = OperacionesAsociacion.confirmar(existente, observacionDe(existente), ahora)
                    db.asociacionDao().actualizar(actualizacion.aEntidad(ahora))
                    confirmadas++
                }
            }
            return confirmadas
        }

        /**
         * Opciones del selector de destino de una Asociación.
         *
         * H-05: consulta acotada y con solo `id`/`nombre`; nunca materializa el
         * catálogo completo. [hayMas] permite ofrecer «seguir escribiendo» en
         * lugar de una lista sin fin.
         */
        suspend fun canalesCatalogo(
            consulta: String = "",
            limite: Int = LIMITE_CATALOGO,
        ): PaginaCanales {
            val tope = limite.coerceIn(1, LIMITE_CATALOGO)
            val filas = db.canalDao().opcionesDeAsociacion(consulta.trim(), tope + 1)
            return PaginaCanales(
                opciones = filas.take(tope).map { CanalOpcion(it.id, it.nombre) },
                hayMas = filas.size > tope,
            )
        }

        suspend fun confirmar(id: Long): AsociacionVista? =
            mutar(id) { existente, ahora ->
                OperacionesAsociacion.confirmar(existente, observacionDe(existente), ahora)
            }

        suspend fun editar(
            id: Long,
            nuevoCanalId: Long,
        ): AsociacionVista? =
            mutar(id) { existente, ahora ->
                OperacionesAsociacion.editar(existente, nuevoCanalId, observacionDe(existente), ahora)
            }

        suspend fun revocar(id: Long): AsociacionVista? = mutar(id) { existente, ahora -> OperacionesAsociacion.revocar(existente, ahora) }

        private suspend fun mutar(
            id: Long,
            operacion: (AsociacionActual, Instant) -> ActualizacionAsociacion,
        ): AsociacionVista? {
            val fila = db.asociacionDao().porId(id) ?: return null
            val ahora = reloj()
            val actualizacion = operacion(fila.aModelo(), ahora)
            val nueva = actualizacion.aEntidad(ahora)
            db.asociacionDao().actualizar(nueva)
            return db.asociacionDao().porId(id)?.let { actualizada ->
                actualizada.aVista(db.canalDao().porId(actualizada.canalId))
            }
        }

        /**
         * Reconstruye una observación desde las señales persistidas.
         *
         * Si la fila no tiene señales, la huella es `null`; la confirmación
         * manual sigue siendo válida y la UI puede advertir que no hay huella.
         */
        private fun observacionDe(existente: AsociacionActual): ObservacionCanalGuia {
            val huella = HuellaAsociacion.calcularDesdeSenales(existente.senales)
            return ObservacionCanalGuia(
                channelIdTexto = existente.channelIdTexto,
                resultadoHuella =
                    ResultadoHuella(
                        huella = huella,
                        senales = existente.senales,
                        iconosExcluidos = 0,
                        requiereClaveHmac = false,
                    ),
            )
        }

        private companion object {
            /** Tope de filas del selector; suficiente para buscar y elegir. */
            const val LIMITE_CATALOGO = 50

            /** Filas por bloque en operaciones masivas; evita listas gigantes. */
            const val TAMANO_BLOQUE = 250
        }

        private fun AsociacionEntity.aModelo(): AsociacionActual =
            AsociacionActual(
                id = id,
                canalId = canalId,
                fuenteGuiaId = fuenteGuiaId,
                channelIdTexto = channelIdTexto,
                estado = EstadoAsociacion.desde(estado) ?: EstadoAsociacion.SOSPECHOSA,
                origen = OrigenAsociacion.entries.firstOrNull { it.valor == origen } ?: OrigenAsociacion.MANUAL,
                huellaVersion = huellaVersion,
                huellaValor = huellaValor,
                senales = SenalesFuertes.desdeJson(senalesFuertes),
                confirmadaEn = confirmadaEn,
            )

        private fun AsociacionEntity.aVista(canal: CanalEntity?): AsociacionVista =
            AsociacionVista(
                id = id,
                canalId = canalId,
                canalNombre = canal?.nombre,
                channelIdTexto = channelIdTexto,
                fuenteGuiaId = fuenteGuiaId,
                estado = EstadoAsociacion.desde(estado) ?: EstadoAsociacion.SOSPECHOSA,
                origen = OrigenAsociacion.entries.firstOrNull { it.valor == origen } ?: OrigenAsociacion.MANUAL,
                huellaVersion = huellaVersion,
                huellaValor = huellaValor,
                confirmadaEn = confirmadaEn,
                ultimaObservacion = ultimaObservacion,
                canalTvgId = canal?.tvgId,
                nombresGuia = SenalesFuertes.desdeJson(senalesFuertes).nombres,
            )

        private fun AsociacionConDetalle.aVista(): AsociacionVista =
            AsociacionVista(
                id = id,
                canalId = canalId,
                canalNombre = canalNombre,
                channelIdTexto = channelIdTexto,
                fuenteGuiaId = fuenteGuiaId,
                estado = EstadoAsociacion.desde(estado) ?: EstadoAsociacion.SOSPECHOSA,
                origen = OrigenAsociacion.entries.firstOrNull { it.valor == origen } ?: OrigenAsociacion.MANUAL,
                huellaVersion = huellaVersion,
                huellaValor = huellaValor,
                confirmadaEn = confirmadaEn,
                ultimaObservacion = ultimaObservacion,
                canalTvgId = canalTvgId,
                nombresGuia = SenalesFuertes.desdeJson(senalesFuertes).nombres,
            )

        private fun ActualizacionAsociacion.aEntidad(ahora: Instant): AsociacionEntity =
            AsociacionEntity(
                id = id ?: 0,
                canalId = canalId,
                fuenteGuiaId = fuenteGuiaId,
                channelIdTexto = channelIdTexto,
                estado = estado.valor,
                origen = origen.valor,
                huellaVersion = huellaVersion,
                huellaValor = huellaValor,
                senalesFuertes = senales.aJson(),
                ultimaObservacion = ultimaObservacion ?: ahora,
                confirmadaEn = confirmadaEn,
                actualizadaEn = ahora,
            )
    }

package com.copernicotv.app.data

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.dao.CanalConGuia
import com.copernicotv.app.data.db.dao.ProgramaCuadricula
import com.copernicotv.app.data.db.entities.FuenteGuiaEntity
import com.copernicotv.app.data.db.entities.ProgramaEntity
import com.copernicotv.core.epg.EstadoAsociacion
import com.copernicotv.core.epg.FilaConFiltros
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Programa listo para la UI de guía. */
data class ProgramaGuia(
    val id: Long,
    val canalId: Long,
    val channelIdTexto: String,
    val titulo: String,
    val inicio: Instant,
    val fin: Instant,
    val descripcion: String?,
    /** `<sub-title>`: segunda línea del título (S11). */
    val subtitulo: String? = null,
    /** Primera `<category>` declarada (S11). */
    val categoria: String? = null,
    /** `<episode-num>` legible, si el documento lo declara. */
    val episodeNum: String? = null,
    /** Idioma declarado por el título o la descripción. */
    val idioma: String? = null,
)

/** Canal con una Asociación confirmada y generación publicada. */
data class CanalGuia(
    val canalId: Long,
    val nombre: String?,
    val channelIdTexto: String,
    val fuenteGuiaId: Long,
    val generacionId: Long,
)

/** Actual y siguiente de un Canal; ambos pueden ser `null`. */
data class GuiaActualSiguiente(
    val actual: ProgramaGuia?,
    val siguiente: ProgramaGuia?,
)

/** Canal con guía y su programación inmediata (S25). */
data class CanalGuiaFila(
    val canal: CanalGuia,
    val actual: ProgramaGuia?,
    val siguiente: ProgramaGuia?,
)

/**
 * Fila de la cuadrícula horaria de la Guía (S6).
 *
 * Un Canal con Asociación confirmada siempre tiene fila; si no hay programas
 * en la ventana del día, [programas] queda vacío y la UI muestra «Sin
 * información». [categoria] es el Grupo visible de la Lista activa y
 * [favorito] sale de `Favorito`.
 */
data class CanalCuadricula(
    val canal: CanalGuia,
    override val categoria: String?,
    override val favorito: Boolean,
    val programas: List<ProgramaGuia>,
) : FilaConFiltros

/**
 * Consultas de lectura de la guía publicada (E5-T5).
 *
 * Solo se consultan Asociaciones `confirmada`: una `sospechosa`, `ausente` o
 * `revocada` no muestra programas hasta que el usuario resuelva la Asociación
 * (DC-06). Un Canal sin programa actual ni siguiente no se lista (S25).
 */
@Singleton
class GuiaRepositorio
    @Inject
    constructor(
        private val db: AppDatabase,
    ) {
        /** Fuentes de guía configuradas, sin exponer el DAO a la capa de UI. */
        suspend fun fuentesGuia(): List<FuenteGuiaEntity> = db.fuenteGuiaDao().todas()

        suspend fun canalesConGuia(
            fuenteGuiaId: Long? = null,
            ahora: Instant = Instant.now(),
        ): List<CanalGuiaFila> {
            val candidatos =
                db.asociacionDao().conCanalYGuia(fuenteGuiaId)
                    .filter { it.estado == EstadoAsociacion.CONFIRMADA.valor }
            return candidatos.mapNotNull { asociacion ->
                val dao = db.programaDao()
                val actual = dao.actual(asociacion.generacionId, asociacion.channelIdTexto, ahora)
                val siguiente = dao.siguiente(asociacion.generacionId, asociacion.channelIdTexto, ahora)
                if (actual == null && siguiente == null) {
                    null
                } else {
                    CanalGuiaFila(
                        canal = asociacion.aModelo(),
                        actual = actual?.aModelo(asociacion.canalId),
                        siguiente = siguiente?.aModelo(asociacion.canalId),
                    )
                }
            }
        }

        suspend fun actualYSiguiente(
            canalId: Long,
            fuenteGuiaId: Long? = null,
            ahora: Instant = Instant.now(),
        ): GuiaActualSiguiente? {
            val asociacion = elegirAsociacion(canalId, fuenteGuiaId) ?: return null
            val dao = db.programaDao()
            val actual = dao.actual(asociacion.generacionId, asociacion.channelIdTexto, ahora)
            val siguiente = dao.siguiente(asociacion.generacionId, asociacion.channelIdTexto, ahora)
            return GuiaActualSiguiente(
                actual = actual?.aModelo(canalId),
                siguiente = siguiente?.aModelo(canalId),
            )
        }

        suspend fun programas(
            canalId: Long,
            desde: Instant,
            hasta: Instant,
            fuenteGuiaId: Long? = null,
        ): List<ProgramaGuia> {
            val asociacion = elegirAsociacion(canalId, fuenteGuiaId) ?: return emptyList()
            return db
                .programaDao()
                .enIntervalo(asociacion.generacionId, asociacion.channelIdTexto, desde, hasta)
                .map { it.aModelo(canalId) }
        }

        /**
         * Vista temporal paginada de un Canal (S26).
         *
         * Devuelve `null` si el Canal no tiene Asociación confirmada con guía
         * publicada; la UI muestra el estado vacío sin lanzar.
         */
        suspend fun paginado(
            canalId: Long,
            desde: Instant,
            hasta: Instant,
            fuenteGuiaId: Long? = null,
        ): Flow<PagingData<ProgramaGuia>>? {
            val asociacion = elegirAsociacion(canalId, fuenteGuiaId) ?: return null
            return Pager(
                config =
                    PagingConfig(
                        pageSize = TAMANO_PAGINA,
                        initialLoadSize = TAMANO_PAGINA,
                        enablePlaceholders = false,
                    ),
                pagingSourceFactory = {
                    db.programaDao().paginado(
                        generacionId = asociacion.generacionId,
                        channelId = asociacion.channelIdTexto,
                        desde = desde,
                        hasta = hasta,
                    )
                },
            ).flow.map { pagina -> pagina.map { it.aModelo(canalId) } }
        }

        /** Asociaciones que necesitan resolución manual (S27d/S27e). */
        suspend fun asociacionesParaResolver(fuenteGuiaId: Long? = null): List<CanalConGuia> =
            db.asociacionDao().conCanalYGuia(fuenteGuiaId).filter {
                it.estado in ESTADOS_POR_RESOLVER
            }

        /**
         * Filas de la cuadrícula horaria para una ventana (S6).
         *
         * Incluye todos los Canales con Asociación confirmada, tengan o no
         * programas en la ventana, para que los que no tienen guía muestren
         * «Sin información». La programación se trae en una sola consulta por
         * lote; la categoría y el favorito también se resuelven por lote.
         */
        suspend fun cuadricula(
            fuenteGuiaId: Long? = null,
            desde: Instant,
            hasta: Instant,
        ): List<CanalCuadricula> {
            val canales = canalesConfirmados(fuenteGuiaId)
            if (canales.isEmpty()) return emptyList()
            val elegidos = canales.associateBy { it.canalId }
            val programas =
                db
                    .asociacionDao()
                    .programasCuadricula(fuenteGuiaId, desde, hasta)
                    .filter { fila -> elegidos[fila.canalId]?.fuenteGuiaId == fila.fuenteGuiaId }
                    .groupBy({ it.canalId }, { it.aProgramaGuia() })
            val categorias =
                db
                    .grupoDao()
                    .gruposDeCanalesListaActiva()
                    .associate { it.canalId to it.grupo }
            val favoritos = db.favoritoDao().canalesFavoritos().toSet()
            return canales.map { canal ->
                CanalCuadricula(
                    canal = canal,
                    categoria = categorias[canal.canalId],
                    favorito = canal.canalId in favoritos,
                    programas = programas[canal.canalId].orEmpty(),
                )
            }
        }

        /**
         * Canales con Asociación confirmada, uno por Canal con la Asociación de
         * menor `fuenteGuiaId`, igual que [elegirAsociacion].
         */
        private suspend fun canalesConfirmados(fuenteGuiaId: Long?): List<CanalGuia> =
            db
                .asociacionDao()
                .conCanalYGuia(fuenteGuiaId)
                .filter { it.estado == EstadoAsociacion.CONFIRMADA.valor }
                .groupBy { it.canalId }
                .map { (_, asociaciones) -> asociaciones.minBy { it.fuenteGuiaId }.aModelo() }
                .sortedWith(compareBy({ it.nombre.orEmpty().lowercase(Locale.ROOT) }, { it.canalId }))

        private suspend fun elegirAsociacion(
            canalId: Long,
            fuenteGuiaId: Long?,
        ): CanalConGuia? =
            db.asociacionDao()
                .conCanalYGuia(fuenteGuiaId)
                .filter { it.canalId == canalId && it.estado == EstadoAsociacion.CONFIRMADA.valor }
                .minByOrNull { it.fuenteGuiaId }

        private fun CanalConGuia.aModelo(): CanalGuia =
            CanalGuia(
                canalId = canalId,
                nombre = nombre,
                channelIdTexto = channelIdTexto,
                fuenteGuiaId = fuenteGuiaId,
                generacionId = generacionId,
            )

        private fun ProgramaCuadricula.aProgramaGuia(): ProgramaGuia =
            ProgramaGuia(
                id = id,
                canalId = canalId,
                channelIdTexto = channelIdTexto,
                titulo = titulo,
                inicio = inicio,
                fin = fin,
                descripcion = descripcion,
                subtitulo = subtitulo,
                categoria = categoria,
                episodeNum = episodeNum,
                idioma = idioma,
            )

        private fun ProgramaEntity.aModelo(canalId: Long): ProgramaGuia =
            ProgramaGuia(
                id = id,
                canalId = canalId,
                channelIdTexto = channelIdTexto,
                titulo = titulo,
                inicio = inicio,
                fin = fin,
                descripcion = descripcion,
                subtitulo = subtitulo,
                categoria = categoria,
                episodeNum = episodeNum,
                idioma = idioma,
            )

        private companion object {
            const val TAMANO_PAGINA = 50

            /** Estados que requieren una decisión del usuario (S27d/S27e). */
            val ESTADOS_POR_RESOLVER =
                setOf(
                    EstadoAsociacion.PROPUESTA.valor,
                    EstadoAsociacion.SOSPECHOSA.valor,
                    EstadoAsociacion.AUSENTE.valor,
                )
        }
    }

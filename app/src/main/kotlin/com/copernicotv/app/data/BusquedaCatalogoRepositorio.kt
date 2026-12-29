package com.copernicotv.app.data

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.room.Ignore
import androidx.room.InvalidationTracker
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.core.catalogo.PaisDerivado
import com.copernicotv.core.m3u.CodecAtributosExtra
import com.copernicotv.core.orden.CanalOrdenable
import com.copernicotv.core.orden.DireccionOrden
import com.copernicotv.core.orden.ModoOrden
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.Locale
import javax.inject.Singleton

/** Criterios combinables de búsqueda sobre la Lista activa. */
data class CriteriosBusqueda(
    val texto: String = "",
    val grupoId: Long? = null,
    val pais: String? = null,
    val soloFavoritos: Boolean = false,
    val mostrarOcultos: Boolean = false,
    val modo: ModoOrden = ModoOrden.MANUAL,
    val direccion: DireccionOrden = DireccionOrden.ASCENDENTE,
)

/** Opción de filtro por Grupo, limitada a la Lista activa. */
data class GrupoOpcion(
    val id: Long,
    val nombre: String,
)

/** Programa vigente en un Canal; alimenta la tarjeta del catálogo (S5). */
data class ProgramaActual(
    val titulo: String,
    val inicio: Instant,
    val fin: Instant,
)

/** Resultado paginado de la búsqueda; un Canal aparece una sola vez. */
data class CanalBusqueda(
    val id: Long,
    override val nombre: String?,
    val esFavorito: Boolean,
    val estaOculto: Boolean,
    val grupoId: Long? = null,
    override val grupoNombre: String? = null,
    override val ultimaReproduccionEpochMs: Long? = null,
    override val aparienciaId: Long = 0,
    override val ordenManual: Int = 0,
) : CanalOrdenable {
    /** Programa vigente que completa [EnriquecidoPagingSource] por página. */
    @Ignore
    var programaActual: ProgramaActual? = null
}

/**
 * Búsqueda paginada del catálogo de la Lista activa.
 *
 * La consulta resuelve la Lista en SQL, igual que el catálogo existente, para
 * que un proceso nuevo no dependa de un `listaId` en memoria. Los filtros de
 * Grupo y Favorito se combinan con el texto; las Ocultaciones se excluyen porque
 * el Glosario las define como Canales o Grupos fuera del Catálogo.
 */
@Singleton
class BusquedaCatalogoRepositorio(
    private val db: AppDatabase,
    private val cargadorLogo: CargadorLogo? = null,
) {
    @Volatile
    private var fuenteOrdenada: CatalogoOrdenadoPagingSource? = null

    private val observador =
        object : InvalidationTracker.Observer(
            "Canal",
            "Apariencia",
            "Grupo",
            "Historial",
            "Favorito",
            "OcultacionCanal",
            "OcultacionGrupo",
            "Lista",
        ) {
            override fun onInvalidated(tables: Set<String>) {
                fuenteOrdenada?.invalidate()
            }
        }

    init {
        db.invalidationTracker.addObserver(observador)
    }

    fun gruposDeListaActiva(): Flow<List<GrupoOpcion>> =
        db.grupoDao().gruposDeListaActiva().map { grupos ->
            grupos.map { grupo -> GrupoOpcion(id = grupo.id, nombre = grupo.nombre) }
        }

    /**
     * Países disponibles en la Lista activa: los `tvg-country` declarados
     * y los derivados de `group-title` con formato "País | Categoría"
     * cuando el Canal no declara país. Normalizados en mayúsculas, sin
     * duplicados y ordenados.
     */
    fun paisesDeListaActiva(): Flow<List<String>> =
        combine(
            db.canalDao().atributosExtraDeListaActiva(),
            db.canalDao().groupTitlesDeListaActiva(),
        ) { textos, groupTitles ->
            val declarados =
                textos
                    .asSequence()
                    .flatMap { texto -> CodecAtributosExtra.decodificar(texto).asSequence() }
                    .filter { atributo -> atributo.clave.equals(CLAVE_PAIS, ignoreCase = true) }
                    .map { atributo -> atributo.valor.trim().uppercase(Locale.ROOT) }
                    .filter { valor -> valor.isNotEmpty() }
            val derivados =
                groupTitles
                    .asSequence()
                    .mapNotNull { groupTitle -> PaisDerivado.derivar(groupTitle) }
            (declarados + derivados)
                .distinct()
                .sorted()
                .toList()
        }

    /**
     * Universo de zapeo (E6-T6): identificadores de los Canales visibles
     * de la Lista activa en el orden manual del Catálogo. Vive aquí porque
     * el dominio del listado es el Catálogo, no el reproductor.
     */
    suspend fun idsZapeo(): List<Long> = db.canalDao().idsZapeoListaActiva()

    /** Logo descifrado y descargado de un Canal; `null` si no está disponible. */
    suspend fun logoDe(canalId: Long): ByteArray? = cargadorLogo?.cargar(canalId)

    /**
     * Programa vigente de varios Canales en una sola consulta, indexado por
     * Canal. Si un Canal tiene más de una fila, gana la primera del orden.
     */
    internal suspend fun programasActuales(
        canalIds: List<Long>,
        ahora: Instant = Instant.now(),
    ): Map<Long, ProgramaActual> {
        if (canalIds.isEmpty()) return emptyMap()
        val programas = LinkedHashMap<Long, ProgramaActual>()
        db.asociacionDao().programasActuales(canalIds, ahora).forEach { fila ->
            programas.putIfAbsent(fila.canalId, ProgramaActual(fila.titulo, fila.inicio, fila.fin))
        }
        return programas
    }

    /**
     * Programa siguiente a [ahora] de varios Canales, indexado por Canal
     * (S7). Misma regla de deduplicación que [programasActuales].
     */
    internal suspend fun programasSiguientes(
        canalIds: List<Long>,
        ahora: Instant = Instant.now(),
    ): Map<Long, ProgramaActual> {
        if (canalIds.isEmpty()) return emptyMap()
        val programas = LinkedHashMap<Long, ProgramaActual>()
        db.asociacionDao().programasSiguientes(canalIds, ahora).forEach { fila ->
            programas.putIfAbsent(fila.canalId, ProgramaActual(fila.titulo, fila.inicio, fila.fin))
        }
        return programas
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun buscar(criterios: CriteriosBusqueda): Flow<PagingData<CanalBusqueda>> {
        val pais = criterios.pais?.trim()?.takeIf { it.isNotEmpty() }
        if (pais == null) return flujoPaginado(criterios, emptyList())
        // Los prefijos crudos se derivan en Kotlin: `lower()` de SQLite no
        // pliega acentos y el país derivado debe coincidir sin distinguir
        // mayúsculas ni acentos de escritura.
        return db
            .canalDao()
            .groupTitlesDeListaActiva()
            .map { titulos -> PaisDerivado.prefijosPara(pais, titulos) }
            .distinctUntilChanged()
            .flatMapLatest { prefijos -> flujoPaginado(criterios, prefijos) }
    }

    private fun flujoPaginado(
        criterios: CriteriosBusqueda,
        prefijosDerivados: List<String>,
    ): Flow<PagingData<CanalBusqueda>> {
        val texto = criterios.texto.trim()
        return Pager(
            config =
                PagingConfig(
                    pageSize = TAMANO_PAGINA,
                    initialLoadSize = TAMANO_PAGINA,
                    enablePlaceholders = false,
                ),
            pagingSourceFactory = {
                val base: PagingSource<Int, CanalBusqueda> =
                    if (criterios.modo == ModoOrden.MANUAL &&
                        criterios.direccion == DireccionOrden.ASCENDENTE
                    ) {
                        db.canalDao().buscarEnListaActiva(
                            texto = texto,
                            patron = patronBusqueda(texto),
                            grupoId = criterios.grupoId,
                            pais = criterios.pais,
                            soloFavoritos = criterios.soloFavoritos,
                            incluirOcultos = criterios.mostrarOcultos,
                            prefijosDerivados = prefijosDerivados,
                        )
                    } else {
                        CatalogoOrdenadoPagingSource(
                            db = db,
                            criterios = criterios,
                            texto = texto,
                            patron = patronBusqueda(texto),
                            prefijosDerivados = prefijosDerivados,
                        ).also { fuente -> fuenteOrdenada = fuente }
                    }
                EnriquecidoPagingSource(base) { ids -> programasActuales(ids) }
            },
        ).flow
    }

    private companion object {
        const val TAMANO_PAGINA = 50
        const val CLAVE_PAIS = "tvg-country"

        /**
         * Patrón `LIKE` literal: `!` escapa `%` y `_` para que el texto del
         * usuario no se interprete como comodín. El texto vacío conserva
         * todos los Canales, incluidos los que no tienen nombre.
         */
        fun patronBusqueda(texto: String): String {
            if (texto.isEmpty()) return "%"
            val escapado =
                texto
                    .replace("!", "!!")
                    .replace("%", "!%")
                    .replace("_", "!_")
            return "%$escapado%"
        }
    }
}

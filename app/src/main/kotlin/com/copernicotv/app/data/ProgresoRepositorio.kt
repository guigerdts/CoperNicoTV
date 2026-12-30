package com.copernicotv.app.data

import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.ProgresoReproduccionEntity
import com.copernicotv.core.progreso.MarcaEpisodio
import com.copernicotv.core.progreso.claveSerie
import com.copernicotv.core.progreso.esReanudable
import com.copernicotv.core.progreso.esVisto
import com.copernicotv.core.progreso.esVod
import com.copernicotv.core.progreso.fraccionAvance
import com.copernicotv.core.progreso.parsearMarcaEpisodio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Progreso listo para la UI: fracción de avance y marca de visto (S19). */
data class ProgresoVista(
    val canalId: Long,
    val posicionMs: Long,
    val duracionMs: Long,
    val visto: Boolean,
    val serieClave: String?,
    val temporada: Int?,
    val episodio: Int?,
) {
    val fraccion: Float get() = fraccionAvance(posicionMs, duracionMs)

    val esParcial: Boolean get() = !visto && fraccion > 0f
}

/** Siguiente capítulo ofrecido al terminar o dejar un episodio (S19). */
data class CapituloSiguiente(
    val canalId: Long,
    val nombre: String,
    val marca: MarcaEpisodio,
)

/**
 * Persistencia del progreso de reproducción (S19).
 *
 * Solo guarda contenido bajo demanda (`duracionMs > 0`): el vivo nunca crea
 * una fila. La clave es el `canalId`, así que actualizar la Lista conserva el
 * progreso mientras el Canal mantenga su identidad.
 */
@Singleton
class ProgresoRepositorio
    @Inject
    constructor(
        private val db: AppDatabase,
    ) {
        /** Guarda la posición; devuelve `null` si el contenido no es bajo demanda. */
        suspend fun guardar(
            canalId: Long,
            nombre: String?,
            posicionMs: Long,
            duracionMs: Long,
            ahora: Instant = Instant.now(),
        ): ProgresoVista? {
            if (!esVod(duracionMs)) return null
            val posicion = posicionMs.coerceIn(0L, duracionMs)
            val marca = parsearMarcaEpisodio(nombre)
            val fila =
                ProgresoReproduccionEntity(
                    canalId = canalId,
                    posicionMs = posicion,
                    duracionMs = duracionMs,
                    visto = esVisto(posicion, duracionMs),
                    serieClave = if (marca != null) claveSerie(nombre) else null,
                    temporada = marca?.temporada,
                    episodio = marca?.episodio,
                    actualizadoEn = ahora,
                )
            withContext(Dispatchers.IO) { db.progresoDao().guardar(fila) }
            return fila.aVista()
        }

        suspend fun porCanal(canalId: Long): ProgresoVista? =
            withContext(Dispatchers.IO) {
                db.progresoDao().porCanal(canalId)?.aVista()
            }

        /** Posición guardada si corresponde ofrecer «Continuar desde …». */
        suspend fun posicionParaReanudar(canalId: Long): Long? {
            val fila =
                withContext(Dispatchers.IO) { db.progresoDao().porCanal(canalId) }
                    ?: return null
            return fila.posicionMs.takeIf { esReanudable(it, fila.duracionMs) }
        }

        /** Borra el progreso de un Canal cuando el usuario elige empezar de cero. */
        suspend fun reiniciar(canalId: Long) {
            withContext(Dispatchers.IO) { db.progresoDao().eliminarPorCanal(canalId) }
        }

        /** Mapa observable por Canal para pintar progreso y marcas de visto. */
        fun observarTodo(): Flow<Map<Long, ProgresoVista>> =
            db
                .progresoDao()
                .observarTodo()
                .map { filas -> filas.associate { it.canalId to it.aVista() } }
                .distinctUntilChanged()

        /**
         * Capítulos vistos del episodio indicado, según la serie de su nombre.
         *
         * Devuelve `null` cuando el Canal no es un episodio o no se puede
         * derivar su clave de serie: la UI no muestra un contador inventado.
         */
        suspend fun capitulosVistosDe(canalId: Long): Int? =
            withContext(Dispatchers.IO) {
                val nombre = db.canalDao().porId(canalId)?.nombre ?: return@withContext null
                val clave = claveSerie(nombre) ?: return@withContext null
                val vistos =
                    db
                        .progresoDao()
                        .vistosDeSerie(clave)
                        .map { MarcaEpisodio(it.temporada ?: 0, it.episodio ?: 0) }
                        .distinct()
                        .size
                vistos
            }

        /** Capítulos distintos vistos de una serie. */
        suspend fun capitulosVistos(clave: String): Int =
            withContext(Dispatchers.IO) {
                db
                    .progresoDao()
                    .vistosDeSerie(clave)
                    .map { MarcaEpisodio(it.temporada ?: 0, it.episodio ?: 0) }
                    .distinct()
                    .size
            }

        /**
         * Siguiente episodio de la misma serie dentro del mismo grupo.
         *
         * Devuelve `null` si el Canal no es un episodio o no hay uno posterior.
         */
        suspend fun siguienteCapitulo(canalId: Long): CapituloSiguiente? =
            withContext(Dispatchers.IO) {
                val nombre = db.canalDao().porId(canalId)?.nombre ?: return@withContext null
                val marcaActual = parsearMarcaEpisodio(nombre) ?: return@withContext null
                val clave = claveSerie(nombre) ?: return@withContext null
                db
                    .progresoDao()
                    .canalesMismoGrupo(canalId)
                    .asSequence()
                    .filter { it.canalId != canalId }
                    .mapNotNull { fila ->
                        val nombreHermana = fila.nombre ?: return@mapNotNull null
                        if (claveSerie(nombreHermana) != clave) return@mapNotNull null
                        val marca = parsearMarcaEpisodio(nombreHermana) ?: return@mapNotNull null
                        if (marca <= marcaActual) return@mapNotNull null
                        CapituloSiguiente(fila.canalId, nombreHermana, marca)
                    }.minByOrNull { it.marca }
            }

        private fun ProgresoReproduccionEntity.aVista(): ProgresoVista =
            ProgresoVista(
                canalId = canalId,
                posicionMs = posicionMs,
                duracionMs = duracionMs,
                visto = visto,
                serieClave = serieClave,
                temporada = temporada,
                episodio = episodio,
            )
    }

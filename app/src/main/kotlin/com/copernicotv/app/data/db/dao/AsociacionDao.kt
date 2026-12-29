package com.copernicotv.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.copernicotv.app.data.db.entities.AsociacionEntity
import java.time.Instant

/**
 * Asociación con el Canal y la generación publicada que la respalda.
 *
 * La UI necesita el nombre del Canal y la generación para consultar programas;
 * una Asociación sin generación publicada no puede mostrar guía.
 */
data class CanalConGuia(
    val canalId: Long,
    val nombre: String?,
    val channelIdTexto: String,
    val fuenteGuiaId: Long,
    val generacionId: Long,
    val estado: String,
)

/** Programa vigente de un Canal, resuelto por lote para las tarjetas (S5). */
data class ProgramaActualFila(
    val canalId: Long,
    val titulo: String,
    val inicio: Instant,
    val fin: Instant,
)

/** Programa de un Canal con guía dentro de una ventana, resuelto por lote (S6). */
data class ProgramaCuadricula(
    val canalId: Long,
    val fuenteGuiaId: Long,
    val id: Long,
    val channelIdTexto: String,
    val titulo: String,
    val inicio: Instant,
    val fin: Instant,
    val descripcion: String?,
    val subtitulo: String?,
    val categoria: String?,
    val episodeNum: String?,
    val idioma: String?,
)

/**
 * Asociación con los datos del Canal necesarios para comparar coincidencias
 * (S10): nombre y `tvg-id` del Canal, y las señales fuertes persistidas para
 * mostrar el nombre del canal de la guía.
 */
data class AsociacionConDetalle(
    val id: Long,
    val canalId: Long,
    val canalNombre: String?,
    val canalTvgId: String?,
    val channelIdTexto: String,
    val fuenteGuiaId: Long,
    val estado: String,
    val origen: String,
    val huellaVersion: Int,
    val huellaValor: String?,
    val senalesFuertes: String,
    val confirmadaEn: Instant?,
    val ultimaObservacion: Instant,
)

/**
 * Asociaciones EPG de un Canal.
 *
 * La tabla existía desde el esquema v1 pero no tenía DAO porque la EPG todavía
 * no escribe Asociaciones. La fusión de Canales (ADR-0004:60) necesita moverlas
 * y resolver el conflicto de identificadores distintos para la misma guía.
 */
@Dao
@Suppress("TooManyFunctions")
interface AsociacionDao {
    @Insert
    suspend fun insertar(fila: AsociacionEntity): Long

    @Insert
    suspend fun insertarTodos(filas: List<AsociacionEntity>): List<Long>

    @Query("SELECT * FROM Asociacion WHERE canalId = :canalId ORDER BY fuenteGuiaId, channelIdTexto, id")
    suspend fun porCanal(canalId: Long): List<AsociacionEntity>

    /**
     * Reasigna una Asociación a otro Canal.
     *
     * Se aplica fila por fila: el índice único global
     * `(fuenteGuiaId, channelIdTexto)` obliga a resolver primero los pares que
     * ya existen en el Canal destino.
     */
    @Query("UPDATE Asociacion SET canalId = :canalId WHERE id = :id")
    suspend fun actualizarCanal(
        id: Long,
        canalId: Long,
    ): Int

    @Query("DELETE FROM Asociacion WHERE canalId = :canalId AND fuenteGuiaId = :fuenteGuiaId")
    suspend fun eliminarPorCanalYFuente(
        canalId: Long,
        fuenteGuiaId: Long,
    ): Int

    @Query("DELETE FROM Asociacion WHERE id = :id")
    suspend fun eliminar(id: Long): Int

    @Query("SELECT * FROM Asociacion WHERE id = :id")
    suspend fun porId(id: Long): AsociacionEntity?

    @Query("SELECT * FROM Asociacion WHERE fuenteGuiaId = :fuenteGuiaId ORDER BY channelIdTexto, id")
    suspend fun porFuente(fuenteGuiaId: Long): List<AsociacionEntity>

    /** Asociaciones de una Fuente con nombre y `tvg-id` del Canal en una sola consulta (S10). */
    @Query(
        """
        SELECT a.id AS id, a.canalId AS canalId, c.nombre AS canalNombre, c.tvgId AS canalTvgId,
            a.channelIdTexto AS channelIdTexto, a.fuenteGuiaId AS fuenteGuiaId, a.estado AS estado,
            a.origen AS origen, a.huellaVersion AS huellaVersion, a.huellaValor AS huellaValor,
            a.senalesFuertes AS senalesFuertes, a.confirmadaEn AS confirmadaEn,
            a.ultimaObservacion AS ultimaObservacion
        FROM Asociacion a
        LEFT JOIN Canal c ON c.id = a.canalId
        WHERE a.fuenteGuiaId = :fuenteGuiaId
        ORDER BY a.channelIdTexto, a.id
        """,
    )
    suspend fun porFuenteConDetalle(fuenteGuiaId: Long): List<AsociacionConDetalle>

    @Query("SELECT * FROM Asociacion WHERE id IN (:ids) ORDER BY id")
    suspend fun porIds(ids: List<Long>): List<AsociacionEntity>

    @Query(
        "SELECT * FROM Asociacion WHERE fuenteGuiaId = :fuenteGuiaId AND channelIdTexto = :channelId LIMIT 1",
    )
    suspend fun porFuenteYCanal(
        fuenteGuiaId: Long,
        channelId: String,
    ): AsociacionEntity?

    @Update
    suspend fun actualizar(fila: AsociacionEntity): Int

    /** Actualización agrupada de un lote, dentro de la transacción que la invoca. */
    @Update
    suspend fun actualizarTodos(filas: List<AsociacionEntity>)

    @Query("DELETE FROM Asociacion WHERE fuenteGuiaId = :fuenteGuiaId")
    suspend fun eliminarPorFuente(fuenteGuiaId: Long): Int

    @Query("SELECT COUNT(*) FROM Asociacion WHERE fuenteGuiaId = :fuenteGuiaId AND estado = :estado")
    suspend fun contarPorEstado(
        fuenteGuiaId: Long,
        estado: String,
    ): Int

    @Query(
        """
        SELECT a.canalId AS canalId, c.nombre AS nombre, a.channelIdTexto AS channelIdTexto,
            a.fuenteGuiaId AS fuenteGuiaId, f.generacionPublicadaId AS generacionId, a.estado AS estado
        FROM Asociacion a
        INNER JOIN Canal c ON c.id = a.canalId
        INNER JOIN FuenteGuia f ON f.id = a.fuenteGuiaId
        WHERE f.generacionPublicadaId IS NOT NULL
          AND (:fuenteGuiaId IS NULL OR a.fuenteGuiaId = :fuenteGuiaId)
        ORDER BY c.nombre, c.id, a.fuenteGuiaId
        """,
    )
    suspend fun conCanalYGuia(fuenteGuiaId: Long?): List<CanalConGuia>

    @Query("SELECT COUNT(*) FROM Asociacion")
    suspend fun contar(): Int

    /**
     * Programa vigente a [ahora] de varios Canales en una sola consulta.
     *
     * Solo cuentan Asociaciones confirmadas cuya Fuente de guía tenga
     * generación publicada; el orden deja primero una fila por Canal para que
     * la UI deduplique sin consultas adicionales.
     */
    @Query(
        """
        SELECT a.canalId AS canalId, p.titulo AS titulo, p.inicio AS inicio, p.fin AS fin
        FROM Asociacion a
        INNER JOIN FuenteGuia f ON f.id = a.fuenteGuiaId
        INNER JOIN Programa p
            ON p.generacionId = f.generacionPublicadaId
            AND p.fuenteGuiaId = a.fuenteGuiaId
            AND p.channelIdTexto = a.channelIdTexto
        WHERE a.canalId IN (:canalIds)
          AND a.estado = 'confirmada'
          AND f.generacionPublicadaId IS NOT NULL
          AND p.inicio <= :ahora
          AND p.fin > :ahora
        ORDER BY a.canalId, a.fuenteGuiaId, p.id
        """,
    )
    suspend fun programasActuales(
        canalIds: List<Long>,
        ahora: Instant,
    ): List<ProgramaActualFila>

    /**
     * Programa siguiente a [ahora] de varios Canales en una sola consulta.
     *
     * Complementa a [programasActuales] para la zona superior del reproductor
     * (S7): el orden deja primero una fila por Canal y prefiere la Asociación
     * de menor `fuenteGuiaId`, igual que el programa actual.
     */
    @Query(
        """
        SELECT a.canalId AS canalId, p.titulo AS titulo, p.inicio AS inicio, p.fin AS fin
        FROM Asociacion a
        INNER JOIN FuenteGuia f ON f.id = a.fuenteGuiaId
        INNER JOIN Programa p
            ON p.generacionId = f.generacionPublicadaId
            AND p.fuenteGuiaId = a.fuenteGuiaId
            AND p.channelIdTexto = a.channelIdTexto
        WHERE a.canalId IN (:canalIds)
          AND a.estado = 'confirmada'
          AND f.generacionPublicadaId IS NOT NULL
          AND p.inicio > :ahora
        ORDER BY a.canalId, a.fuenteGuiaId, p.inicio ASC, p.id ASC
        """,
    )
    suspend fun programasSiguientes(
        canalIds: List<Long>,
        ahora: Instant,
    ): List<ProgramaActualFila>

    /**
     * Programas de todos los Canales con Asociación confirmada dentro de una
     * ventana, en una sola consulta para la cuadrícula horaria (S6).
     *
     * Devuelve también `fuenteGuiaId` para que el repositorio conserve solo la
     * Asociación elegida por Canal (la de menor fuente, igual que al abrir un
     * Canal). El orden deja los programas de cada Canal por inicio.
     */
    @Query(
        """
        SELECT a.canalId AS canalId, a.fuenteGuiaId AS fuenteGuiaId, p.id AS id,
            p.channelIdTexto AS channelIdTexto, p.titulo AS titulo, p.inicio AS inicio,
            p.fin AS fin, p.descripcion AS descripcion, p.subtitulo AS subtitulo,
            p.categoria AS categoria, p.episodeNum AS episodeNum, p.idioma AS idioma
        FROM Asociacion a
        INNER JOIN FuenteGuia f ON f.id = a.fuenteGuiaId
        INNER JOIN Programa p
            ON p.generacionId = f.generacionPublicadaId
            AND p.fuenteGuiaId = a.fuenteGuiaId
            AND p.channelIdTexto = a.channelIdTexto
        WHERE a.estado = 'confirmada'
          AND f.generacionPublicadaId IS NOT NULL
          AND (:fuenteGuiaId IS NULL OR a.fuenteGuiaId = :fuenteGuiaId)
          AND p.fin > :desde
          AND p.inicio < :hasta
        ORDER BY a.canalId, a.fuenteGuiaId, p.inicio ASC, p.id ASC
        """,
    )
    suspend fun programasCuadricula(
        fuenteGuiaId: Long?,
        desde: Instant,
        hasta: Instant,
    ): List<ProgramaCuadricula>
}

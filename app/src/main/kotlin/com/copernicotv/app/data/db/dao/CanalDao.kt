package com.copernicotv.app.data.db.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.copernicotv.app.data.CanalBusqueda
import com.copernicotv.app.data.db.entities.CanalEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/** Proyección mínima del selector de Asociación (H-05). */
data class CanalOpcionProyeccion(
    val id: Long,
    val nombre: String?,
)

@Suppress("TooManyFunctions")
@Dao
interface CanalDao {
    @Insert
    suspend fun insertar(canal: CanalEntity): Long

    @Insert
    suspend fun insertarTodos(canales: List<CanalEntity>): List<Long>

    @Update
    suspend fun actualizar(canal: CanalEntity): Int

    /** Actualización agrupada de canales de un lote, en una sola transacción. */
    @Update
    suspend fun actualizarTodos(canales: List<CanalEntity>)

    @Query("DELETE FROM Canal WHERE id = :id")
    suspend fun eliminar(id: Long): Int

    @Query("SELECT * FROM Canal WHERE id = :id")
    suspend fun porId(id: Long): CanalEntity?

    @Query("SELECT * FROM Canal WHERE fuenteId = :fuenteId ORDER BY id")
    suspend fun porFuente(fuenteId: Long): List<CanalEntity>

    /**
     * Página de identidades de una Fuente para la reconciliación.
     *
     * Es una consulta *keyset*: usa `id > :ultimoId` para no repetir filas y
     * no pagar el costo de `OFFSET` en catálogos grandes. El llamador avanza
     * `ultimoId` con el `id` de la última fila de cada página.
     */
    @Query(
        """
        SELECT id, nombre, tvgId, claveCanonica, claveUnicidad, claveDerivable,
            estado, evidencia, decision, urlStreamHmac
        FROM Canal
        WHERE fuenteId = :fuenteId AND id > :ultimoId
        ORDER BY id
        LIMIT :limite
        """,
    )
    suspend fun identidadesPorFuente(
        fuenteId: Long,
        ultimoId: Long,
        limite: Int,
    ): List<CanalIdentidadProyeccion>

    /** Entidades completas de un lote de ids, para escribir solo lo cambiado. */
    @Query("SELECT * FROM Canal WHERE id IN (:ids)")
    suspend fun porIds(ids: List<Long>): List<CanalEntity>

    @Query("SELECT * FROM Canal WHERE fuenteId = :fuenteId AND tvgId = :tvgId LIMIT 1")
    suspend fun porTvgId(
        fuenteId: Long,
        tvgId: String,
    ): CanalEntity?

    /**
     * Canales que declaran `tvg-id`, para la heurística de E5-T4.
     *
     * La búsqueda es global porque una `FuenteGuia` puede asociarse con Canales
     * de cualquier Fuente M3U; el `tvg-id` sigue siendo la única señal de la
     * heurística (DC-06).
     */
    @Query("SELECT * FROM Canal WHERE tvgId IS NOT NULL AND tvgId != '' ORDER BY id")
    suspend fun todosConTvgId(): List<CanalEntity>

    /**
     * Catálogo completo. **No usar en UI** (H-05): materializa todas las filas
     * y todas las columnas. Queda solo para pruebas instrumentadas y
     * diagnósticos; el selector de Asociación usa [opcionesDeAsociacion].
     */
    @Query("SELECT * FROM Canal ORDER BY nombre, id")
    suspend fun todos(): List<CanalEntity>

    /**
     * Opciones del selector de Asociación: solo `id` y `nombre`, con búsqueda
     * incremental y un tope de filas (H-05, S14).
     *
     * El llamador pide `limite + 1` para saber si hay más resultados sin
     * ejecutar un `COUNT(*)` adicional.
     */
    @Query(
        """
        SELECT id, nombre FROM Canal
        WHERE (:consulta = '' OR nombre LIKE '%' || :consulta || '%')
        ORDER BY nombre COLLATE NOCASE, id
        LIMIT :limite
        """,
    )
    suspend fun opcionesDeAsociacion(
        consulta: String,
        limite: Int,
    ): List<CanalOpcionProyeccion>

    @Query("SELECT * FROM Canal WHERE fuenteId = :fuenteId AND claveUnicidad = :clave LIMIT 1")
    suspend fun porClaveUnicidad(
        fuenteId: Long,
        clave: String,
    ): CanalEntity?

    /**
     * Libera la clave de unicidad de todas las filas que pasan a B antes de
     * escribir la evidencia de colisión (E4-T1).
     *
     * El orden es contractual: con el índice único `(fuenteId, claveUnicidad)`,
     * escribir primero la evidencia o la nueva clave haría fallar la
     * transacción. La sentencia deja las N filas sin clave en una sola pasada.
     */
    @Query(
        """
        UPDATE Canal
        SET estado = 'B', claveUnicidad = NULL, actualizadoEn = :actualizadoEn
        WHERE id IN (:ids) AND claveUnicidad IS NOT NULL
        """,
    )
    suspend fun liberarClaves(
        ids: List<Long>,
        actualizadoEn: Instant,
    ): Int

    @Query("SELECT COUNT(*) FROM Canal")
    suspend fun contar(): Int

    @Query("SELECT COUNT(*) FROM Canal WHERE fuenteId = :fuenteId")
    suspend fun contarPorFuente(fuenteId: Long): Int

    @Query(
        """
        SELECT c.* FROM Canal c
        INNER JOIN Apariencia a ON a.canalId = c.id
        WHERE a.listaId = :listaId
        ORDER BY a.orden, a.id
        """,
    )
    fun catalogoDeLista(listaId: Long): Flow<List<CanalEntity>>

    /**
     * Búsqueda paginada de la Lista activa.
     *
     * `GROUP BY c.id` garantiza una sola fila por Canal aunque tenga varias
     * Apariencias en la misma Lista. El orden usa la primera Apariencia visible
     * para que dos consultas consecutivas devuelvan la misma página.
     *
     * Las columnas de grupo, historial y Apariencia alimentan los modos A/B/C.
     * La clave primaria del Canal sigue siendo la identidad de la fila; el
     * historial es opcional y puede no existir.
     */
    @Query(
        """
        SELECT c.id AS id, c.nombre AS nombre,
            EXISTS(SELECT 1 FROM Favorito f WHERE f.canalId = c.id) AS esFavorito,
            EXISTS(SELECT 1 FROM OcultacionCanal oc WHERE oc.canalId = c.id) AS estaOculto,
            a.grupoId AS grupoId,
            g.nombre AS grupoNombre,
            h.fecha AS ultimaReproduccionEpochMs,
            a.id AS aparienciaId,
            a.orden AS ordenManual
        FROM Canal c
        INNER JOIN Apariencia a ON a.canalId = c.id
        LEFT JOIN Grupo g ON g.id = a.grupoId
        LEFT JOIN Historial h ON h.canalId = c.id
        WHERE a.listaId = (
            SELECT id FROM Lista WHERE estado = 'activa' ORDER BY id DESC LIMIT 1
        )
          AND (:texto = '' OR c.nombre LIKE :patron ESCAPE '!')
          AND (:grupoId IS NULL OR a.grupoId = :grupoId)
          AND (
              :pais IS NULL
              OR instr(
                  lower(char(10) || coalesce(c.atributosExtra, '') || char(10)),
                  char(10) || 'tvg-country=' || lower(:pais) || char(10)
              ) > 0
              OR (
                  instr(
                      lower(char(10) || coalesce(c.atributosExtra, '') || char(10)),
                      char(10) || 'tvg-country='
                  ) = 0
                  AND a.groupTitle IS NOT NULL
                  AND instr(a.groupTitle, '|') > 0
                  AND trim(substr(a.groupTitle, 1, instr(a.groupTitle, '|') - 1)) IN (:prefijosDerivados)
              )
          )
          AND (:soloFavoritos = 0 OR EXISTS(
              SELECT 1 FROM Favorito f2 WHERE f2.canalId = c.id
          ))
          AND (:incluirOcultos = 1 OR NOT EXISTS(
              SELECT 1 FROM OcultacionCanal oc2 WHERE oc2.canalId = c.id
          ))
          AND (
              :incluirOcultos = 1 OR a.grupoId IS NULL OR NOT EXISTS(
                  SELECT 1 FROM OcultacionGrupo og WHERE og.grupoId = a.grupoId
              )
          )
        GROUP BY c.id, c.nombre
        ORDER BY MIN(a.orden), MIN(a.id)
        """,
    )
    fun buscarEnListaActiva(
        texto: String,
        patron: String,
        grupoId: Long?,
        pais: String?,
        soloFavoritos: Boolean,
        incluirOcultos: Boolean,
        prefijosDerivados: List<String>,
    ): PagingSource<Int, CanalBusqueda>

    /**
     * Universo de zapeo (E6-T6): identificadores de los Canales visibles de la
     * Lista activa —sin ocultos de Canal ni de Grupo— en el orden manual del
     * listado. Es el mismo universo que [buscarEnListaActiva] sin filtros,
     * reducido a los identificadores para no duplicar la fuente del Catálogo.
     */
    @Query(
        """
        SELECT c.id
        FROM Canal c
        INNER JOIN Apariencia a ON a.canalId = c.id
        WHERE a.listaId = (
            SELECT id FROM Lista WHERE estado = 'activa' ORDER BY id DESC LIMIT 1
        )
          AND NOT EXISTS(SELECT 1 FROM OcultacionCanal oc WHERE oc.canalId = c.id)
          AND (a.grupoId IS NULL OR NOT EXISTS(
              SELECT 1 FROM OcultacionGrupo og WHERE og.grupoId = a.grupoId
          ))
        GROUP BY c.id
        ORDER BY MIN(a.orden), MIN(a.id)
        """,
    )
    suspend fun idsZapeoListaActiva(): List<Long>

    /**
     * Todos los Canales filtrados de la Lista activa, sin paginación SQL.
     *
     * La usa el `PagingSource` en memoria de los modos A/B/C, que necesita la
     * lista completa para ordenarla con la collation de `:core`. El `ORDER BY`
     * es solo un desempate estable; la ordenación real ocurre en Kotlin.
     */
    @Query(
        """
        SELECT c.id AS id, c.nombre AS nombre,
            EXISTS(SELECT 1 FROM Favorito f WHERE f.canalId = c.id) AS esFavorito,
            EXISTS(SELECT 1 FROM OcultacionCanal oc WHERE oc.canalId = c.id) AS estaOculto,
            a.grupoId AS grupoId,
            g.nombre AS grupoNombre,
            h.fecha AS ultimaReproduccionEpochMs,
            a.id AS aparienciaId,
            a.orden AS ordenManual
        FROM Canal c
        INNER JOIN Apariencia a ON a.canalId = c.id
        LEFT JOIN Grupo g ON g.id = a.grupoId
        LEFT JOIN Historial h ON h.canalId = c.id
        WHERE a.listaId = (
            SELECT id FROM Lista WHERE estado = 'activa' ORDER BY id DESC LIMIT 1
        )
          AND (:texto = '' OR c.nombre LIKE :patron ESCAPE '!')
          AND (:grupoId IS NULL OR a.grupoId = :grupoId)
          AND (
              :pais IS NULL
              OR instr(
                  lower(char(10) || coalesce(c.atributosExtra, '') || char(10)),
                  char(10) || 'tvg-country=' || lower(:pais) || char(10)
              ) > 0
              OR (
                  instr(
                      lower(char(10) || coalesce(c.atributosExtra, '') || char(10)),
                      char(10) || 'tvg-country='
                  ) = 0
                  AND a.groupTitle IS NOT NULL
                  AND instr(a.groupTitle, '|') > 0
                  AND trim(substr(a.groupTitle, 1, instr(a.groupTitle, '|') - 1)) IN (:prefijosDerivados)
              )
          )
          AND (:soloFavoritos = 0 OR EXISTS(
              SELECT 1 FROM Favorito f2 WHERE f2.canalId = c.id
          ))
          AND (:incluirOcultos = 1 OR NOT EXISTS(
              SELECT 1 FROM OcultacionCanal oc2 WHERE oc2.canalId = c.id
          ))
          AND (
              :incluirOcultos = 1 OR a.grupoId IS NULL OR NOT EXISTS(
                  SELECT 1 FROM OcultacionGrupo og WHERE og.grupoId = a.grupoId
              )
          )
        GROUP BY c.id, c.nombre
        ORDER BY c.id
        """,
    )
    suspend fun buscarEnListaActivaTodos(
        texto: String,
        patron: String,
        grupoId: Long?,
        pais: String?,
        soloFavoritos: Boolean,
        incluirOcultos: Boolean,
        prefijosDerivados: List<String>,
    ): List<CanalBusqueda>

    /**
     * Atributos extra de los Canales de la Lista activa.
     *
     * La UI deriva de aquí los países disponibles (`tvg-country`); se leen los
     * atributos crudos y se decodifican con `CodecAtributosExtra`, sin cambiar
     * el esquema de la base.
     */
    @Query(
        """
        SELECT DISTINCT c.atributosExtra
        FROM Canal c
        INNER JOIN Apariencia a ON a.canalId = c.id
        WHERE a.listaId = (
            SELECT id FROM Lista WHERE estado = 'activa' ORDER BY id DESC LIMIT 1
        )
          AND c.atributosExtra IS NOT NULL
        """,
    )
    fun atributosExtraDeListaActiva(): Flow<List<String>>

    /**
     * `group-title` distintos de los Canales de la Lista activa que no
     * declaran `tvg-country`; de aquí sale el país derivado del formato
     * "País | Categoría".
     */
    @Query(
        """
        SELECT DISTINCT a.groupTitle
        FROM Apariencia a
        INNER JOIN Canal c ON c.id = a.canalId
        WHERE a.listaId = (
            SELECT id FROM Lista WHERE estado = 'activa' ORDER BY id DESC LIMIT 1
        )
          AND a.groupTitle IS NOT NULL
          AND instr(
              lower(char(10) || coalesce(c.atributosExtra, '') || char(10)),
              char(10) || 'tvg-country='
          ) = 0
        """,
    )
    fun groupTitlesDeListaActiva(): Flow<List<String>>

    /** Logo cifrado de un Canal para decodificarlo bajo demanda en la UI. */
    @Query("SELECT logoUrlCifrada FROM Canal WHERE id = :id")
    suspend fun logoCifrado(id: Long): ByteArray?
}

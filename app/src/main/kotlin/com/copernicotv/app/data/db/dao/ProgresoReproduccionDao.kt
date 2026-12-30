package com.copernicotv.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.copernicotv.app.data.db.entities.ProgresoReproduccionEntity
import kotlinx.coroutines.flow.Flow

/** Canal hermano del mismo grupo, usado para ofrecer el siguiente capítulo (S19). */
data class CanalEnGrupo(
    val canalId: Long,
    val nombre: String?,
)

@Dao
interface ProgresoReproduccionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(fila: ProgresoReproduccionEntity)

    @Query("SELECT * FROM ProgresoReproduccion WHERE canalId = :canalId")
    suspend fun porCanal(canalId: Long): ProgresoReproduccionEntity?

    /**
     * Traslada el progreso al Canal superviviente de una fusión.
     *
     * Solo se usa cuando el superviviente no tiene progreso propio: la PK
     * `canalId` no admite dos filas para el mismo Canal.
     */
    @Query("UPDATE ProgresoReproduccion SET canalId = :hacia WHERE canalId = :desde")
    suspend fun moverCanal(
        desde: Long,
        hacia: Long,
    ): Int

    @Query("DELETE FROM ProgresoReproduccion WHERE canalId = :canalId")
    suspend fun eliminarPorCanal(canalId: Long): Int

    @Query("DELETE FROM ProgresoReproduccion")
    suspend fun borrarTodo(): Int

    @Query("SELECT * FROM ProgresoReproduccion WHERE serieClave = :clave AND visto = 1")
    suspend fun vistosDeSerie(clave: String): List<ProgresoReproduccionEntity>

    @Query("SELECT * FROM ProgresoReproduccion")
    fun observarTodo(): Flow<List<ProgresoReproduccionEntity>>

    /**
     * Canales que comparten grupo con el indicado, en cualquier Lista donde
     * ambos aparezcan juntos. Acota la búsqueda del siguiente capítulo al
     * grupo de la serie en lugar de recorrer las 130.000 filas del catálogo.
     */
    @Query(
        """
        SELECT DISTINCT c.id AS canalId, c.nombre AS nombre
        FROM Apariencia actual
        INNER JOIN Apariencia hermana
            ON hermana.listaId = actual.listaId AND hermana.grupoId = actual.grupoId
        INNER JOIN Canal c ON c.id = hermana.canalId
        WHERE actual.canalId = :canalId
          AND actual.grupoId IS NOT NULL
          AND c.nombre IS NOT NULL
        """,
    )
    suspend fun canalesMismoGrupo(canalId: Long): List<CanalEnGrupo>
}

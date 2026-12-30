package com.copernicotv.app.data.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

/**
 * Posición de reproducción de un Canal bajo demanda (S19).
 *
 * La identidad es `canalId`: la misma fila sobrevive a las actualizaciones de
 * la Lista porque el Canal conserva su PK. La FK en cascada retira el progreso
 * solo si el Canal se elimina de verdad. `serieClave`, `temporada` y `episodio`
 * se derivan del nombre al guardar para contar capítulos vistos sin re-parsear
 * toda la Lista.
 */
@Entity(
    tableName = "ProgresoReproduccion",
    foreignKeys = [
        ForeignKey(
            entity = CanalEntity::class,
            parentColumns = ["id"],
            childColumns = ["canalId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("serieClave")],
)
data class ProgresoReproduccionEntity(
    @PrimaryKey val canalId: Long,
    val posicionMs: Long,
    val duracionMs: Long,
    val visto: Boolean,
    val serieClave: String? = null,
    val temporada: Int? = null,
    val episodio: Int? = null,
    val actualizadoEn: Instant,
)

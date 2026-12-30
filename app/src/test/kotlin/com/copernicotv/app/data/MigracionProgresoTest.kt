package com.copernicotv.app.data

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.copernicotv.app.data.db.Migraciones
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Migración Room v5 -> v6: `ProgresoReproduccion` se crea sin tocar las filas
 * existentes, con su índice y la FK en cascada a `Canal` (S19).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigracionProgresoTest {
    @Test
    fun `crea la tabla de progreso y conserva los datos de la v5`() {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        val archivo = File(contexto.filesDir, "migracion-v5-a-v6.db")
        archivo.delete()
        val helper =
            FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration
                    .builder(contexto)
                    .name(archivo.absolutePath)
                    .callback(
                        object : SupportSQLiteOpenHelper.Callback(5) {
                            override fun onCreate(db: SupportSQLiteDatabase) {
                                db.execSQL(
                                    "CREATE TABLE `Canal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                                        "`nombre` TEXT)",
                                )
                                db.execSQL(
                                    "CREATE TABLE `Historial` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                                        "`canalId` INTEGER NOT NULL, `fecha` INTEGER NOT NULL)",
                                )
                                db.execSQL("INSERT INTO Canal (id, nombre) VALUES (1, 'Canal v5')")
                                db.execSQL("INSERT INTO Historial (canalId, fecha) VALUES (1, 1000)")
                            }

                            override fun onUpgrade(
                                db: SupportSQLiteDatabase,
                                oldVersion: Int,
                                newVersion: Int,
                            ) = Unit
                        },
                    )
                    .build(),
            )
        try {
            val db = helper.writableDatabase
            db.execSQL("PRAGMA foreign_keys = ON")

            Migraciones.MIGRACION_5_6.migrate(db)

            db.query("SELECT nombre FROM Canal WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Canal v5", cursor.getString(0))
            }
            db.query("SELECT canalId, fecha FROM Historial").use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
                assertEquals(1000L, cursor.getLong(1))
            }
            db.execSQL(
                "INSERT INTO ProgresoReproduccion " +
                    "(canalId, posicionMs, duracionMs, visto, serieClave, temporada, episodio, actualizadoEn) " +
                    "VALUES (1, 21000, 60000, 0, NULL, NULL, NULL, 1000)",
            )
            db.query("SELECT COUNT(*) FROM ProgresoReproduccion").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            val indices =
                mutableListOf<String>()
            db.query("PRAGMA index_list('ProgresoReproduccion')").use { cursor ->
                while (cursor.moveToNext()) {
                    indices += cursor.getString(1)
                }
            }
            assertTrue(indices.any { it == "index_ProgresoReproduccion_serieClave" })

            db.execSQL("DELETE FROM Canal WHERE id = 1")
            db.query("SELECT COUNT(*) FROM ProgresoReproduccion").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        } finally {
            helper.close()
            archivo.delete()
        }
    }
}

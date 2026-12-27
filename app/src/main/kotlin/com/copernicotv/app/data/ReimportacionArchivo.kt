package com.copernicotv.app.data

import android.net.Uri
import com.copernicotv.app.data.db.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

/** Lista ofrecida para reimportar durante la recuperación (mejora #9, S6). */
data class ListaReimportable(
    val id: Long,
    val nombre: String,
    val fuente: String,
)

/**
 * Acceso de solo lectura al documento M3U elegido con el selector del sistema.
 *
 * Vive en datos y abre un flujo en streaming: el documento nunca se carga
 * completo en memoria ni se fuerza a UTF-8 (mejora #9, S6).
 */
fun interface AbrirDocumento {
    /** Flujo abierto o `null` si el documento no se puede leer. */
    suspend fun abrir(uri: Uri): InputStream?
}

/**
 * Listas para reimportar con el nombre de su Fuente.
 *
 * Lee Fuentes y Listas una sola vez cada una, sin consultas por fila.
 */
@Singleton
class ReimportacionListasRepositorio
    @Inject
    constructor(
        private val db: AppDatabase,
    ) {
        suspend fun listar(): List<ListaReimportable> =
            withContext(Dispatchers.IO) {
                val fuentes = db.fuenteDao().todas().associateBy { it.id }
                db.listaDao().listar().map { lista ->
                    ListaReimportable(
                        id = lista.id,
                        nombre = lista.nombre,
                        fuente = fuentes[lista.fuenteId]?.nombre.orEmpty(),
                    )
                }
            }
    }

/**
 * Indica si el flujo tiene algún byte no blanco, leyendo por bloques.
 *
 * No cierra el flujo ni retiene el documento en memoria: es la comprobación
 * previa a dejar una reimportación pendiente de confirmación.
 */
fun InputStream.tieneContenidoNoBlanco(): Boolean {
    val bloque = ByteArray(BLOQUE_LECTURA)
    while (true) {
        val leidos = read(bloque)
        if (leidos < 0) return false
        for (indice in 0 until leidos) {
            val byte = bloque[indice].toInt() and 0xFF
            if (byte !in 0x09..0x0D && byte != 0x20) return true
        }
    }
}

private const val BLOQUE_LECTURA = 8 * 1024

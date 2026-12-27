package com.copernicotv.app.data

import androidx.paging.PagingSource
import androidx.paging.PagingState
import kotlinx.coroutines.CancellationException

/**
 * `PagingSource` que completa cada página con datos derivados en un solo lote.
 *
 * La fuente base sigue siendo la dueña del orden y la paginación; este
 * envoltorio consulta el programa actual de los Canales de cada página (sin
 * N+1) y propaga la invalidación en ambos sentidos.
 */
internal class EnriquecidoPagingSource(
    private val base: PagingSource<Int, CanalBusqueda>,
    private val cargarProgramas: suspend (List<Long>) -> Map<Long, ProgramaActual>,
) : PagingSource<Int, CanalBusqueda>() {
    private var invalidando = false

    init {
        base.registerInvalidatedCallback {
            if (invalidando) return@registerInvalidatedCallback
            invalidando = true
            try {
                invalidate()
            } finally {
                invalidando = false
            }
        }
        registerInvalidatedCallback {
            if (invalidando) return@registerInvalidatedCallback
            invalidando = true
            try {
                base.invalidate()
            } finally {
                invalidando = false
            }
        }
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, CanalBusqueda> {
        val resultado = base.load(params)
        if (resultado !is LoadResult.Page) return resultado
        val filas = resultado.data
        if (filas.isEmpty()) return resultado
        return try {
            val programas = cargarProgramas(filas.map { fila -> fila.id })
            LoadResult.Page(
                data =
                    filas.map { fila ->
                        fila.copy().apply { programaActual = programas[fila.id] }
                    },
                prevKey = resultado.prevKey,
                nextKey = resultado.nextKey,
                itemsBefore = resultado.itemsBefore,
                itemsAfter = resultado.itemsAfter,
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            LoadResult.Error(error)
        }
    }

    override fun getRefreshKey(state: PagingState<Int, CanalBusqueda>): Int? = base.getRefreshKey(state)
}

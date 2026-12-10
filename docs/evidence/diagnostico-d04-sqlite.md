# D-04 — Diagnóstico del bloqueo del pool SQLite (248–296 s)

Estado: **diagnóstico por evidencia, sin cambio de producción en este cambio**. La corrección se propone para F-20. No se aumentaron timeouts.

## 1. Evidencia observada

Fuente: `campana-fisica-2026-12-02/f17-conexiones/xtream/43-logcat-deadlock.txt` (campaña F-17, 2026-12-09).

- `SQLiteConnectionPool`: «unable to grant a connection to thread 803 (arch_disk_io_1) with flags 0x2» durante **248,036 s → 296 s** (muestras cada 4 s).
- En cada muestra: `Connections: 1 active, 0 idle, 3 available`.
- `Requests in progress`: una única sentencia `UPDATE OR ABORT Canal … WHERE id = ?` o `UPDATE OR ABORT Apariencia … WHERE id = ?`, iniciada **1–24 ms antes** de la muestra.
- `AnrTimerService: error: canceling id=606502 pid=0 uid=10493 status=expired` a las 21:53:21.
- Desenlace: tras `force-stop`, no quedó ni conexión ni fuente: la escritura pendiente se revirtió.

## 2. Correlación con el código

| Hecho del log | Código que lo produce |
|---|---|
| `UPDATE … Canal` / `UPDATE … Apariencia` por fila, una sola conexión activa | `ActualizacionLotesEscritor.aplicar` (`app/…/ActualizacionLotesEscritor.kt:42-53`): por cada lote de 500 llama `db.canalDao().actualizarTodos(...)`, `db.aparienciaDao().actualizarTodas(...)`, `insertarTodas(...)` y `eliminarPorIds(...)`. |
| El hilo espera escrituras mientras esas sentencias se suceden | `ActualizacionRepositorio.aplicar` (`app/…/ActualizacionRepositorio.kt:163-232`) abre **una sola** `db.withTransaction` que envuelve `cargarFilasHistoricas`, `Reconciliador.reconciliar`, `liberarClaves`, todos los lotes (`escritorLotes.aplicar`, línea 195), las inserciones/observaciones por declaración (198-225), evidencias, ausencias y `finalizar`. Es una transacción de escritura de vida muy larga. |
| El alta Xtream no persistió | `ConexionRepositorio.guardar` (`app/…/ConexionRepositorio.kt:350-376`) abre **otra** transacción de escritura para `Conexion`/`Fuente`/`Lista`/`FuenteGuia`. SQLite permite un único escritor: esa segunda transacción espera a que termine la importación. |
| La importación pudo arrancar justo al guardar | `ConexionesViewModel.exito` (`app/…/ConexionesViewModel.kt:232-240`) llama a `programador.reconciliar()` tras alta/edición/borrado; `ProgramadorWorkManager.reconciliar` (`app/…/ProgramadorActualizaciones.kt:113-161`) cancela y re-encola trabajos periódicos, por lo que una actualización de catálogo puede iniciarse en paralelo con la operación del usuario. |

`AparienciaEscritor.upsert` y `reconciliar` (`AparienciaEscritor.kt:40,85`) abren además una transacción propia por fila en los caminos que las invocan fuera del escritor por lotes; multiplican la adquisición del escritor, pero **no** son la causa cargada: las sentencias del log son las `UPDATE` masivas del escritor por lotes.

## 3. Hipótesis evaluadas

1. **Pool sin conexiones libres** — descartada: el log informa `3 available`.
2. ** Una `UPDATE` individual lenta** — descartada: cada sentencia aparece iniciada 1–24 ms antes de la muestra, cuatro segundos después de la anterior.
3. **Falta de control de cancelación** (H-04) — descartada: `ensureActive()` existe entre lotes (`ActualizacionLotesEscritor.kt:46`) y entre declaraciones (`ActualizacionRepositorio.kt:201`).
4. **Transacción de escritura única y muy larga que retiene al escritor** — **confirmada por correlación**: explica simultáneamente la espera de 248–296 s, que la sentencia en curso sea siempre un `UPDATE` corto del importador, y que el alta se revirtiera al forzar el proceso.

Limitación de honestidad: el log no incluye el stack del hilo 803, así que la identidad exacta de la operación bloqueada se infiere del código que estaba ejecutándose y del momento del alta, no de un volcado de pila.

## 4. Corrección propuesta (F-20, separada de D-01/D-02/D-03)

No se aplica aquí: altera la atomicidad de A→B y necesita su propio diseño y verificación.

- Dividir `ActualizacionRepositorio.aplicar` en transacciones por lote (500 filas) en lugar de una única transacción, con un punto de control persistente para que una cancelación no deje un estado A/B a medias.
- Mantener la invariante A→B: liberar `clave_unicidad` de **todas** las filas que pasan a B antes de cualquier escritura, de forma idempotente y registrada, ahora que no hay una sola transacción global.
- Evitar transacciones anidadas por fila dentro de un lote: `AparienciaEscritor` debe ofrecer una operación que participe en la transacción del lote sin abrir la suya.
- Añadir una prueba de concurrencia: 100 000 canales importándose mientras se da de alta una conexión; aserción sobre tiempo de espera y sobre que no se pierde la conexión.
- No subir `busy_timeout`, `connectTimeout` ni tiempos de WorkManager: eso ocultaría el síntoma.

## 5. Qué no cambió en este trabajo

Ningún archivo de producción se modificó para D-04; no se instrumentó logcat adicional; no se reintentó la campaña ni se tocó el dispositivo más allá de la campaña ya documentada.

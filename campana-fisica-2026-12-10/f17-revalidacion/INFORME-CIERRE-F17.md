# F-17 — Informe de cierre (actualizado 2026-12-13)

Rama `fix/f17-cierre`, HEAD `1b8baf5de4262b78b42a1bde1986532519ad4e0a`. APK instalada en el dispositivo: **beta.8** (versionCode `8`, versionName `1.0.0-beta.8`, ABI arm64-v8a, firma v2 con el certificado oficial `5b4c21599c5724be6b56c0777990b25231ebe70ff1dff6e2932fb1dc3621f0f7`, SHA-256 del APK `19c0a8b525161b5f34f7566daf08d2b3b1a7c1c3f38cdf8bb15e4a218a271955`). No se desinstaló, no se ejecutó `pm clear`, no se borraron BD/preferencias/evidencias, no se modificaron los TXT originales y la lista funcional `zonacero` sigue intacta. No se creó PR, tag ni Release.

Dispositivo: SM-A356E, Android 16, ADB `192.168.1.6:40913`. Se restauró el `adb reverse tcp:8898 tcp:8898` para que el stub local sea alcanzable desde la app.

## 1. Inventario de archivos TXT

Se inventariaron **41 archivos `.txt`** en `/data/data/com.termux/files/home/storage/downloads/` (incluidos subdirectorios). Los diez archivos autorizados se procesaron íntegramente con `proveedores-archivos/analizar_todos.py` sin imprimir ni guardar credenciales; el resto quedó como inventario no usado.

| Archivo | Conexiones detectadas | Estado de red (Capa A) |
|---|---|---|
| `14-10_zonacero_lat.txt` | 68 | 68 BLOCKED desde el host |
| `15-10_avefenixtv_com.txt` | 7 | 7 BLOCKED |
| `17-10_myultratv_com.txt` | 6 | 6 BLOCKED |
| `19-10.txt` | 6 430 | 1 PASS (HTTP 200, 2 539 `#EXTINF`, `audio/x-mpegurl`, 1 807 ms), 3 399 FAIL, 3 030 BLOCKED |
| `128_listas_zk85…txt` | 128 | 128 BLOCKED |
| `150 listas dalive…txt` | 65 | 65 BLOCKED |
| `CUENTAS SUNSETV…txt` | 57 | 56 FAIL, 1 BLOCKED |
| `deluxe-tv.vip.txt` | 8 | 8 BLOCKED |
| `deluxeplay.live.txt` | 219 | 219 BLOCKED |
| `diegotv99.com_80.txt` | 65 | 65 BLOCKED |

El único proveedor con Capa A PASS es `19-10.-U6447` de `19-10.txt`. Los bloqueos/fallos son de red o del servidor remoto; no se atribuyeron a CoperNicoTV. Inventario sanitizado en `proveedores-archivos/todos/*.json`.

## 2. Fuente real integrada en la app (Capa B, beta.8)

Se creó la conexión **`Real 19-10 capaA-PASS`** con la URL M3U real del registro PASS. Evidencia:

- Guardado: `Resultado: conexiones_guardada`.
- Sonda: `Resultado: conexion_correcta` (HTTP 200, `audio/x-mpegurl`, 2 539 `#EXTINF`).
- Actualización de catálogo completada: `Lista: Real 19-10 capaA-PASS`, `Actualización: 0 nuevas, 2539 actualizadas, 0 ausentes`.
- Persistencia verificada con force-stop + arranque en frío: la fuente, la sonda correcta y el catálogo siguen presentes.

Esto cierra físicamente la importación de una fuente real compatible y la corrección de redirecciones (`RedireccionesHttp` compartida por sonda e importador): la misma URL que antes daba inconsistencies 4xx ahora sonda y importa correctamente.

Evidencia: `beta8/continuacion/10-conexiones.xml`, `22-cat2.xml`, `proveedores-archivos/integrar_pass.py`.

## 3. D-04 — contención SQLite: **PASS (físico)**

**Causa raíz**: `ActualizacionRepositorio.aplicar` mantenía `db.withTransaction` durante toda la reconciliación con un `INSERT` por canal y un `upsert` por apariencia; con catálogos grandes el escritor SQLite quedaba retenido y otro hilo esperaba 280–292 s (`UPDATE Canal`, véase `beta7/post/d04-recurrencia.log`).

**Corrección**: entidades preparadas en memoria e insertadas en lote con `canalDao().insertarTodos` y `aparienciaDao().insertarTodas` dentro de la misma transacción, conservando unicidad y rollback A→B (`puntoDeFallo`). Test `D04ConcurrenciaTest` con 2 000 canales y `withTimeout(30s)`.

**Validación física real**: durante la importación del catálogo real de 2 539 canales se monitorizó `adb logcat` para `SQLiteConnectionPool` en 12 muestras de 15 s (t=16, 31, 47, 63, 78, 94, 109, 125, 140, 156, 172, 187 s): **0 alertas en los 187 s** y la importación terminó con `2539 actualizadas`. Una ventana previa de 128 s también dio 0 alertas, frente a las 280–292 s de retención anterior. Evidencia: `beta8/continuacion/11-d04-monitor.txt`, `22-cat2.xml`.

## 4. H-01 — disparador de producción: **BLOCKED (entorno)**

`CoperNicoApplication.onCreate` ya invoca la reconstrucción cuando la guardia detecta pérdida de clave o cuando la fase ya estaba en curso; cubierto por `ReconstructorIndiceHmacGuiaTest` y por `:app:testDebugUnitTest` en CI. No existe UI, broadcast ni actividad en la APK de producción que permita provocar la pérdida de clave sin desinstalar, hacer `pm clear` ni borrar la BD, operaciones prohibidas por F-17 para no destruir los datos baseline. Por tanto **no hay ejecución física de H-01**; queda demostrado únicamente en JVM/CI. No se intentó eludir la guardia ni manipular el Keystore.

Evidencia: `INFORME-F17-REVALIDACION.md` §5 (fila H-01), CI `jvm-tests`/`app:testDebugUnitTest` en verde.

## 5. Criterio 8 — asociación XMLTV: **PASS (físico, fuente controlada local)**

La heurística `HeuristicaAsociacionEpg.proponer` propone asociación cuando el `tvg-id` del canal del catálogo es **idéntico y único** frente al `<channel id>` del XMLTV (`Estado: propuesta`), y la UI permite confirmarla antes de publicar actual/siguiente.

Se amplió el stub local con endpoints dedicados e ids únicos (`/lista-c8.m3u`, `/guia-c8.xml`, canales `f17.c8.uno` y `f17.c8.dos`) y se creó la conexión controlada **`F17 C8 Assoc`**. Secuencia verificada en dispositivo:

1. `Resultado: conexiones_guardada`, sonda `conexion_correcta`.
2. Catálogo: `Lista: F17 C8 Assoc`, `0 nuevas, 2 actualizadas`, canales `C8 Uno`/`C8 Dos` visibles.
3. Guía: `Guía: exitosa`, `Guía actualizada: 2026-12-13T14:06:27.490Z`.
4. Pestaña Guía, fuente `Guía F17 C8 Assoc`: `Asociaciones por resolver` con `C8 Dos — ID de guía: f17.c8.dos — Estado: propuesta` y `C8 Uno — ID de guía: f17.c8.uno — Estado: propuesta`.
5. Tras `Confirmar` en ambas: `C8 Dos — Ahora: C8 Ahora Dos — Siguiente: C8 Siguiente Dos` y `C8 Uno — Ahora: C8 Ahora Uno — Siguiente: C8 Siguiente Uno`.
6. Force-stop + arranque en frío: las asociaciones y la programación siguen visibles.

Evidencia: `beta8/continuacion/c8/creacion-guardada.png`, `16-sel-assoc.png` (propuestas), `18-confirm-dos.png` (programas), `22-cold-confirmado.png` (persistencia), y sus dumps XML.

**Alcance de la afirmación**: la validación es física en el dispositivo con un fixture controlado servido localmente, **no con un proveedor real de terceros**. Ninguno de los diez TXT autorizados expuso un XMLTV con `tvg-id` coincidente y programas verificables; el M3U real PASS no declaró guía en la muestra. No se probaron fuentes de terceros no autorizadas.

## 6. CI y pruebas

- Locales: `:core:test`, ktlint y detekt en verde.
- CI final `48931800334`: en verde `jvm-tests`, `static-analysis`, `apk`, `instrumented-mobile`, `instrumented-tv` y `p1-performance`. `p1-android` falla de forma **preexistente** por el artefacto nativo ausente `native/ffmpeg/install/arm64-v8a/lib/libavcodec.a` en ese job `workflow_dispatch`; no es regresión de F-17.
- Build Release de beta.8: workflow `f17-release-validation.yml`, run `48962318221`, verificado con `tools/ota/verificar-apk-release.sh` y `metadatos.txt` (certificado oficial y SHA-256 coincidentes).

## 7. Matriz final F-17

| Criterio | Estado | Evidencia / causa pendiente |
|---|---|---|
| Fuentes reales extraídas de TXT y probadas | **PASS** | 41 TXT, 10 procesados, 1 M3U real con 2 539 canales (Capa A) |
| Importación de al menos una fuente real compatible en la app | **PASS** | `Real 19-10 capaA-PASS`: `conexion_correcta` + `2539 actualizadas` en beta.8 |
| Corrección HTTP/redirecciones validada | **PASS** | `RedireccionesHttp` + sonda/importador coincidentes en fuente real |
| D-04 corregido y sin bloqueo | **PASS** | bulk inserts + 0 alertas `SQLiteConnectionPool` en 187 s durante import real de 2 539 canales |
| H-01 ejecutado y demostrado en escenario aislado de producción | **BLOCKED** | JVM/CI verde; sin disparador en la APK de producción sin destruir datos |
| XMLTV importado y asociado a canales | **PASS** | `F17 C8 Assoc`: dos `Estado: propuesta` por `tvg-id` exacto, confirmadas en UI |
| Programación visible en UI | **PASS** | `C8 Ahora Uno/Dos`, `C8 Siguiente Uno/Dos` tras confirmar |
| Persistencia tras cierre/apertura | **PASS** | verificada en beta.6, beta.7 y beta.8 con datos baseline |
| Integridad de datos anteriores | **PASS** | sin borrado; lista `zonacero` intacta |
| CI obligatorio verde | **PASS (con excepción preexistente)** | `48931800334` verde salvo `p1-android` por `libavcodec.a` |

## 8. Conclusión

Quedan demostrados físicamente en beta.8 la importación de una fuente real, la corrección HTTP, D-04, la asociación XMLTV por `tvg-id` y la visibilidad/persistencia de la programación. **El único bloqueo restante es H-01 en escenario físico de producción**, por ausencia de disparador sin destruir datos; está cubierto por JVM/CI.

**F-17 no se declara PASS completo** mientras H-01 carezca de demostración física. No se publicó PR, tag ni Release; la rama `fix/f17-cierre` está pusheada y el único cambio tracked local es `docs/evidence/validaciones-fisicas.md` (preexistente, no incluido).

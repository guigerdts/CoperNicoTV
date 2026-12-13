# Auditoría de compatibilidad IPTV — CoperNicoTV

Fecha: 2026-12-12, actualizada 2026-12-13. Rama `fix/f17-cierre`. APK instalada en el dispositivo: **beta.8** (versionCode 8; la beta.7 era la vigente cuando se redactó el cuerpo original). No se modificaron los archivos originales de proveedores, no se publicaron credenciales y no se ejecutaron Releases ni `release-publish.yml`.

> **Actualización 2026-12-13:** el registro `19-10.-U6447` se integró en beta.8 como `Real 19-10 capaA-PASS` y se importó físicamente (`2539 actualizadas`, sonda `conexion_correcta`), cerrando la compatibilidad M3U real. La inconsistencia de redirecciones quedó validada en esa fuente real. D-04 (§4) ya no está pendiente: se validó físicamente con 0 alertas `SQLiteConnectionPool` en 187 s durante la importación real. El criterio 8 (§7) se validó en dispositivo con un fixture XMLTV controlado local (`F17 C8 Assoc`): dos asociaciones por `tvg-id` exacto confirmadas en UI con programación visible y persistente. H-01 sigue cubierto solo por JVM/CI. Véase `INFORME-CIERRE-F17.md`.

## 1. Matriz de archivos analizados

Ruta real: `/data/data/com.termux/files/home/storage/downloads/` (equivalente a `/sdcard/Download`). Los diez archivos existen y se leyeron íntegramente mediante scripts que solo emitieron recuentos y metadatos sanitizados.

| Archivo | Estructura | Bloques/URLs | `get.php` | `xmltv.php` | Clasificación |
|---|---|---|---|---|---|
| `14-10_zonacero_lat.txt` | Bloques de panel con credenciales | 68 bloques | 68 | 68 | Inventario de conexiones Xtream |
| `15-10_avefenixtv_com.txt` | Bloques de panel | 7 bloques | 7 | 7 | Inventario Xtream |
| `17-10_myultratv_com.txt` | Bloques de panel | 6 bloques | 6 | 6 | Inventario Xtream |
| `19-10.txt` | URLs M3U con parámetros | 6 459 líneas, 183 hosts | 6 447 | 0 | TXT con URLs M3U (XTream `get.php`) |
| `128_listas_zk85.hofcepesp1.top (2).txt` | Inventario de líneas con credenciales | 256 URLs | 128 | 0 | Inventario de URLs Xtream |
| `150 listas dalive.site_8080 (3).txt` | Bloques + URLs | 132 bloques, 264 URLs | 132 | 0 | Inventario Xtream |
| `CUENTAS SUNSETV ACTUALIZADAS .txt` | Líneas con credenciales | 57 URLs | 57 | 0 | Inventario Xtream |
| `deluxe-tv.vip.txt` | Bloques de panel | 9 bloques | 9 | 0 | Inventario Xtream |
| `deluxeplay.live.txt` | Bloques de panel | 698 bloques | 698 | 0 | Inventario Xtream |
| `diegotv99.com_80.txt` | Bloques de panel | 74 bloques | 74 | 0 | Inventario Xtream |

**Ningún archivo contiene M3U descargado**: `#EXTM3U = 0` y `#EXTINF = 0` en todos. Son inventarios/URLs, no catálogos. Confundir la URL de una lista con el contenido de esa lista sería un error de clasificación.

## 2. Compatibilidad real con CoperNicoTV

| Capacidad | Estado real en el código |
|---|---|
| URL Xtream | `ConexionXtream` construye `player_api.php`, `get.php?…&type=m3u_plus&output=m3u8\|ts` y `xmltv.php` con credenciales codificadas (`URLEncoder`). Compatible con los parámetros `username`, `password`, `type`, `output` de los archivos. |
| Importación M3U por URL | `DescargaListaHttp` + `ImportadorM3U`: cabecera `#EXTM3U`, `#EXTINF`, `tvg-id`, `tvg-name`, `tvg-logo`, `group-title`, URL de reproducción y guías `url-tvg`/`x-tvg-url`/`tvg-url`. |
| XMLTV | `ParserXmltv` exige raíz `<tv>`, lee `<channel>` y `<programme>` y fechas `YYYYMMDDhhmm[ss] [±HHMM]`. |
| Asociación canal↔programa | `HeuristicaAsociacionEpg` propone asociación por `tvg-id` exacto y único; el usuario la confirma en la UI antes de publicar actual/siguiente. |
| Inventarios TXT de proveedores | **No soportados como formato importable por la app**. La app no parsea bloques de proveedor ni credenciales desde TXT; esos archivos son entrada para el operador/ADB. |
| Redirecciones | Antes: la sonda las validaba y el importador las seguía automáticamente. Ahora ambos usan `RedireccionesHttp` (máximo 3, `http`/`https`, sin credenciales en la autoridad). |

## 3. HTTP 200 directo frente a HTTP 4xx en la app

Hallazgos sanitizados:

- La petición directa de referencia y una petición con `User-Agent: Java/17` devolvieron el mismo código (200) y `Content-Type: application/octet-stream` para la fuente de prueba; descartamos el `User-Agent` como causa.
- `SondaConexion.abrir` fija `instanceFollowRedirects = false` y valida cada `Location`. `DescargaListaHttp` **no lo fijaba**, por lo que `HttpURLConnection` seguía redirecciones automáticamente sin la validación de la sonda: sonda e importador podían terminar en destinos distintos.
- No se dispone de traza del servidor remoto que demuestre por qué la petición de la app obtuvo 404; por tanto **no se atribuye el 4xx al proveedor** ni se afirma que sea un defecto de la app sin evidencia. La inconsistencia de redirecciones sí es atribuible a CoperNicoTV y se corrigió.

Clasificación de respuestas: 401/403 → `conexion_no_autorizado`; 404 → `conexion_no_encontrado`; 429 → límite; otros 4xx → `conexion_error_cliente`; 5xx → `conexion_error_servidor`. El importador usa `http_4xx`/`http_5xx` con el código HTTP en el diagnóstico.

## 4. D-04 — contención SQLite (no modificado)

`SQLiteConnectionPool` bloqueó 280–292 s por `UPDATE Canal` (`beta7/post/d04-recurrencia.log`). La transacción prolongada está en `ActualizacionRepositorio.aplicar`, que envuelve toda la reconciliación en `db.withTransaction` mientras otro hilo (`arch_disk_io_1`) espera una conexión de escritura. Afecta a la persistencia y a cualquier operación de BD posterior; no altera las solicitudes HTTP ya emitidas. No se cambió el código ni se reinició la app como solución.

## 5. Pruebas ejecutadas

- Capa A real: cuatro archivos procesados, 264+ entradas intentadas; resultados sanitizados en `proveedores-archivos/*/resultados.json`.
- Capa B real en beta.7: proveedor Xtream `14-10-12` con sonda correcta, catálogo importado, guía exitosa y persistencia tras reinicio; dos URLs M3U de `19-10` guardadas pero con sonda `http_4xx`.
- Locales: `:core:test`, `:core:ktlintCheck`, `:core:detekt`, `:app:ktlintCheck`, `:app:detekt` en verde.
- `gga run` en verde para todos los commits del cambio (`5d822c3`, `8586190`, `b0e776b`).
- CI del branch: https://github.com/guigerdts/CoperNicoTV/actions/runs/48913521117. En verde `jvm-tests`, `static-analysis`, `apk`, `instrumented-mobile`, `instrumented-tv` y `p1-performance`. `p1-android` falla por el artefacto nativo ausente `native/ffmpeg/install/arm64-v8a/lib/libavcodec.a` en ese job `workflow_dispatch`, incidencia preexistente no atribuible a este cambio. El primer intento (`48911108365`) falló porque el test usaba `com.sun.net.httpserver`, no disponible en el classpath Android; se sustituyó por una `HttpURLConnection` falsa inyectada.
- Tests nuevos: `DescargaListaHttpTest` (un resultado final termina en un intento; redirección válida seguida una vez), `RedireccionesHttpTest` (relative/absoluto, credenciales en autoridad, esquema inválido, origen malformado), `CompatibilidadProveedoresTest` (URL Xtream con `type`/`output` y codificación, parser M3U con `#EXTINF`, HTML de error sin entradas).

## 6. Correcciones implementadas

1. `RedireccionesHttp.kt`: política única de redirecciones compartida por sonda e importador.
2. `DescargaListaHttp.kt`: `instanceFollowRedirects = false`, bucle acotado y validación de cada `Location`; el bucle termina en el primer resultado final (corregido tras revisión).
3. `SondaConexion.kt`: usa la constante compartida; misma política.
4. Tests de regresión anteriores.

## 7. Estado y criterios F17 afectados

- Criterios 6, 7, 9 y 10: compatibilidad de formato demostrada con Xtream y M3U sintético; integración real verificada con el proveedor `14-10-12`.
- Criterio 8: aún requiere asociación confirmada en física con proveedor real que entregue XMLTV coincidente; queda PARTIAL.
- H-01: cubierto por CI/JVM, sin ejecución física de la pasada.
- D-04: sigue pendiente y bloquea la persistencia cuando hay catálogo grande.

F-17 permanece **PARCIAL**. No se declaró que todos los proveedores funcionan ni que todos son incompatibles: la disponibilidad observada es concreta por archivo y proveedor.

# F-17 — Revalidación física post-corrección (2026-12-10/11)

**Estado final: F-17 PARCIAL.** Se ejecutaron físicamente los criterios 6–10 con la APK beta.6, se verificó D-03 y el aislamiento M-01 por UI, y se conservaron los datos previos. Quedan bloqueos reales: **H-01 no tiene disparador en la app de producción**, las asociaciones canal↔programa no se publican automáticamente y **no hay proveedor real autorizado**.

> **Actualización 2026-12-13 (beta.8):** el contenido de este informe es el registro histórico de la campaña beta.6. Los bloqueos que describía para el criterio 8 y la fuente real quedaron resueltos en la fase de cierre, documentada en `INFORME-CIERRE-F17.md`: se integró el proveedor real `Real 19-10 capaA-PASS` (2 539 canales, `conexion_correcta`), D-04 se validó físicamente con 0 alertas `SQLiteConnectionPool` en 187 s durante esa importación, y el criterio 8 se validó con un fixture controlado local (`F17 C8 Assoc`): dos propuestas por `tvg-id` exacto confirmadas en UI con programas `C8 Ahora/Siguiente Uno/Dos`, persistentes tras arranque en frío. **H-01 sigue BLOCKED** por falta de disparador en la APK de producción sin destruir datos.

## 1. Estado y build

- Repositorio en `main`, SHA compilado `f29dcd897cf87247c9dbb99ad6ba4063b6a543f7`; tras fusionar el PR #63 del workflow, `main` quedó en `fb28836cef931a90a92dd2477d12c43ca74055a1`.
- `docs/evidence/validaciones-fisicas.md` conserva su cambio preexistente; no se incluyó en commits ni PR.
- Build en GitHub Actions: workflow `.github/workflows/f17-release-validation.yml` (PR #63 MERGED), script `tools/ota/verificar-apk-release.sh`, run válido https://github.com/guigerdts/CoperNicoTV/actions/runs/48691206975.
- Secretos comprobados por nombre sin leer valores; ninguno falta. Certificado oficial `vars.OTA_CERT_SHA256` = `5b4c21599c5724be6b56c0777990b25231ebe70ff1dff6e2932fb1dc3621f0f7`.
- APK: `com.copernicotv.app`, versionCode `6`, versionName `1.0.0-beta.6`, minSdk 26, targetSdk 35, ABI `arm64-v8a`/`armeabi-v7a`/`x86_64`, firma v2 con 1 firmante y huella oficial. SHA-256 `1292830b43cf8e2a7beff9c80284546ab24849c337187d426b04aabc44c9ff3d` (14 623 180 bytes). Artifact `f17-beta6-f29dcd8…-r48691206975`, descargado y reverificado localmente.

## 2. Baseline antes de instalar

Dispositivo SM-A356E, Android 16, ADB `192.168.1.4:36319`, beta.5/versionCode 5, certificado oficial. Registro: `pre-instalacion/01-catalogo` a `14-guias` (PNG + XML).

| Elemento | Antes |
|---|---|
| Fuentes | 3: `Fixture canario E1`, `prueba-c2`, `zonacero` |
| Listas | 3: `zonacero`, `prueba-c2`, `Fixture canario E1` |
| Guías | 3: `fixture-local`, `fixture-canario`, `zonacero` |
| Conexiones | 0 |

## 3. Instalación preservando datos

```
adb install -r campana-fisica-2026-12-10/f17-revalidacion/apk/copernicotv-1.0.0-beta.6.apk
→ Success
```

Sin `uninstall`, `pm clear`, borrado de BD ni cambio de certificado. Tras la instalación: versionCode 6, versionName beta.6; el APK extraído del dispositivo conserva la huella oficial (`post-instalacion-instalada.apk`). Force-stop + arranque en frío: `post-instalacion/01-cold` y `02-fuentes`/`04-guias`; las tres fuentes, tres listas y tres guías baseline permanecen.

El dispositivo pasó a horizontal durante la edición de formularios; los dumps y taps se tomaron con los `bounds` vigentes en cada momento (`ui.py`, `form.py`).

## 4. Servidor sintético

Stub copiado y ampliado con `/xmltv.php` en `servidor/stub_f17.py`, puerto 8898. Verificado con Python: `/salud`, `/lista.m3u`, `/guia.xml`, `/xmltv.php`, `/get.php` → 200. Los logs se conservan en `servidor/servidor.log` (sin credenciales en claro en la evidencia).

## 5. Matriz de criterios físicos

| Criterio | Resultado | Evidencia |
|---|---|---|
| **6 — Importación de catálogo M3U** | **PASS** | `criterios/13-creada`, `15-actualizar-lista`, `16-fuentes-post-lista` (`F17B M3U Sintetica`: `Actualización: última correcta`; catálogo: `0 nuevas, 3 actualizadas, 0 ausentes`). Sin `ubicacion_invalida`. |
| **6 — Importación de catálogo Xtream (`get.php`)** | **PASS** | `criterios/102-creada-xt`, `104-xt-lista`, `109-fuentes-final`; el stub registró `GET /get.php?username=sintetico… 200`; fuente `última correcta`, catálogo `3 actualizadas`. |
| **6b — AAD histórico de `Lista`** | **PASS** | Lista manual creada desde URL (`F17B Lista Manual`) y actualizada: `criterios/83-manual-creada` (`Importación completada: 3 canales`), `86-manual-update` (`0 nuevas, 3 actualizadas`). Sin `ubicacion_invalida`. |
| **7 — Registro e importación de guía M3U (`guia.xml`)** | **PASS** | `criterios/24-guia-actualizada` (`Guía actualizada: …`, `Guía: exitosa`), `41-admin-guias` (`Guía F17B M3U Sintetica`, `Origen: m3u`). Sin `sin_url`. |
| **7 — Guía Xtream (`xmltv.php`)** | **PASS** | `criterios/106-xt-guia` (`Guía: exitosa`), `servidor/servidor.log` con `GET /xmltv.php?username=sintetico… 200`, `persistencia/11-admin-guias` (`Guía F17B Xtream Sintetica`, `Origen: xtream`, `Estado: exitosa`). |
| **8 — Canales y programas** | **PARTIAL** | Canales: 3 M3U + 3 Xtream + 3 de lista manual (`16-fuentes`, `01-cold`). Programas: XMLTV sintético descargado con dos bloques por canal (`guia_xmltv()`), guías en estado `exitosa`. Pero la pestaña «Guía» muestra «Ningún Canal tiene guía publicada»: no hay asociación canal↔guía automática (pertenece al flujo F-18). No se declara PASS completo. |
| **9 — Actualización de lista (WorkManager)** | **PASS** | `Resultado: conexiones_actualizacion_en_cola` y fuentes `última correcta` para M3U, Xtream y lista manual (`15-actualizar-lista`, `104-xt-lista`, `86-manual-update`). |
| **10 — Actualización de guía** | **PASS** | `Guía: exitosa` y timestamp actualizado en M3U y Xtream (`24-guia-actualizada`, `106-xt-guia`). Sin `sin_url`. |
| **D-03 — Editar M3U con guía vacía** | **PASS con observación** | `criterios/37-editada-vacia`: `Resultado: conexiones_guardada`; `41-admin-guias`: `Guía F17B M3U Sintetica` sigue presente con URL redactada y `Origen: m3u`. No se eliminó. Observación: su `Estado` pasó de `exitosa` a `sin_actualizar`. |
| **D-03 — Cambiar URL de guía** | **PASS** | `form.py` fijó `guia.xml?revalidada=1`; `50-guia-update` → `Guía: exitosa`; el stub registró esa query. |
| **D-03 — Quitar guía EPG explícitamente** | **PASS** | `52-quitar-on2` (switch `checked=true`), `58-quitada-confirm` (`conexiones_guardada`), `62-admin-guias`: desaparece solo `Guía F17B M3U Sintetica`; `fixture-local`, `fixture-canario` y `zonacero` siguen `exitosa`. |
| **H-01 — Reconstrucción HMAC en dispositivo** | **BLOCKED** | No existe UI, broadcast ni actividad que invoque `ReconstructorIndiceHmac.reconstruir()` en la APK de producción (solo se construye en tests JVM). No se puede ejecutar físicamente sin instrumentation; queda cubierta por `:core:test`/`:app:testDebugUnitTest` en CI. |
| **M-01 — Aislamiento entre guías** | **PASS (parcial cobertura)** | Edición: `fixture-local` → `fixture-local-M01` (`71-resultado-edit`) sin tocar `fixture-canario`/`zonacero`; revertido en `75-revertido`. Borrado: `62-admin-guias` conserva las otras tres tras quitar la guía M3U. Reconstrucción: ver H-01 (BLOCKED). |
| **Persistencia tras force-stop y arranque en frío** | **PASS** | `persistencia/01-cold`, `05-conexiones`, `09-cat`, `11-admin-guias`: 2 conexiones, 6 fuentes, 4 guías, listas y catálogo persistentes. |
| **Integridad de datos previos** | **PASS** | `Fixture canario E1`, `prueba-c2`, `zonacero`, `fixture-local`, `fixture-canario`, `zonacero`, `Acceso rápido`, favoritos/ocultos/config (`Tema: oscuro`) intactos. Sin lectura de BD por `run-as` bloqueado; evidencia por UI/dumps. |
| **Proveedor real autorizado** | **BLOCKED** | El único archivo señalado (`14-10_zonacero_lat.txt`) contiene credenciales/listas de terceros, prohibidas por F-17. No se abrió ni usó. |

## 6. Incidencias y observaciones reproducibles

- **O-F17B-01 (baja)**: editar M3U con el campo de guía vacío conserva la URL, pero el estado de la `FuenteGuia` administrada pasa de `exitosa` a `sin_actualizar` (`37-editada-vacia` vs `24-guia-actualizada`). No hay pérdida de URL ni borrado; requiere `Actualizar guía` para volver a `exitosa`.
- **O-F17B-02 (baja)**: tras el arranque en frío, la tarjeta de conexión muestra `Lista actualizada: nunca` aunque la correspondiente `Fuente` muestra `Actualización: última correcta` (`persistencia/05-conexiones` vs `03-fuentes-scroll`). Es discrepancia de visualización, no de datos.
- **Sin regresiones** en fuentes, listas o guías baseline; no se encontraron `ubicacion_invalida`, `sin_url`, `conexion_no_autorizado` ni errores de firma en los flujos ejecutados.

## 7. Archivos de proveedores localizados en esta intervención

Ruta real (Termux): `/data/data/com.termux/files/home/storage/downloads` (equivalente a `/sdcard/Download`). No se asumió `/storage/download`, que no existe en este entorno.

| Archivo | Contenido sanitizado |
|---|---|
| `15-10_avefenixtv_com.txt` | 7 bloques de proveedor, protocolo HTTP, panel desconocido; sin credenciales impresas |
| `17-10_myultratv_com.txt` | 6 bloques de proveedor, protocolo HTTP, panel desconocido; sin credenciales impresas |
| `19-10.txt` | 6 459 líneas-no vacías con URLs que contienen credenciales en query; se trata como lista de M3U, no como bloques de cuenta |
| `14-10_zonacero_lat.txt` | 68 bloques, conservado como fuente de pruebas anterior |

Los tres archivos nuevos se leyeron sin modificarlos. El inventario usa índices de bloque y metadatos sanitizados; ningún usuario, contraseña ni URL con credenciales se copió a la evidencia.

**Bloqueo de entorno para la revalidación con estos archivos**: el host quedó en red móvil (`rmnet0`, `100.66.152.164/24`), sin interfaces `192.168.1.x`. `adb connect 192.168.1.4:36319` agotó el tiempo de espera, y `127.0.0.1:36319`/`:5555` devolvieron `Connection refused`. Por tanto no se pudo instalar la beta.7 ni ejecutar pruebas físicas adicionales con los proveedores nuevos; el estado físico vigente sigue siendo el de beta.6 documentado en las secciones anteriores.

## 8. Validación con proveedores reales del archivo local

Se leyó el archivo local `14-10_zonacero_lat.txt` (2041 líneas, 68 bloques, todos marcados «Activo» por el escáner). No se modificó. Para no exponer secretos, el informe identifica cada proveedor solo por su **índice de bloque** y tipo de panel; ni URLs, usuarios ni contraseñas se copiaron a evidencia, logs, commits ni mensajes. El script `proveedores_reales.py` mantuvo los valores en variables de proceso; los dumps intermedios fueron a `/tmp` y las capturas guardadas son posteriores al guardado, cuando la app redacta las URLs.

| Índice | Tipo | Sonda | Catálogo | Guía | Resultado |
|---|---|---|---|---|---|
| 01 | Xtream UI | `conexion_correcta` | `última correcta` | `exitosa` | **PASS completo** |
| 05 | Panel desconocido, compatible Xtream | `conexion_correcta` | `última correcta` | `exitosa` | **PASS completo** |
| 10 | Panel desconocido, compatible Xtream | `conexion_correcta` | `sin_canales` | `sin_actualizar` | **PARTIAL** (autenticación OK, catálogo vacío) |
| 12 | Panel desconocido, compatible Xtream | `conexion_correcta` | `última correcta` | `exitosa` | **PASS completo** |
| 00 | XUI.one (M3U) | `conexion_error_servidor` | — | — | **FAIL** (HTTP 5xx del proveedor) |
| 08 | XUI.one (M3U) | `conexion_error_servidor` | — | — | **FAIL** (HTTP 5xx del proveedor) |
| 06 | Xtream UI | `conexion_no_autorizado` | — | — | **FAIL** (credenciales rechazadas) |

Evidencia: `proveedores-reales/proveedor-XX-guardada(.xml/.png)`, `-sonda(.xml/.png)`, `-lista`, `-guia`, `-fuentes` y capturas de estado. Los nombres de conexión en la UI muestran `Real F17 proveedor <índice>` (el proveedor 01 quedó con `%` literales por un escape incorrecto corregido después; se documenta como incidencia cosmética). La app autenticó, descargó catálogos y guías reales sin `ubicacion_invalida` ni `sin_url`.

Control de sanitización: se compararon los 57 archivos de `proveedores-reales/` contra los usuarios, contraseñas y URLs del archivo original. No aparece ninguna credencial ni URL con credenciales: las cuatro coincidencias textuales son falsos positivos (cifras dentro de `bounds` y la palabra genérica que forma `prueba-c2`). El archivo original no se modificó; los dumps con valores en claro quedaron solo en `/tmp` y se eliminaron.

## 9. Estado real de F-17

F-17 **no se declara completa**. La validación con proveedor real autorizado del archivo quedó cubierta por Xtream (índices 01, 05 y 12 con PASS completo); los dos intentos M3U fallaron por HTTP 5xx del proveedor y se documentan como FAIL del proveedor, no de la app. Para cerrar F-17 faltan únicamente: (a) ejecución física de H-01 con un mecanismo autorizado de reconstrucción; y (b) asociación/visualización de programas «Ahora/Siguiente» para el criterio 8. Todo lo demás está verificado con evidencia en esta carpeta.

## 10. Cierre técnico: disparador H-01 y selector de guías

- Rama `fix/f17-cierre`, commits `0e4a3ab` (disparador de reconstrucción en `CoperNicoApplication` + selector horizontal en `GuiaScreen` + tests) y `7b930f7` (visibilidad `internal` del reconstructor inyectado). Dos commits de 106 y 1 líneas, dentro del límite de 400.
- **H-01 — causa raíz**: `GuardiaArranqueIndiceHmac` detectaba la pérdida de clave y dejaba el índice en `recuperacion_pendiente`, pero ningún productor invocaba `iniciarReconstruccion` ni `ReconstructorIndiceHmac.reconstruir`. Corrección: en `onCreate`, tras la guardia, si hay pérdida se calcula la generación activa, se inicia la reconstrucción hacia `activa + 1` y se ejecuta la pasada; si ya estaba en marcha, se reanuda. Idempotente, en `Dispatchers.IO`, con `AadsDatos` y `descifrarSobreConAads` ya integrados; sin convertir fallos en URLs vacías.
- **Criterio 8 — causa raíz**: el selector de fuentes de guía era un `Row` sin scroll; con cuatro o más guías la cuarta quedaba fuera del ancho y sus asociaciones `PROPUESTA` no podían resolverse, por lo que la lista de canales con guía permanecía vacía. Corrección: `horizontalScroll(rememberScrollState())` en `SelectorFuentes`, con test instrumentado que siembra cuatro guías y verifica que la cuarta es alcanzable.
- Pruebas locales: `:core:test`, `:core:ktlintCheck`, `:core:detekt`, `:app:ktlintCheck`, `:app:detekt` GREEN. `gga run` PASÓ, tras corregir un error de compilación detectado por CI (`internal` en el campo inyectado).
- CI: workflow `f17-release-validation.yml` actualizado con entradas `version_code`/`version_name`; run https://github.com/guigerdts/CoperNicoTV/actions/runs/48714497103 verde. APK beta.7, versionCode 7, SHA-256 `84413fcf282815cb2ae7ccb8fdf97bc315e69d98ebae2973d8df1250b7a4e23d`, certificado oficial verificado, artifact descargado en `apk-beta7/`.
- CI completa del branch: https://github.com/guigerdts/CoperNicoTV/actions/runs/48715791087. `jvm-tests`, `static-analysis`, `apk`, `instrumented-mobile` e `instrumented-tv` en verde; `p1-android` falló por un artefacto nativo ausente en ese job (`native/ffmpeg/install/arm64-v8a/lib/libavcodec.a`), problema preexistente del job `workflow_dispatch`, no de los cambios de esta rama y no incluido en los checks obligatorios de PR.

**Verificación física de beta.7**: se recuperó ADB (`localhost:34563`) y se instaló `copernicotv-1.0.0-beta.7.apk` sobre beta.6 con `adb install -r` → Success, sin borrar datos ni cambiar firma. Tras force-stop y arranque en frío: versionCode 7, versionName beta.7, certificado oficial; 3 fuentes F17B y 3 guías baseline + `Guía F17B Xtream Sintetica` intactas (`beta7/post/39-fuentes`, `26-admin`). El selector de fuentes ya permite alcanzar la cuarta guía (`beta7/post/03-guias-scroll`).

**Bloqueo físico para H-01 y criterio 8**: durante la creación de una guía de prueba apareció de nuevo **D-04**: `SQLiteConnectionPool` bloqueado 280–292 s por `UPDATE Canal`, con la UI en «Cargando guías…» (`beta7/post/d04-recurrencia.log`). Tras esperar a que el pool se liberara y reiniciar la app, la guía creada había quedado revertida; un segundo intento interactivo tampoco pudo completarse porque el formulario redirigió al selector de conexión. No se modificó D-04 ni se inventaron asociaciones. Por tanto:
- H-01: corrección desplegada en beta.7 y cubierta por JVM/instrumentación/CI, pero **sin ejecución física** de la pasada de reconstrucción (no hay forma de provocar la pérdida de clave sin borrar datos ni desinstalar).
- Criterio 8: cuarta fuente ya accesible físicamente, pero no se logró crear una guía controlada ni confirmar una propuesta por la recurrencia de D-04; sigue **PARTIAL** en física.
- Proveedores nuevos: no probados físicamente; el inventario y la ruta real quedan registrados, sin credenciales.

**Estado de cierre**: F-17 continúa **PARCIAL**. La instalación beta.7 preservó los datos, pero quedan criterios funcionales sin evidencia física posterior a las correcciones. No se creó PR; la rama `fix/f17-cierre` tiene dos commits (106 y 1 líneas) y el único cambio tracked sin commitear sigue siendo `docs/evidence/validaciones-fisicas.md`.

## 11. Cumplimiento: proveedores reales de los cuatro archivos

Capa A ejecutada con `proveedores-archivos/probar.py`: lectura completa de los cuatro archivos, inventario anónimo y solicitudes HTTP reales con las credenciales de cada bloque, sin imprimir ni guardar valores sensibles. Capa B ejecutada con `proveedores-archivos/integrar_real.py` y `proveedores_reales.py` contra la app beta.7.

| Archivo | Bloques/entradas | Proveedores intentados | Autenticación | Catálogo | Guía | Integración |
|---|---|---|---|---|---|---|
| `15-10_avefenixtv_com.txt` | 7 | 7 | BLOCKED (`URLError` desde este host) | BLOCKED | BLOCKED | BLOCKED |
| `17-10_myultratv_com.txt` | 6 | 6 | BLOCKED (`URLError` desde este host) | BLOCKED | BLOCKED | BLOCKED |
| `19-10.txt` | 6 459 líneas, 183 hosts únicos | 183 (una URL por host) | 67 × HTTP 200; 51 × 404; 13 × 403; 10 × 512; 39 sin respuesta; otros 3 | 52 con `#EXTINF` (máx. 3 322); 15 vacíos | 0 con `<programme>` en la muestra | PARTIAL: 2 M3U integrados en app (`19-10-004`, `19-10-006`), guardados, pero sonda y fuente `http_4xx`; discrepancia con HTTP 200 directo no resuelta |
| `14-10_zonacero_lat.txt` | 68 | 68 desde el host (BLOCKED por red); 1 integrado en app en esta intervención | App: `conexion_correcta` | App: fuente `última correcta`, canales visibles en catálogo | App: `Guía: exitosa` y timestamp actualizado | **PASS** con proveedor `14-10-12` en beta.7 |

Clasificación por proveedor y evidencia sanitizada: `proveedores-archivos/<archivo>/inventario.json`, `resultados.json` y `resumen.md`. Los fallos de red de los tres primeros archivos y de 14-10 desde el host son **incidencias de red del entorno**, no defectos de CoperNicoTV. Las respuestas 403/401/404/512 son del proveedor. El `http_4xx` de la app con `19-10` requiere más datos del servidor remoto para atribuirlo; no se marcó como defecto de la app.

**D-04 (no modificado)**: vuelve a aparecer con `SQLiteConnectionPool` bloqueado 280–292 s por `UPDATE Canal` (`beta7/post/d04-recurrencia.log`). La transacción prolongada vive en `ActualizacionRepositorio.aplicar`, que envuelve toda la reconciliación en `db.withTransaction` mientras `arch_disk_io_1` espera una conexión de escritura. No se cambió el código de D-04; antes de cualquier cambio se presentaría la causa y el alcance, según la restricción vigente.

No se modificaron D-04/F-20, no se crearon tags/Releases, no se ejecutó `release-publish.yml`, no se hicieron commits de evidencia y no se alteró el informe histórico de la campaña original.

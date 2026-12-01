# Registro central de validaciones físicas

Fuente primaria del estado de validación física del MVP. Cada entrada cita su entrega y su feature doc; este registro no duplica detalle técnico, solo consolida evidencia con identificador estable. Referencia cruzada: `odd/tasks/mvp-copernicotv.md` §8 y §10.4.

Clasificación de niveles: **CI** (automatizada en GitHub Actions) · **Instrumentada** (prueba automatizada en dispositivo/emulador con aserciones) · **Emulador** (CI con emulador) · **Físico** (dispositivo real del propietario) · **Documental** (comunicada por el propietario, registrada en doc, sin log artifact) · **Pendiente**.

## Índice

| ID | Entrega | Escenario | Clasificación | Resultado | Fuente |
|---|---|---|---|---|---|
| F-01 | E7-T9 | 10 canales reales READY | Físico (documental) | READY × 10 | `odd/tasks/e7-t10-recuperacion-estabilidad.md` (S1, registro retrospectivo) |
| F-02 | E7-T9 | Caracol ID 2571 | Físico (documental) | HTTP 302→403 | mismo doc |
| F-03 | E7-T10 | Recuperación Wi-Fi / zapeo / VOD | Físico (documental) | Comunicada por propietario | mandato E7-T13 §4.2 + doc feature |
| F-04 | E7-T11 | Telecaribe 2719 (pre-E7-T12) | Físico (documental) | `video/mpeg2` MIME_NO_SOPORTADO | mandato E7-T13 §4.2 |
| F-05 | E7-T11 | Caracol 2704 | Físico (documental) | `video/avc` Exynos HARDWARE | mandato E7-T13 §4.2 |
| F-06 | E7-T12 | MPEG-2 software, matriz | Emulador (CI) | `ffmpeg:mpeg2video`, primer frame 365 ms | run `44008034924` |
| F-07 | E7-T12 | Telecaribe 2719 (post-E7-T12) | Físico (documental) | `video/avc` avc1.640029 1920x1080 HARDWARE | mandato E7-T13 §4.2 |
| F-08 | E7-T12 | Caracol 2704 (post-E7-T12) | Físico (documental) | H.264 High hardware OK | mandato E7-T13 §4.2 |
| F-09 | E7-T7 | Importación física (S33/S35/S36/S42, I-M) | Pendiente | sin evidencia recuperada | checklist E7-T7 |
| F-10 | E7-T7 ronda 9 | Importación ~147k canales | Pendiente | medición aproximada sin confirmación | `e7-t7-ronda9-metricas-room.md` |
| F-11 | E7-T6 | Duck de audio | Pendiente | atenuación no medible por API pública | matriz §L91 |
| F-12 | E4-T7 (DC-07 punto 8) | Reinicio del dispositivo / force-stop: el trabajo periódico de WorkManager sobrevive y se reanuda en el próximo arranque, sin hora exacta | Pendiente | CAM-09 ejecutada 2026-11-18 (INCONCLUSIVE: la app no arrancó tras el reinicio) y 2026-11-19 (BLOCKED: el índice HMAC aborta antes de la red por pérdida de claves Keystore). Evidencia parcial: trabajo periódico `ENQUEUED` no bloquea controles manuales y el fallo vuelve a reposo sin reiniciar. En CI queda cubierto por persistencia de plataforma y reconciliación idempotente (`ProgramadorWorkManagerTest`) | `odd/tasks/e4-t7-dc-07-implementacion-cierre.md` §D; `campana-fisica-2026-11-18/CAM-09/forensic-2026-11-18.md`; `campana-fisica-2026-11-19/CAM-09/reinstalacion-claves-keystore-2026-11-19.md` |
| F-13 | OTA T6 | Instalación limpia del primer APK release firmado + importación M3U | Parcial: instalación, arranque y consulta OTA PASS; importación no controlada y reproducción no ejecutada | ejecutada el 2026-11-23 sobre `v1.0.0-beta.3`; ver detalle | `campana-fisica-2026-11-23/F-13/` |
| F-14 | OTA T6 | Publicación de una segunda versión: detección, notificación y descarga verificada | Pendiente | requiere un release posterior al instalado | mismo doc |
| F-15 | OTA T6 | Instalación sobre la versión anterior, retorno a la app y conservación de datos | Pendiente | requiere F-13 y F-14 | mismo doc |
| F-16 | OTA T6 | Caminos de error en dispositivo: manifiesto inválido, firma incompatible, hash incorrecto, APK corrupto, descarga interrumpida y duplicada | Pendiente | requiere un canal de pruebas controlable | mismo doc |
| F-17 | beta.4 | Conexiones Xtream y M3U: alta, edición, prueba, activación, baja y conservación de favoritos/historial/asociaciones | Pendiente | requiere la APK candidata instalada | `docs/iptv-profesional.md` §3-§4 |
| F-18 | beta.4/beta.5 | EPG de punta a punta sin sembrar `FuenteGuia` por DAO: alta, actualización, asociación y Ahora/Siguiente | Parcial | falta persistencia tras reinicio completo del dispositivo | `campana-fisica-2026-11-27/post-beta4/INFORME-EPG-LOCAL.md` |
| F-19 | beta.4 | H-01/H-02/H-03 en dispositivo: historial real, `font_scale` 1.0/1.3/1.5/2.0 e indicador de scroll | Pendiente | corrección lógica con pruebas JVM; falta verificación física | `docs/iptv-profesional.md` §8 |
| F-20 | beta.4 | Catálogo grande (100 000+): importar → actualizar sin duplicar filas ni bloquear el pool de SQLite; selector de asociación acotado | Pendiente | requiere la APK candidata y la lista de la campaña | `docs/iptv-profesional.md` §8 (H-04/H-05) |

## Detalle

### F-01 — E7-T9: diez canales reales en READY
- **Fecha**: registrada en la apertura de E7-T10 (2026-11-14 aprox.). **Entorno**: dispositivo físico del propietario. **APK**: debug artifact del run `43731405595` (`b0564c3`) o posterior cercano.
- **Canales**: HBO, Cinecanal, FX (1374), Caracol (2794/2795), Dragon Ball, SupermusicaTV, MTV, Cinemax, Telecaribe, ESPN — todos READY.
- **Diagnóstico**: falló Caracol ID 2571: HTTP 302 inicial → HTTP 403 final, `text/html`, 72 bytes.
- **Limitaciones**: registrada retrospectivamente en el doc de E7-T10 (el doc de E7-T9 la clasificaba como FIS pendiente); sin captura de panel en el repo.
- **Nivel de confianza**: alta para compatibilidad general (10/10 canales representativos), media para diagnóstico de un canal específico.

### F-02 — E7-T9: Caracol 2571, 302→403
- Mismo escenario de F-01. **Resultado**: 302 redirige a un recurso que responde 403 con `text/html` de 72 bytes (página de error del servidor, no stream). **Causa raíz**: externa al reproductor (prohibición del servidor); motivó el diagnóstico de E7-T10 (código `VIDEO_NO_ELEGIBLE`).

### F-03 — E7-T10: recuperación y estabilidad (comunicada por el propietario)
- **Escenarios**: pérdida y recuperación de Wi-Fi; cambio de canal durante recuperación; conservación de posición en VOD; mensajes de recuperación superpuestos al vídeo.
- **Resultado observado**: recuperación tras pérdida de red operativa; la evidencia exacta de cada escenario fue comunicada en conversación y no quedó registrada en el repo con log/panel; se registra como evidencia documental.
- **Prueba sin confirmar**: HTTP 403 con el canal anterior ya no disponible en la lista — no repetible.
- **Limitaciones**: sin registro de panel por escenario; no reproducible tal cual (lista cambió).
- **Pendiente asociado**: protocolo de `e7-t10:118` (Telecaribe 2719 >10 s + panel) sigue abierto para la campaña física consolidada.

### F-04 — E7-T11: Telecaribe 2719 antes del decoder software
- **Entorno**: dispositivo físico (Exynos). **Resultado**: pista de vídeo `video/mpeg2` con motivo `MIME_NO_SOPORTADO` (pista no soportada); audio funcional; sin decoder de vídeo disponible. **Fuente**: mandato E7-T13 §4.2; consistente con la limitación previa de Media3 sin MPEG-2.
- **Nota**: el mismo canal entrega hoy H.264 (F-07): el contenido del stream cambió entre sesiones.

### F-05 — E7-T11: Caracol 2704 con decodificación hardware
- **Resultado**: `video/avc`, perfil `avc1.640028`, 1280x720, decoder `c2.exynos.h264.decoder`, imagen y audio correctos, primer frame registrado. **Inventario**: decoder H.264 hardware Exynos presente.

### F-06 — E7-T12: MPEG-2 por software en CI (emulador)
- **Clasificación**: CI (instrumentada en emulador). **Run**: `44008034924` (commit `2639577`), 5/5 jobs.
- **Resultado**: matriz completa PASS — `decoderVideo=ffmpeg:mpeg2video`, `msHastaPrimerFrameVideo=365`, `msInicializacionDecoderVideo=8`, `tipoDecoderVideo=SOFTWARE`, `motivoSoporteVideo=SOPORTADO`, `videoRendererActivo=true`; MPEG-4 Part 2, H.263 y regresión H.264 (nunca sale por `ffmpeg:*`) verdes.
- **Limitación**: audio del fixture con AAC (el emulador x86_64 no tiene decoder MediaCodec para MP2).

### F-07 — E7-T12: Telecaribe 2719 en dispositivo (post-E7-T12)
- **Resultado**: imagen y audio correctos; **`video/avc`**, `avc1.640029`, **1920x1080**, decoder `c2.exynos.h264.decoder`, `HARDWARE`, primer frame 00:04, inicialización 356 ms.
- **Lectura obligatoria**: la fuente entregó H.264, no MPEG-2. **La reproducción física H.264 está demostrada; el fallback FFmpeg MPEG-2 NO está demostrado físicamente** — queda pendiente de una fuente que entregue realmente `video/mpeg2`. No es un fallo de E7-T12 ni bloquea el MVP.

### F-08 — E7-T12: Caracol 2704 en dispositivo (post-E7-T12)
- **Resultado**: imagen y audio correctos con decoder hardware Exynos, H.264 High. Coincide con F-05 (hardware consistente entre sesiones).

### F-09 — E7-T7: verificación física de importación — PENDIENTE
- Checklist S33/S35/S36/S42 y captura de tráfico I-M de S47d/S47e (DC-11) sin ejecutar; sin evidencia física recuperada en repo ni conversación. Pendiente de la campaña física consolidada.

### F-10 — E7-T7 ronda 9: importación ~147k canales — PENDIENTE
- Desglose de `tiempo_guardado_ms` medido en CI (inserción 48,860 s sobre ~146.859 filas, 148 lotes); la confirmación en dispositivo con la próxima importación real de ~147.000 canales sigue abierta (`e7-t7-ronda9-metricas-room.md:27`). No declarar la optimización física resuelta.
- Actualización P0 (2026-11-20): la **actualización** de 147.000 canales ya está validada en CI (`:app:testDebugUnitTest`, run `44741157641`, ~13 min, SHA integrado `526d897`); no sustituye a F-10, que sigue siendo la comprobación **física** en el Samsung. Sin ADB/Wi-Fi y sin autorización para instalar, desinstalar ni borrar datos. Ver `odd/tasks/p0-actualizacion-oom.md` §L7/L8.

### F-11 — E7-T6: atenuación del duck — PENDIENTE
- El multiplicador de volumen del duck es interno del sink de Media3; la atenuación efectiva no es medible por API pública (`mvp:4862`). Verificación física de percepción pendiente en campaña consolidada.

### F-13 — OTA: instalación limpia release + importación — definición original (2026-11-22)
- **Procedimiento**: desinstalar la versión de pruebas (pierde datos, incluida la clave Keystore; requiere autorización expresa del propietario); instalar el APK release publicado; abrir la app; importar una Lista M3U real; confirmar catálogo y reproducción.
- **Resultado esperado**: la app arranca, la Lista importa con su informe, el canal OTA informa la versión instalada y el canal elegido en Ajustes > Actualizaciones.
- **Estado al 2026-11-22**: pendiente. Requiere un APK release firmado con el keystore de producción; las claves ya están cargadas (L20 de `odd/tasks/ota-actualizaciones.md`), falta publicar el primer release.
- **Bloqueo al 2026-11-22**: sin APK release publicado a la fecha. El ADB inalámbrico volvió a estar operativo el 2026-11-19 (`192.168.1.7:46725`), así que el bloqueo de conectividad ya no aplica. El bloqueo real es de firma: la instalación actual es un APK debug de CI con keystore efímero, y el 2026-11-19 un `adb uninstall` exigido por `INSTALL_FAILED_UPDATE_INCOMPATIBLE` destruyó las claves de Android Keystore, dejando las URL del catálogo restaurado ilegibles (`url_ilegible`) y el índice HMAC inoperativo. Instalar el release firmado exige una instalación limpia única, que es una decisión del propietario. Detalle en `campana-fisica-2026-11-19/CAM-09/reinstalacion-claves-keystore-2026-11-19.md`.

#### F-13 — Ejecución 2026-11-23 sobre `v1.0.0-beta.3` — PARCIAL
- **Entorno**: SM-A356E (Galaxy A35), Android 16 / API 36, build `A356EXXSBDZH1`, parche 2026-08-05, `arm64-v8a`, ADB inalámbrico `192.168.1.6:44785`. Paquete `com.copernicotv.app` **no** instalado antes de la prueba: no hubo desinstalación ni pérdida de datos.
- **APK**: release `v1.0.0-beta.3` (marcado *pre-release*, tag anotado `8c33276` → commit `fd1aebb`), `sha256 675b97d1…c3c2`, 14 400 288 B, `versionCode 3`, `minSdk 26`, `targetSdk 35`, certificado SHA-256 `5b4c21…f0f7`.
- **Instalación (PASS)**: `adb install -r` → `Success`. El `base.apk` extraído del dispositivo (`adb pull`) es idéntico byte a byte al publicado y presenta el mismo certificado: la instalación no fue reenvasada ni reemplazada.
- **Arranque (PASS)**: `am start -W` → `Status: ok`, `LaunchState: COLD`, 868 ms; `MainActivity` en estado *resumed*; 0 líneas del paquete en `logcat -b crash`.
- **Navegación (PASS)**: Catálogo → fila de accesos → Ajustes → Actualizaciones → Volver. La fila es desplazable; con la escala de fuente actual el botón `Ajustes` queda recortado en el borde y exige desplazar la fila antes de tocarlo (hallazgo de usabilidad, no bloqueante).
- **Ajustes > Actualizaciones (PASS)**: muestra `Versión instalada: 1.0.0-beta.3`, selector de canal Estable/Beta, `Última comprobación` y `Buscar actualizaciones`.
- **Comprobación OTA en dispositivo (PASS de consulta y decisión)**: canal Estable 05:56 y canal Beta 05:58 y 05:59 → `No hay una versión más nueva disponible.`, con la marca de tiempo avanzando al cruzar el minuto; sin errores en logcat. Es el resultado correcto: `versionCode` instalado 3 == publicado 3.
- **Firma del manifiesto publicado (PASS de la evidencia publicada)**: verificado offline con OpenSSL usando la clave EC P-256 extraída del APK **instalado**: `update.json.sig` → `Verified OK`, clave == certificado del APK, y `downloadUrl` responde HTTP 200 con los 14 400 288 B declarados.
- **No verificado en dispositivo**: (a) aceptación positiva de la firma por el verificador de la app — exigiría un release posterior o alterar bytes, ambos fuera del alcance autorizado; (b) importación controlada con una URL M3U/EPG aportada por el propietario (no se dispone de fuente para una prueba reproducible; la Lista `zonacero` observada en el catálogo la importó el propietario); (c) reproducción de un canal — no ejecutada porque escribiría en Historial, dato protegido por las restricciones de la campaña.
- **Incidencias**: el proceso fue terminado en segundo plano dos veces por presión de memoria (`am_proc_died` con `oom_adj 900`, `am_nandswap`), sin crash; al reabrir arrancó normalmente. `pm list packages` lanza `SecurityException` por el usuario 150 (Secure Folder): la fuente fiable es `dumpsys package`. `uiautomator dump` falla de forma intermitente con `could not get idle state` por animaciones de Compose.
- **Hallazgo de diseño (relevante para F-16)**: en `FuenteManifiestosGitHub.verificarTodas`, un fallo al descargar `update.json`/`update.json.sig` (`SinDescarga`) no se propagaba como error; si ninguna publicación verificaba, el resultado colapsaba en `SinPublicaciones` y la UI informaba `No hay una versión más nueva disponible.` (`FuenteManifiestosGitHub.kt:87,94` → `ComprobadorActualizaciones.kt:57` → `CoordinadorOta.kt:138`). Un corte de red en la descarga del manifiesto se presentaba como "al día" en vez de como fallo. Corregido después de esta campaña en la rama `chore/t6-ota-validacion` y validado en CI (ver «OTA T6 — validación CI de la corrección de clasificación»); la comprobación en dispositivo corresponde a F-16.
- **Evidencia**: `campana-fisica-2026-11-23/F-13/` (`pantalla-01`…`pantalla-11`, `netstats-antes/despues/diff`, logs de `pqa`).

### F-14 — OTA: segunda versión detectada, notificada y descargada — PENDIENTE
- **Procedimiento**: instalar la versión N; publicar la versión N+1 con `versionCode` mayor; esperar la comprobación periódica o usar "Buscar" en Ajustes; observar notificación de disponibilidad; descargar.
- **Resultado esperado**: notificación `actualizaciones_app` con la versión nueva; descarga con progreso; verificación de tamaño, SHA-256, `versionCode` y certificado antes de ofrecer instalar; sin re-descarga si se vuelve a comprobar.
- **Estado**: pendiente. Requiere F-13 y un segundo release.

### F-15 — OTA: instalación sobre la anterior y conservación de datos — PENDIENTE
- **Procedimiento**: desde F-14, aceptar el diálogo del sistema; volver a la app; revisar Listas, URL de cada Lista, favoritos, ocultaciones, historial, ajustes de reproducción y canal OTA.
- **Resultado esperado**: la app queda en la versión N+1 sin diálogo de desinstalación; todos los datos anteriores siguen presentes y las URL se descifran correctamente; la comprobación posterior informa "al día".
- **Estado**: pendiente. Requiere F-14. **Es el criterio que decide si el OTA está terminado**: compilar no lo demuestra.

### F-16 — OTA: caminos de error en dispositivo — PENDIENTE
- **Procedimiento**: con un canal de pruebas controlable, provocar en orden: manifiesto con un campo faltante, firma modificada, hash de APK alterado, APK truncado, y corte de red a mitad de descarga seguido de reanudación.
- **Resultado esperado**: cada caso se rechaza con el motivo tipado, no se ofrece instalar, no se corrompe el estado guardado y la descarga interrumpida se reanuda en vez de repetirse desde cero. Una comprobación duplicada no descarga dos veces.
- **Estado**: pendiente. Requiere un release de pruebas que se pueda alterar sin afectar el canal real.

### F-17 — Conexiones Xtream y M3U — PENDIENTE
- **Procedimiento**: instalar la APK candidata a `beta.4`; desde `Fuentes → Conexiones` crear una conexión Xtream (servidor, puerto, protocolo, usuario, contraseña y formato de salida) y una M3U con URL de guía opcional. Probar, activar, editar sin reescribir la contraseña, actualizar lista y guía, y eliminar con confirmación.
- **Resultado esperado**: la prueba informa el estado real; editar conserva favoritos, historial, ocultos y asociaciones; no se muestran credenciales completas; eliminar borra los secretos y no altera la lista activa si había otra.
- **Estado**: pendiente. La lógica está cubierta por `ConexionRepositorioTest` (9 casos) y `SondaConexion`; no hay evidencia en dispositivo.

### F-18 — EPG administrada de punta a punta — PARCIAL (asociación corregida en beta.5; falta reinicio completo)
- **Procedimiento**: en un dispositivo sin sembrar datos por DAO, dar de alta una `FuenteGuia` con URL propia y otra asociada a una conexión; ejecutar «Actualizar ahora»; asociar un canal por id y por nombre; abrir la guía y comprobar actual/siguiente, progreso, categoría y episodio; forzar un error (URL caída) y comprobar causa, reintento y que la última guía válida sigue publicada.
- **Resultado esperado**: el alta es alcanzable desde la UI y persiste; la actualización manual y automática informa resultado y tiempos; un fallo no destruye la guía anterior; la asociación ambigua exige decisión manual.
- **Estado**: parcial en `beta.4` sobre SM-A356E (Android 16), con fixtures XMLTV sintéticos propios servidos en `127.0.0.1:8899`; no valida ningún proveedor externo. PASS observados por flujo real de UI: alta manual de guía, publicación XML válido, gzip (detección por bytes mágicos), XML inválido (`eof_abrupto`), XML vacío (`importacion_fallida`), HTTP 404 (`http_4xx`), HTTP 500 (`http_5xx`), recuperación a `exitosa` y persistencia de guías/estados/lista tras `force-stop` y reinicio en frío (431 ms, 0 excepciones).
- **Defecto corregido en `beta.5`**: `GuiaViewModel` y `GuiaRepositorio.asociacionesParaResolver` excluían el estado `propuesta`, así que la asociación automática por `tvg-id` era invisible y no había camino de UI para confirmarla. Con el APK `1.0.0-beta.5` (`versionCode 5`, misma firma release) instalado con `adb install -r` sobre los datos de `beta.4`, la pantalla Guía lista las propuestas y permite Confirmar, Editar y Revocar. PASS observados en el Galaxy A35: propuesta visible, refresh `exitosa`, confirmación desde la UI con `Ahora`/`Siguiente` y 2 programas en la ventana, y persistencia de la asociación confirmada y de la propuesta restante tras `force-stop` con relanzamiento.
- **Pendiente**: persistencia tras reinicio completo del dispositivo (no ejecutado: el agente corre en el propio teléfono, así que `adb reboot` interrumpiría la sesión). No se declara validado ese punto ni el conjunto completo de F-18.
- **Evidencia**: `campana-fisica-2026-11-27/post-beta4/INFORME-EPG-LOCAL.md`, capturas `res-13` a `res-35` y `logcat-reinicio-epg.txt` (bloqueo en `beta.4`); `odd/tasks/epg-asociacion-ui.md` §L4 con la campaña `beta.5` (identidad del APK, SHA-256, conservación de datos y capturas).

### F-19 — H-01/H-02/H-03 en dispositivo — PENDIENTE
- **Procedimiento**: reproducir un canal, volver al catálogo y comprobar que aparece en «Acceso rápido» una sola vez; repetir sin cerrar sesión para descartar duplicados. Fijar `font_scale` en 1.0, 1.3, 1.5 y 2.0 y revisar selector de lista, filtros, `Mostrar ocultos` y `Ajustes`; comprobar el indicador de contenido desplazable y el foco por D-pad cuando aplique.
- **Resultado esperado**: el historial se registra una vez por reproducción; a ninguna escala queda un control recortado o inalcanzable sin señal; el indicador aparece solo cuando hay contenido desplazable.
- **Estado**: pendiente. Las correcciones están implementadas (`RegistroHistorial`, `FlowRow`, `IndicadorDesplazamiento`) y verificadas con pruebas JVM y revisión de composición, no en hardware.

### F-20 — Catálogo grande y selector acotado — PENDIENTE
- **Procedimiento**: importar una lista de 100 000+ canales y comparar el conteo de Canales con el importado; disparar la actualización automática y medir bloqueo del pool; abrir `Guía` y el selector de asociación, buscar y paginar; forzar el fallo de carga y comprobar un único estado con reintento.
- **Resultado esperado**: el conteo no se duplica por una actualización de la misma fuente; ninguna pantalla bloquea el pool más de 1 s; el selector no ejecuta `SELECT * FROM Canal` completo; el error y el estado vacío no se muestran a la vez.
- **Estado**: pendiente. H-04 corrige el reporte falso de éxito y la cancelación; H-05 acota y pagina el selector. La duplicación exacta observada (`totalRows=238469` para 119 532 canales) sigue sin verificación directa.

### OTA T6 — validación CI de la corrección de clasificación (2026-11-23) — PASS de CI, NO de dispositivo

- **Alcance**: demuestra que el defecto detectado en F-13 —un fallo de red, HTTP, manifiesto o firma se informaba como `No hay una versión más nueva disponible.`— está corregido y que el resto del proyecto no se rompió. No sustituye ninguna prueba física.
- **Rama**: `chore/t6-ota-validacion` → `origin`, commits `0c9f8be`, `70bee33` y `c58858f`. Sin PR, sin merge, sin tags ni releases; `main` permanece en `fd1aebb`.
- **Run final `45185080617`** (head `c58858f`), cinco jobs en verde: `jvm-tests` (28m 22s), `static-analysis`, `apk`, `instrumented-mobile` e `instrumented-tv`. En `jvm-tests`, `:core:test` y `:app:testDebugUnitTest` (incluido Robolectric) terminan en `BUILD SUCCESSFUL` con **525 pruebas PASSED y 0 FAILED**.
- **Correcciones que surgieron del primer run fallido `45179172869`** (525 ejecutadas, 2 fallos, 1 omitida):
  1. `ClienteHttpOtaTest > un servidor que no responde se informa como timeout`: `expected:<TIMEOUT> but was:<TLS>`. Era un defecto de producción: según el JDK, un handshake TLS que expira llega como `SSLException` con `SocketTimeoutException` como causa, y se clasificaba como `TLS`, lo que además marcaba la descarga como **no reintentable**. `tipoDeError` ahora recorre la cadena de causas y devuelve `TIMEOUT`; pasó a `internal` y tiene test propio. El test de servidor mudo se hizo determinista: el servidor completa el handshake y deja sin respuesta la petición HTTP, así que el timeout no depende de cómo cada JDK envuelva el handshake.
  2. `FuenteManifiestosGitHubTest > un manifiesto vacio…`: `expected:<RESPUESTA_INVALIDA> but was:<FIRMA_INVALIDA>`. La expectativa del test era incorrecta: `FirmaManifiesto.verificar` rechaza el documento de cero bytes antes de parsearlo, así que el resultado correcto es `FIRMA_INVALIDA`. El test fija ese contrato y lo documenta; la garantía que importa —que nunca se presente como «al día»— se conserva.
  Ambas correcciones se verificaron en el run final: los dos casos figuran `PASSED` y `jvm-tests` cierra con 0 fallos.
- **Intermitencia ajena al cambio**: en el primer run, `instrumented-mobile` falló en `CatalogoUiTest > el canal oculto reabre sus acciones con el botón Oculto` (timeout de 20 s), una prueba de UI sin relación con OTA. Volvió a verde en el run final, y `main` acumulaba cinco runs verdes seguidos en ese job: se registra como intermitencia, no como regresión.
- **Qué NO prueba**: CI compila y ejecuta pruebas JVM sobre Linux x86-64; no demuestra comportamiento en dispositivo. Siguen pendientes F-14 (aceptación y rechazo de firma dentro de la app), F-15 (instalación sobre `beta.3` y conservación de datos) y F-16 (caminos de error en hardware). **T6 no queda validada.**
- **Riesgo abierto para F-16**: la reintentabilidad de descargas cambia para errores TLS causados por un timeout (antes `TLS` → no reintentable; ahora `TIMEOUT` → reintentable). La clasificación está cubierta por test unitario, pero el efecto end-to-end —que una descarga interrumpida se reanude en vez de reiniciarse— debe comprobarse en F-16.
- **Evidencia**: runs `45185080617` (verde) y `45179172869` (rojo inicial) del repositorio.

## Campaña física 2026-11-18 → 2026-11-20 (evidencia recuperada)

Evidencia producida por la campaña consolidada (`odd/tasks/campana-fisica-mvp-plan.md`) que quedó en directorios de evidencia sin consolidar en este registro. No crea identificadores `F-` nuevos: se mapea a las filas existentes. Los informes primarios viven en `campana-fisica-2026-11-18/`, `campana-fisica-2026-11-19/` y `campana-fisica-2026-11-20/` (untracked, preservados).

| Fecha | Escenario | Resultado | Evidencia | Mapeo |
|---|---|---|---|---|
| 2026-11-18 06:57 | CAM-E7T1 — batería de verificación del ejecutor (solo lectura) | PASS | `campana-fisica-2026-11-18/CAM-E7T1/report-20261118-065757.md` | Precondición de campaña |
| 2026-11-18 11:20–11:33 | CAM-09 — reinicio del dispositivo (DC-07) | INCONCLUSIVE: la app no arrancó tras el reinicio, por lo que no se ejercitaron los criterios (b)–(e); logcat con 5 coincidencias de crash/ANR | `campana-fisica-2026-11-18/CAM-09/forensic-2026-11-18.md` | F-12 |
| 2026-11-18 (fases 2–4) | CAM-09 — WorkManager, reconciliación y actualización manual | Sin cierre: la actualización falla al sellar el índice HMAC | `forensic-fase2-workmanager-2026-11-18.md`, `forensic-fase3-reconciliacion-2026-11-18.md`, `forensic-fase4-actualizacion-manual-fallo-url-2026-11-18.md` | F-12 |
| 2026-11-18 | CAM-15 / CAM-16 — captura autónoma con `pqa` y corte de conectividad | Captura y logcat obtenidos; veredicto no consolidado | `CAM-15-logcat.txt`, `CAM-15-app-logcat.txt`, `CAM-16-estable.txt`, `CAM-16-estable-eventos.txt`, `CAM-16-logcat.txt` | F-03 (recuperación de red), F-12 |
| 2026-11-19 01:14–01:44 | CAM-09-D/E re-ejecutados con CAM-09-DEF-01 en `main` (`1237f62`) | BLOCKED: `indice_hmac_no_operativo`; la actualización aborta antes de la red y el catálogo no se escribe | `campana-fisica-2026-11-19/CAM-09/reinstalacion-claves-keystore-2026-11-19.md` | F-12 |
| 2026-11-20 00:17 | CAM-09 — extracción de DB y diagnóstico | `integrity_check: ok`, 147.088 canales, sesiones y eventos `RECUPERACION_RED` presentes; DB SHA-256 `8a03e6b2…` | `campana-fisica-2026-11-20/CAM-09/diag-20261120-001758.txt` | F-12 |

**Hallazgo de causa raíz (2026-11-19).** Cada runner de CI firma el APK debug con un keystore efímero distinto, así que `adb install -r` devuelve `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. El `adb uninstall` que se usó para poder instalar destruye las claves AES/HMAC de Android Keystore (`ClavesApp.kt`), que no viven en el datadir y no están en el backup. El catálogo restaurado conserva filas e `integrity_check: ok`, pero las URL cifradas y el índice HMAC quedan criptográficamente huérfanos: reproducir devuelve `url_ilegible` y actualizar devuelve `indice_hmac_no_operativo`. `ReconstructorIndiceHmac` existe pero no está cableado a ningún flujo de la app.

Este hallazgo es la justificación directa de OTA T5 (identidad de firma permanente) y la razón por la que F-13 exige una instalación limpia única.

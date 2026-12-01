# EPG: propuestas de asociación visibles y resolubles desde la UI

Objetivo: cerrar el bloqueo de F-18 haciendo que las Asociaciones `propuesta` se
muestren y se puedan confirmar, rechazar o resolver desde la pantalla Guía, sin
llamadas directas al repositorio. Rama: `fix/epg-asociacion-propuesta-ui`.
Entrega: `ask-on-risk`; runner JVM `./gradlew :app:testDebugUnitTest` (Robolectric)
y `:core:test`; instrumentadas en CI.

## Specs

- **S1 — Auditoría de estados y transiciones.** `PROPUESTA` puede pasar a
  `CONFIRMADA` (confirmar/editar) o `REVOCADA` (revocar). `SOSPECHOSA` y `AUSENTE`
  pueden pasar a `CONFIRMADA`. `CONFIRMADA` pasa a `AUSENTE` si el canal
  desaparece y a `SOSPECHOSA` si la huella contradice o hay colisión. `REVOCADA`
  es terminal. Una nueva importación no recrea una `REVOCADA`.
- **S2 — Propuestas visibles.** La pantalla Guía lista las Asociaciones
  `propuesta` en «Asociaciones por resolver», junto a `sospechosa` y `ausente`.
  La consulta `GuiaRepositorio.asociacionesParaResolver` aplica el mismo criterio.
- **S3 — Acciones reales de UI.** Cada fila ofrece Confirmar, Editar (resolver a
  otro Canal) y Revocar. Las tres acciones se ejercitan desde la interfaz; la
  prueba instrumentada no confirma llamando a `AsociacionRepositorio`.
- **S4 — Confirmación publica.** Tras confirmar, el Canal aparece en la lista de
  Canales con guía publicada, con actual y siguiente, y el repositorio devuelve
  los programas de la ventana (conteo > 0).
- **S5 — Edición resuelve.** Editar una propuesta a otro Canal publica la guía en
  el Canal nuevo y deja de listar el anterior.
- **S6 — Revocación rechaza.** Revocar una propuesta la quita de pendientes y no
  publica el Canal.
- **S7 — Sin regresiones de importación.** Una importación posterior conserva la
  Asociación `CONFIRMADA` y su `origen` (incluido `MANUAL` tras editar), y no
  recrea una `REVOCADA`.
- **S8 — Pruebas del flujo real.** Pruebas de ViewModel, repositorio e interfaz.
  La prueba de UI recorre descarga/importación real (fixture XMLTV), ve la
  propuesta, pulsa Confirmar y comprueba actual/siguiente. No se siembra la
  Asociación confirmada por DAO ni por repositorio.
- **S9 — Verificación.** Tests JVM, análisis estático, build y CI en verde. Sin
  Release, sin tags y sin PR hasta completar validaciones. Sin `pm clear`, sin
  desinstalar y sin tocar credenciales ni evidencias.

## Tasks

- T1 · S1 · inline · Auditoría de `EstabilidadAsociacion`, `HeuristicaAsociacionEpg`,
  `AsociacionRepositorio`, `GuiaRepositorio` y filtros de `GuiaViewModel`.
- T2 · S2 · inline · Incluir `PROPUESTA` en los pendientes del ViewModel y en
  `asociacionesParaResolver`, con KDoc actualizado.
- T3 · S3 · inline · Añadir test tags estables a Confirmar/Editar/Revocar.
- T4 · S2/S4/S5/S6/S7 · inline · `GuiaViewModelTest` con Room en memoria y
  `EpgRepositorio` real (confirmar, revocar, editar, reimportación).
- T5 · S2/S7 · inline · Pruebas de repositorio: propuesta en
  `asociacionesParaResolver` y reimportación que conserva confirmación manual.
- T6 · S3/S4/S8 · inline · `GuiaUiTest`: confirmar y revocar por clic real;
  eliminar la confirmación por repositorio del sembrado.
- T7 · S9 · inline · Ejecutar tests, ktlint, detekt, build, push de la rama y CI.
- T8 · S4/S8 · inline · Instalar el APK del CI con `adb install -r` y validar
  propuesta→confirmación→actual/siguiente y persistencia tras `force-stop` en el
  Galaxy A35 (evidencia en L4). Pendiente: persistencia tras reinicio completo,
  no ejecutado porque el agente corre en el propio teléfono.
- T9 · S9 · inline · Corregir los dos fallos de CI: retención EPG dependiente del
  reloj en la prueba y cancelación de la escalera de imagen medida con un contador
  global del ViewModel (evidencia en L5).
- T10 · S9 · inline · Pruebas de regresión de la versión instalada: sale de
  `BuildConfig` y la versión disponible no la sustituye (evidencia en L5).
- T11 · S9 · inline · Defecto preexistente de CI detectado en la corrida manual:
  `p1-android` compila `:app` sin los pasos de FFmpeg. Documentado en L6; no
  corregido en esta rama.

## Log

### L1 — Pedido original (2026-11-30)

Corrección del bloqueo EPG — Asociación de canales. Trabaja sobre el repositorio
CoperNicoTV y corrige el defecto documentado en
`campana-fisica-2026-11-27/post-beta4/INFORME-EPG-LOCAL.md`.

Problema confirmado:
- La heurística genera asociaciones "PROPUESTA".
- `GuiaViewModel.kt:177-182` filtra únicamente "SOSPECHOSA/AUSENTE".
- `GuiaRepositorio.canalesConGuia` solo devuelve asociaciones "CONFIRMADA".
- La UI no permite confirmar las propuestas generadas.

Objetivo: completar el flujo de asociación desde la interfaz real, sin depender
de llamadas directas al repositorio para confirmar.

Trabajo requerido: 1) auditar estados y transiciones; 2) corregir consulta y
filtros para que las propuestas se visualicen y revisen; 3) incorporar acciones
para confirmar, rechazar y resolver respetando el dominio; 4) garantizar que una
confirmada se refleje en los canales con guía; 5) verificar actual/siguiente y el
conteo de programas; 6) conservar asociaciones manuales y no sobrescribir
confirmaciones en nuevas importaciones; 7) añadir pruebas de ViewModel,
repositorio e interfaz del flujo real; 8) ejecutar tests, análisis estático,
build y CI.

Validación física: sin desinstalar, sin `pm clear`, sin borrar ni modificar datos,
sin alterar credenciales ni evidencias, conservar beta.4 hasta que el APK nuevo
esté listo, usar fixtures XMLTV locales, comprobar descarga, publicación,
propuesta, confirmación, actual/siguiente y persistencia tras reinicio.

Restricciones: sin Releases ni tags; sin PR hasta completar validaciones; no
repetir PASS documentados; no declarar validado un flujo de UI con datos
sembrados por DAO; respetar arquitectura, convenciones, skills y pruebas.

Entrega: informe con archivos modificados, causa raíz, decisiones, pruebas,
resultados y limitaciones. No declarar PASS sin comprobación.

### L2 — Auditoría (2026-11-30)

- `HeuristicaAsociacionEpg.proponer` crea `PROPUESTA` y omite `channelIdTexto` ya
  existentes, incluidos `REVOCADA`: no recrea revocadas ni duplica confirmadas.
- `EstabilidadAsociacion.aplicar` conserva `CONFIRMADA` con huella igual o
  parcial; la pasa a `SOSPECHOSA` si hay colisión, HMAC ausente, huella nula o
  contradictoria; `REVOCADA` se ignora.
- `AsociacionRepositorio.confirmar/editar/revocar` reutilizan las operaciones del
  dominio y escriben una fila; `editar` fija `origen = MANUAL`.
- El único defecto funcional es el filtro: `GuiaViewModel` excluye `PROPUESTA`;
  `GuiaRepositorio.asociacionesParaResolver` también (API sin llamadores).
- La UI ya tiene Confirmar/Editar/Revocar para las filas de pendientes, pero sin
  tags de prueba estables y sin propuestas que lleguen a la sección.

### L3 — Implementación y verificación (2026-11-30)

- `GuiaViewModel`: `ESTADOS_POR_RESOLVER = {PROPUESTA, SOSPECHOSA, AUSENTE}`; los
  pendientes usan ese conjunto y el KDoc nombra `propuesta`.
- `GuiaRepositorio.asociacionesParaResolver`: mismo conjunto de estados.
- `GuiaScreen`: tags `TAG_CONFIRMAR_ASOCIACION`, `TAG_EDITAR_ASOCIACION_FILA`,
  `TAG_REVOCAR_ASOCIACION` y sus helpers por id, aplicados a los `TextButton`.
- Pruebas nuevas: `GuiaViewModelTest` (5 casos: visible+confirmar publica
  actual/siguiente y 2 programas, revocar, editar, reimportación conserva
  `CONFIRMADA`/`MANUAL`, revocada no se recrea) y dos casos en
  `EpgRepositorioTest`. `GuiaUiTest` confirma y revoca por clic real; el sembrado
  usa `EpgRepositorio.importar` y ya no confirma por repositorio.
- Verificación local: `./gradlew ktlintCheck detekt` → BUILD SUCCESSFUL;
  `./gradlew :core:test` → BUILD SUCCESSFUL.
- Limitación local: `:app:testDebugUnitTest` y `assembleDebug` no corren en
  Termux/aarch64 (`AAPT2 ... Daemon startup failed`); la validación JVM de `:app`,
  el build y las instrumentadas se ejecutan en CI.
- Pendiente: CI en verde, APK del CI e instalación con `adb install -r`, y
  validación física de propuesta→confirmación→actual/siguiente y persistencia.

### L4 — Validación física en Galaxy A35 (2026-12-01)

Campaña ejecutada sobre la instalación existente de beta.4, sin desinstalar, sin
`pm clear` y sin borrar datos.

Identidad del APK de validación:
- CI `46549357538` («Validación APK release EPG») → `success`; artifact descargado.
- Ruta: `/tmp/opencode/apk-validacion-epg/app-release.apk` (14 622 768 bytes).
- SHA-256: `37692ae2468f19e1bdff2fd27318a0f19880ce34c478cda4249cd1ef33a78907`.
- Certificado v2: `5b4c21599c5724be6b56c0777990b25231ebe70ff1dff6e2932fb1dc3621f0f7`
  (idéntico a beta.4).
- `package = com.copernicotv.app`, `versionCode = 5`, `versionName = 1.0.0-beta.5`.

Conservación de datos tras `adb install -r` (`Success`):
- `firstInstallTime = 2026-11-23 05:43:49` sin cambios.
- `ceDataInode = 4330435` y `deDataInode = 4324232` sin cambios.
- Solo cambian `lastUpdateTime` y `versionCode` (4 → 5).
- Persisten la lista `zonacero`, el historial («Reacher S03E02») y las guías
  `fixture-local`, `fixture-canario` y `zonacero`.

Flujo EPG con fixtures locales (servidor en el puerto 8898 del host, con
`adb reverse tcp:8899 tcp:8898` para no editar la URL guardada):
- `fixture-canario` lista «Asociaciones por resolver» con **Canario Uno**
  (`canario-1`) y **Canario Dos** (`canario-2`) en `Estado: propuesta`, cada uno
  con Confirmar, Editar y Revocar.
- Actualización real de la guía: `Estado: exitosa`, última actualización
  30 nov 2026 8:35 p.m.
- Confirmar **Canario Uno** desde la UI: sale de pendientes y muestra
  `Ahora: ACTUAL-CANARIO-1`, `Progreso: 60%` (luego 62%) y
  `Siguiente: SIGUIENTE-CANARIO-1`. **Canario Dos** sigue en `propuesta`.
- Vista del canal: `ACTUAL-CANARIO-1` 7:27–9:27 p.m. «En curso» y
  `SIGUIENTE-CANARIO-1` 9:27–11:27 p.m.; 2 programas.
- Persistencia tras `am force-stop` y relanzar: la asociación confirmada y la
  `propuesta` de Canario Dos se conservan.

Capturas: `/tmp/opencode/pantalla-app1..5.png`, `pantalla-persist.png`,
`pantalla-guia.png`, `pantalla-ajustes1.png`. No se commitean.

Pendiente y no ejecutado: persistencia tras reinicio completo del dispositivo
(`adb reboot`), porque el agente corre en el mismo teléfono y el reinicio
interrumpiría la sesión. No se declara PASS de ese punto.

### L5 — Defectos de CI: causa raíz y correcciones (2026-12-01)

CI `46549357566` (head `9f523c9`): `static-analysis`, `apk` e `instrumented-tv`
en verde; `jvm-tests` e `instrumented-mobile` en rojo.

P3.1 — `AdministracionGuiaRepositorioTest > importa xmltv comprimido…`:
- No era una carrera entre lectura e inserción. `EpgRepositorio.aplicarRetencion`
  borra los programas fuera de `[ahora - 1 día, ahora + 7 días]`
  (`LimitesRetencion.VENTANA_PASADO_DIAS = 1`, `VENTANA_FUTURO_DIAS = 7`) antes de
  `publicar`. El XMLTV de la prueba está fijo en `2026-11-25T12:00Z`; al correr la
  suite el 2026-12-01 el programa quedó fuera de la ventana, el parser siguió
  informando `programas = 1` y la consulta posterior devolvió 0.
- Es una dependencia del reloj, no un defecto de producción ni un flake de
  concurrencia.
- Corrección: `repositorio(reloj: () -> Instant = Instant::now)` inyecta el reloj
  en `EpgRepositorio` y el caso usa `AHORA_XMLTV = 2026-11-25T12:30:00Z`. Sin
  sleeps ni reintentos; el resto de los casos conserva `Instant::now`.

P3.2 — `ReproductorImagenTest > elZapeoCancelaLaRecuperacionDeImagen`:
- La prueba medía `ReproductorViewModel.solicitudSuperficie`, un contador
  compartido por todas las sesiones que solo crece en
  `AccionesImagen.restaurarSuperficie()` (nivel `RESTAURAR_SUPERFICIE`). Tras el
  zapeo, la sesión nueva ejecuta su propio nivel de superficie al recrearse la
  vista y ese incremento se atribuía a la escalera cancelada. La aserción no
  distinguía la sesión A de la B.
- Corrección sin relajar la intención: `EscaleraImagen` cuenta los niveles
  ejecutados por sesión (`nivelesEjecutados`, incrementado en `ejecutarNivel`
  tras comprobar `liberada()`); la prueba captura ese contador en la sesión
  anterior tras `liberar()` y exige que no crezca. Se elimina la medición del
  contador global.

P1 — versión instalada en Ajustes:
- Falso positivo: `AjustesUiState.versionInstalada` se inicializa desde
  `VersionInstalada` (Hilt) → `PerfilApp.versionInstalada()` →
  `BuildConfig.VERSION_NAME`/`VERSION_CODE`. No hay versión persistida en
  DataStore ni en `PreferenciasOta` (solo `canal` y `ultimaComprobacionMs`).
- El «beta.3» visto provenía de un dump viejo (`/sdcard/ui3.xml`, 2026-11-23
  12:11) que `uiautomator dump` no reemplazó al fallar; el dex del APK instalado
  contiene una sola aparición de `1.0.0-beta.5` y ninguna de `beta.3`.
- Sin cambios en OTA ni en la firma. Pruebas de regresión añadidas:
  `PerfilAppTest` (la versión instalada coincide con `BuildConfig`) y
  `AjustesViewModelTest > la version instalada mostrada no se sustituye por la
  disponible`.

### L6 — CI repetida y defecto preexistente de `p1-android` (2026-12-01)

Corrida por `push` (`46561756516`, HEAD `95fb5c9`): **todo en verde**.
- `jvm-tests` 29m03s, `instrumented-mobile` 14m10s, `instrumented-tv` 6m11s,
  `static-analysis` 1m21s, `apk` 3m06s. `p1-android` y `p1-performance` omitidos
  por diseño (`if: github.event_name == 'workflow_dispatch'`).
- Pasan los dos casos que estaban en rojo: `AdministracionGuiaRepositorioTest`
  (retención con reloj fijo) y `ReproductorImagenTest` (cancelación medida por
  sesión). Compilan y pasan también las pruebas nuevas de versión instalada.

Corrida manual por `workflow_dispatch` (`46565705953`, mismo SHA `95fb5c9`):
los cinco jobs de la puerta de integración volvieron a pasar (`jvm-tests`,
`instrumented-mobile`, `instrumented-tv`, `static-analysis`, `apk`) y
`p1-performance` también. Falló `p1-android`.

`p1-android` — defecto preexistente, ajeno a esta rama:
- `:app:buildCMakeDebug[arm64-v8a]` falla porque falta
  `native/ffmpeg/install/arm64-v8a/lib/libavcodec.a`, requerido por
  `libdecoder_software.so`.
- El job no tiene los pasos «Cache de FFmpeg compilado» ni «Compilar subconjunto
  FFmpeg (LGPL)» que sí tienen `apk`, `instrumented-mobile` e `instrumented-tv`.
- El requisito nace con `c672ffe` («Fase B de E7-T12 — decoder software FFmpeg
  integrado», 2026-11-17), posterior a la última corrida manual exitosa de ese
  job (`a7a3738`, 2026-11-14). Ninguna corrida manual lo había ejercitado desde
  entonces.
- Esta rama no toca código nativo ni `build.gradle.kts`, así que el fallo no
  depende de sus cambios.
- Estado: no se corrige aquí. Queda como decisión pendiente (añadir los pasos de
  FFmpeg al job o dejarlo documentado). Es un job de medición manual: no forma
  parte de la puerta de PR/push.

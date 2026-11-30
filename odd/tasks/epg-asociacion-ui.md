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
- T8 · S4/S8 · inline · Instalar el APK del CI con `adb install -r`, validar
  propuesta→confirmación→actual/siguiente y persistencia tras reinicio.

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

# CoperNicoTV: reglas del proyecto

## Entorno
- Se desarrolla en Windows con Android Studio, JDK 17, Android SDK y emulador local.
- Compilar y probar en local es el flujo normal: `./gradlew :core:test`, `./gradlew :app:testDebugUnitTest`, `./gradlew :app:assembleDebug`, `:app:ktlintCheck`, `:app:detekt` y `:app:connectedDebugAndroidTest` en el emulador.
- GitHub Actions es la verificación final del PR (ver `## Entorno local y CI`).

## Kotlin
- Kotlin idiomático; `val` por defecto, sin `!!` salvo justificación.
- Coroutines y Flow para asincronía; nada de hilos manuales.
- Sin credenciales ni URLs privadas en el código.

## Arquitectura
- MVVM + repositorios; módulos por responsabilidad.
- La lógica de negocio no depende de Android (parser M3U, EPG, modelos).
- UI con Jetpack Compose y Material 3; TV con Compose for TV.

## Pruebas
- La lógica de dominio y el parser se desarrollan con TDD.
- Todo bug corregido lleva un test de regresión.

## Commits
- Mensajes convencionales (feat:, fix:, chore:, test:).

## Integración de PRs

No se acumulan PR pendientes que ya cumplen los requisitos de integración. Todo
PR que cumpla **todo** lo siguiente se integra de inmediato con merge normal, sin
esperar una autorización adicional:

- Todos los checks obligatorios completados y en verde.
- Sin conflictos.
- Actualizado respecto a `main`.
- Revisión técnica y de alcance superada.
- Sin regresiones y sin incumplir criterios de aceptación.

Nunca se integra con checks rojos: si algo falla, se diagnostica la causa, se
corrige únicamente lo necesario y se vuelve a validar.

Prohibido squash, force push y cualquier operación que elimine historial.

Ciclo de trabajo de todo PR: implementar, validar, abrir PR, esperar checks,
corregir fallos si existen, integrar en cuanto esté verde, verificar `main` y
continuar con el siguiente trabajo.

La autorización para publicar releases, crear tags o desinstalar la aplicación
**no** se deriva de esta regla: esas operaciones requieren decisión expresa del
propietario.

## Agent skills

### Issue tracker

Los issues viven en GitHub Issues del repo (CLI `gh`). Ver `docs/agents/issue-tracker.md`.

### Triage labels

Se usan los cinco labels canónicos por defecto (`needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`). Ver `docs/agents/triage-labels.md`.

### Domain docs

Repo single-context: `GLOSSARY.md` en la raíz + `docs/adr/`. Ver `docs/agents/domain.md`.

## Herramientas de agente

- **Engram**: guardar y recuperar contexto y decisiones entre sesiones (`mem_context`, `mem_search`, `mem_save`, `mem_session_summary`). Guardar decisiones de arquitectura, correcciones de bugs y descubrimientos no obvios.
- **CodeGraph**: indexar y consultar el código antes de buscar con grep; usar `codegraph explore` / `codegraph_context` para ubicar símbolos y flujos.
- **Context7**: consultar documentación vigente de librerías y frameworks antes de usarlos o afirmar algo sobre su API.
- **GGA**: ejecutar antes de cada commit sobre los archivos cambiados (`.gga` cubre `*.kt` y `*.kts`). Si GGA falla, **no se commitea** y nunca se usa `--no-verify`.

## Enfoque del proyecto

- El **MVP incluye TODAS las funcionalidades del README**, sin excepciones ni aplazamientos al post-MVP. Las entregas E1–E7 organizan la implementación; no recortan alcance. El plan de entregas y su criterio de cierre están registrados en `odd/tasks/mvp-copernicotv.md` (§8 y §9). El documento de funcionalidad del MVP (seguimiento por tarea) se publica en `odd/tasks/mvp-copernicotv.md`; su existencia no aprueba U0 ni inicia E1. La ruta `odd/tasks/` se crea con este documento. La **evidencia de validaciones físicas** (CI, emulador, dispositivo, documental, pendiente) se consolida en `docs/evidence/validaciones-fisicas.md` (F-01..F-11), fuente primaria de ese estado; el roadmap vigente vive en `odd/tasks/e7-t13-integracion-reconciliacion.md` (§Roadmap).

## Entorno local y CI

- **Local (flujo normal)**: `./gradlew :core:test`, `:app:testDebugUnitTest`, `:app:assembleDebug`, `ktlintCheck`, `detekt` y pruebas instrumentadas con `:app:connectedDebugAndroidTest` sobre el emulador local (móvil).
- **GitHub Actions (verificación final del PR)**: jobs `jvm-tests`, `static-analysis`, `apk`, `instrumented-mobile` e `instrumented-tv`; todos los checks obligatorios deben quedar en verde antes de integrar (ADR-0005).
- Las limitaciones históricas de Termux (AAPT2 x86_64, sin SDK local, `:app` solo en CI) ya no rigen: el entorno actual es Windows + Android Studio con SDK local.
- En un teléfono físico o dispositivo personal no se instala, desinstala ni modifica nada sin autorización explícita. El emulador local es el destino normal de las pruebas instrumentadas.
- La imagen de emulador Android TV se verifica con un workflow de prueba antes de fijar la configuración definitiva en CI; si no hay emulador TV local, las pruebas TV se ejecutan en CI y se documenta la limitación.

## Arquitectura

- Dos módulos: `:core` (Kotlin puro, sin dependencias Android) y `:app` (Compose móvil + TV, Media3, Hilt, Room, DataStore). Los límites se revisan al aparecer acoplamiento real, no preventivamente (ADR-0001).
- Clave de Canal con ámbito de Fuente: `tvg-id` único en su ámbito, o clave canónica determinista (nombre normalizado + URL) documentada y versionada. La reconciliación de actualizaciones nunca fusiona canales ambiguos automáticamente (ADR-0004).
- Persistencia: Room para catálogo/Listas/Historial/Favoritos/Ocultaciones/EPG (con Paging e índices); DataStore solo preferencias. Identidad lógica independiente de la PK interna de Room; sin duplicar canales que aparecen en varias Listas (ADR-0002).
- Parsers (M3U y XMLTV) streaming y tolerantes a fallos, en `:core`; XMLTV con persistencia por lotes y retención configurable (ADR-0003, ADR-0006).

## Verificación

- Validación local normal antes de pushear: build debug, tests JVM, estática e instrumentadas en emulador local; CI es la verificación final del PR.
- CI separada en jobs: `jvm-tests` (incluido Robolectric cuando aplique), `static-analysis` (ktlint + detekt), `apk` (assembleDebug publicado como artifact), `instrumented-mobile` y `instrumented-tv` (emuladores).
- Los canarios de la suite instrumentada verifican interacciones significativas, no solo que la app arranca.
- Compilar nunca equivale a validar: no se declara comportamiento validado por solo compilarlo.
- Toda verificación que exija dispositivo físico queda documentada con: procedimiento exacto, resultado esperado y estado (`pendiente` hasta ejecutarse). El MVP no se declara completamente validado mientras existan verificaciones físicas pendientes; eso no justifica retirar funciones del alcance.

## Reglas de ejecución

- **Sin autorización explícita**: no instalar herramientas, no modificar configuración global, no publicar repositorios, no realizar cambios externos (remotos, cuentas, servicios).
- Antes de cada unidad de trabajo: presentar el **objetivo** y sus **criterios de aceptación**. Al finalizar: informar cambios, pruebas ejecutadas, resultados y limitaciones.
- Los bugs corregidos llevan test de regresión (regla existente, no se duplica aquí).
- Mensajes de commit convencionales (regla existente: `feat:`, `fix:`, `chore:`, `test:`).

# Mejora 9 — Recuperación del índice HMAC

Rama: `feat/mejora-9-recuperacion-hmac` · Estrategia: `ask-on-risk` · Runner JVM: `./gradlew :app:testDebugUnitTest`

## Specs

- S1: El arranque detecta la pérdida de la clave HMAC con sobres persistidos y deja el índice en `recuperacion_pendiente`, bloquea el sellado y no crea, regenera ni borra claves.
- S2: El diagnóstico de recuperación es de solo lectura: informa si existe la raíz AES `copernicotv.aes.v1`, si el sobre de la clave de datos se puede desproteger y si existe la clave HMAC activa, sin invocar `ClavesKeystore.claveAes` ni `ClavesDatos.clave()`.
- S3: Sin confirmación explícita no se ejecuta `iniciarReconstruccion` ni `reconstruir`; con confirmación se inicia una reconstrucción con generación objetivo nueva y distinta de la activa.
- S4: La reconstrucción deja `operativo` si todas las filas quedan en la generación objetivo, o `bloqueado_parcial` con filas tipadas en `HmacPendiente` si hay filas irrecuperables; el reingreso de la última pendiente cierra en `operativo`.
- S5: Ninguna fila de catálogo se borra ni se fusiona y ninguna clave antigua se elimina durante la recuperación.
- S6: Si falta la raíz AES o la clave de datos, reimportar por lista/fuente conserva favoritos, historial y ocultaciones, se coordina con el estado de recuperación para no quedar bloqueado por `selloHmac`, y no borra filas automáticamente.
- S7: La UI de recuperación usa mensajes claros en español, operable con control remoto (D-pad), con estado, aviso de pérdida de AES, botón explícito «Preparar recuperación», lista de pendientes con reingreso por fila y reimportación por lista con confirmación.
- S8: La firma de APKs de prueba usa un keystore exclusivo de pruebas provisto por secretos de CI sin versionar secretos; si faltan las variables se conserva la firma debug local; los APKs de release no se tocan.
- S9: Toda la cobertura JVM nueva se ejecuta localmente; APK e instrumentadas quedan para GitHub Actions (ADR-0005).

## Tasks

- T1 (S1, S2) — Diagnóstico de solo lectura y contrato de claves existentes — inline — ✅ `DiagnosticoRecuperacionHmac.kt`, `ClavesApp.contieneClaveAes/claveAesExistente`; evidencia en `RecuperacionIndiceHmacTest`.
- T2 (S1, S3, S4, S5) — Coordinador de recuperación y pruebas TDD — inline — ✅ `CoordinadorRecuperacionHmac.kt`; 9/9 tests en `RecuperacionIndiceHmacTest` (GREEN).
- T3 (S4, S6) — Reingreso, drenaje de pendientes y reimportación masiva coordinada — inline — ✅ `CoordinadorRecuperacionHmac.reingresarPendientes/reimportarLista`; `RecuperacionIndiceHmacTest` 13/13 (GREEN).
- T4 (S7) — ViewModel y pantalla Compose de recuperación con entrada desde Ajustes — inline — ✅ `RecuperacionHmacViewModel`, `RecuperacionHmacScreen`, entrada en Ajustes y `MainActivity`; `RecuperacionHmacViewModelTest` 6/6 (GREEN).
- T5 (S8) — Firma estable de APKs de prueba en Gradle + CI (commit separado) — inline — ✅ `app/build.gradle.kts` (`signingConfigs.prueba` solo con env completo), `.github/workflows/ci.yml` y `.github/workflows/android-apk.yml`; commit `f076199`.
- T6 (S9) — GGA, commits, evidencia y reporte final — inline — ✅ GGA `PASSED` sobre ambos commits (`b30ecf9`, `f076199`); `:app:ktlintCheck` y `:app:detekt` en verde; reporte final entregado.

## Log

- L4 (cierre T5/T6): Correcciones tras GGA/detekt/ktlint: `ReimportacionListasRepositorio` (sin DAOs en UI ni N+1), `AbrirDocumento` + `tieneContenidoNoBlanco` en `data`, reimportación en streaming (`InputStream`→`ImportadorM3U.importar(entrada=...)`) guardando `Uri` en `ReimportacionPendiente`, quitados `db` y `clavesDatos` sin uso de `CoordinadorRecuperacionHmac`, `MainActivity` y `RecuperacionHmacScreen` divididos en helpers, `textoAviso` separado por complejidad, `TEXTO_UNO` `const val`, mojibake corregido, imports/firmas ordenados para ktlint. Evidencia final: `RecuperacionIndiceHmacTest` 13/13, `RecuperacionHmacViewModelTest` 6/6, `:app:ktlintCheck` y `:app:detekt` `BUILD SUCCESSFUL`, GGA `STATUS: PASSED` en `b30ecf9` y `f076199`. `:core:test`: 596 tests, 6 fallos preexistentes de hash de fixtures por CRLF en Windows, ajenos al cambio. Commits: `b30ecf9` (mejora), `f076199` (firma de pruebas); sin push, PR, instalación ni publicación.
- L3 (T3/T4/T5): `ClavesEnMemoria` rota de verdad la raíz AES al leer `claveAes` con la raíz perdida; `CoordinadorRecuperacionHmac` con `reingresarPendientes` y `reimportarLista` (sin confirmación no toca nada; con confirmación abre/reutiliza generación objetivo, crea raíz HMAC objetivo, sella con `ImportadorM3U` y reconcilia con `actualizarConImportado`); constructor `internal` para Hilt. UI: `RecuperacionHmacViewModel` + `RecuperacionHmacScreen` + strings + botón en Ajustes (`Pantalla.RECUPERACION`); `LectorTextoArchivo` provisto en `AppModule` (SAF, solo lectura). Evidencia: `RecuperacionIndiceHmacTest` 13/13 y `RecuperacionHmacViewModelTest` 6/6. Nota de entorno: `:core:test` falla 6 tests de hash de fixtures por `core.autocrlf=true` en Windows (LF→CRLF); PREEXISTENTE, no toca archivos de este cambio.
- L2 (T1/T2): `DiagnosticoRecuperacionHmac` de solo lectura y `CoordinadorRecuperacionHmac` implementados; `RecuperacionIndiceHmacTest` 9/9 en verde con `./gradlew :app:testDebugUnitTest`. Sin commits todavía.
- L1: "Continuar CoperNicoTV en la rama `feat/mejora-9-recuperacion-hmac` (Windows): aprobar e implementar la mejora #9 de `INFORME-CoperNicoTV.md` con TDD — conectar la reconstrucción del índice HMAC en la app con UI de recuperación primero, ruta de reimportación por pérdida de clave AES, firma estable de pruebas en un commit separado y reporte final. Restricciones: (1) recuperación primero y firma estable en commit separado; (2) si se pierde la clave AES, reimportar por lista o fuente conservando favoritos, historial y canales ocultos, y si no es posible avisar al usuario antes de continuar; (3) mensajes claros en español usables con control remoto (D-pad); (4) dar pasos del keystore sin pedir claves al usuario; (5) explicar cómo verificar la firma de la app instalada en el teléfono. No publicar, instalar ni desinstalar nada. No commitear `INFORME-CoperNicoTV.md`."

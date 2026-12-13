# INFORME-CIERRE-H01 — Entregable C (2026-12-13)

## Estado: IMPLEMENTADO (ARMAZÓN DE PRUEBA AISLADA) · CI EN CURSO · FÍSICO PENDIENTE → H-01 SIGUE BLOCKED

## 1. Ruta productiva inspeccionada

La ruta real no se ha simulado: `CoperNicoApplication.onCreate` invoca `GuardiaArranqueIndiceHmac.evaluar()`; ante `PerdidaDetectada` obtiene la generación activa de `IndiceHmacRepositorio`, llama a `iniciarReconstruccion(activa + 1)` y ejecuta `ReconstructorIndiceHmac.reconstruir()`. El reconstructor solo procede desde `recuperacion_en_curso`, incorpora la clave objetivo de forma idempotente y reescribe los sobres conservando `cvM`, sin borrar filas ni fabricar URLs vacías.

## 2. Estrategia de aislamiento implementada

- Build type **`h01isolated`** en `app/build.gradle.kts`: `applicationIdSuffix = ".h01isolated"`, `versionNameSuffix = "-h01-isolated"`, `isDebuggable = true` y `BuildConfig.H01_ENTORNO_AISLADO = true`. Paquete, directorio de archivos, base de datos y Keystore propios; **no sustituye ni modifica beta.8**.
- Prueba instrumentada `app/src/androidTest/kotlin/com/copernicotv/app/H01AisladoFisicoTest.kt`: base Room de archivo `h01-aislado.db`, claves sintéticas (`ClavesPruebaH01`) con `ausentar(g)` para provocar la indisponibilidad, almacén de clave en memoria y datos ficticios (`h01.ejemplo.test`).
- Workflow `.github/workflows/h01-isolated.yml`: ensambla `:app:assembleH01Isolated` y `:app:assembleH01IsolatedAndroidTest` y publica ambos APKs como artifact `h01-isolated-apks`.

## 3. Escenarios codificados (la prueba ejercita la ruta productiva directamente)

1. Creación de datos cifrados con clave de prueba (`CifradoAes.cifrar` con AAD real).
2. Lectura normal descifrando el valor y comparando con la URL original.
3. Indisponibilidad controlada de la clave HMAC de la generación 1.
4. Detección por `GuardiaArranqueIndiceHmac.evaluar(...)` → `PerdidaDetectada` y fase `recuperacion_pendiente`.
5. Transición `iniciarReconstruccion(2)` y pasada real de `ReconstructorIndiceHmac.reconstruir(...)` → fase `operativo`, `hmac:v2`, 0 pendientes.
6. Conservación de los datos pendientes: la fila sigue existiendo y `urlStreamCifrada` no se vacía.
7. Sin URLs vacías fabricadas: el cifrado se desciftra de nuevo a la URL original tras la reconstrucción.
8. Sin eliminación silenciosa: se comprueba el `id` de la fila antes y después.
9. Reintento controlado: una segunda pasada devuelve `Rechazada` y no escribe.
10. Persistencia: se cierra y reabre la BD aislada; fase y versión persisten, y el valor sigue descifrable.
11. Integridad de la BD aislada: recuento y contenido de la fila tras la reapertura.
12. beta.8 conserva sus datos y su alias oficial: comprobación externa por ADB descrita en §5.

## 4. Verificación realizada

- `./gradlew :core:ktlintCheck :core:detekt :app:ktlintCheck :app:detekt --offline` → **BUILD SUCCESSFUL** (el hook de pre-commit revisó el test y exigió sustituir cuatro `!!` por `requireNotNull`; corregido).
- CI lanzado: run `49131721415` (H-01 aislado) y `49131721283` (CI general) sobre `fix/f17-cierre` @ `1f777c7`. **Resultado al cierre de este informe: en curso / pendiente.**
- No se ha podido compilar ni ejecutar la APK instrumentada localmente: el proyecto ensambla APK únicamente en GitHub Actions (ADR-0005, entorno Termux sin SDK local).

## 5. Integridad de beta.8 y estado físico

Antes y después de las operaciones de este entregable: beta.8 instalada, versionCode `8`, versionName `1.0.0-beta.8`, certificado oficial `5b4c21599c5724be6b56c0777990b25231ebe70ff1dff6e2932fb1dc3621f0f7`, SHA-256 del APK `19c0a8b525161b5f34f7566daf08d2b3b1a7c1c3f38cdf8bb15e4a218a271955`. No se desinstaló, no se ejecutó `pm clear`, no se borró la BD, no se sustituyó el alias oficial y no se instaló ninguna APK debug sobre la Release.

**H-01 NO se declara PASS.** La ejecución física queda **BLOCKED/PENDIENTE** hasta que el CI publique las APKs aisladas y se ejecuten en el dispositivo SM-A356E (`192.168.1.6:40913`), capturando logs sanitizados, salida de `am instrument` y verificación de integridad antes/después. No se acepta JVM/CI como sustituto de la ejecución física.

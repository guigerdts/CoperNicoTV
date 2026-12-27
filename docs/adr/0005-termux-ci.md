# ADR-0005 — Desarrollo local en Windows/Android Studio y verificación final en CI

Status: accepted

> Nota: el archivo conserva el nombre `0005-termux-ci.md` por trazabilidad histórica.
> El entorno de desarrollo original fue Termux; la decisión vigente es la de este documento.

## Contexto

Originalmente el proyecto se desarrollaba en Termux (Ubuntu aarch64, sin Android SDK), lo que
impedía compilar `:app` y ejecutar pruebas instrumentadas localmente; todo el ciclo Android
dependía de GitHub Actions.

El entorno de desarrollo actual es **Windows con Android Studio**, JDK 17, Android SDK y
emulador local. Compilar el APK y correr las pruebas (JVM e instrumentadas) en local es el flujo
normal de trabajo. GitHub Actions deja de ser el único lugar donde se compila y pasa a ser la
**verificación final del PR**.

## Decisión

### Entorno local (Windows + Android Studio)

- El desarrollo, la compilación y las pruebas locales son el flujo normal:
  - `./gradlew :core:test` y `./gradlew :app:testDebugUnitTest` (tests JVM, incluidos Robolectric).
  - `./gradlew :app:assembleDebug` (APK debug local).
  - `./gradlew :app:ktlintCheck :app:detekt` (y los equivalentes de `:core`).
  - `./gradlew :app:connectedDebugAndroidTest` sobre el emulador local para las pruebas
    instrumentadas.
- Las pruebas instrumentadas de Android TV siguen requiriendo emulador TV; cuando no haya uno
  disponible localmente, se ejecutan en CI y se documenta la limitación.
- Las limitaciones de Termux (AAPT2 x86_64, ausencia de SDK, imposibilidad de compilar `:app`)
  **no son reglas del proyecto**: eran restricciones del entorno histórico.
- En un teléfono físico o dispositivo personal no se instala, desinstala ni modifica nada sin
  autorización explícita del propietario. El emulador local es el destino normal de las pruebas
  instrumentadas.

### Verificación final en CI (GitHub Actions)

GitHub Actions es la verificación final del PR, con jobs separados para diagnóstico claro:

1. **`jvm-tests`**: tests JVM (`./gradlew test`), incluidos Robolectric cuando aplique.
2. **`static-analysis`**: ktlint + detekt.
3. **`apk`**: `assembleDebug`; el APK debug se publica como **artifact del workflow** (descargable).
4. **`instrumented-mobile`**: emulador (KVM) con pruebas Compose/instrumented móviles.
5. **`instrumented-tv`**: emulador Android TV, con pruebas de focus/DPad.

- Todos los checks obligatorios del PR deben quedar en verde antes de integrar (ver `AGENTS.md`).
- **Imagen de emulador TV**: la configuración definitiva no se fija de nombre hasta que un
  workflow de prueba verifica que la imagen de sistema Android TV elegida está disponible en los
  runtimes de Actions y arranca. Mientras ese bootstrap no confirme la imagen, el job
  `instrumented-tv` no se considera automático y sus verificaciones quedan marcadas
  pendientes-documentadas.
- **Canarios**: las pruebas instrumentadas incluyen interacciones **significativas** (importar,
  abrir catálogo, navegar), no solo arrancar la app.
- **No se declara un comportamiento "validado" por el solo hecho de compilar.** Compilar no
  valida semántica; la ejecución local es el primer filtro y CI es la verificación final.

### Verificaciones físicas

Toda verificación que exija dispositivo físico se registra en el **checklist de verificaciones
físicas**, con tres campos obligatorios:

- **Procedimiento**: pasos exactos reproducibles por un humano.
- **Resultado esperado**: el comportamiento que constituye aprobación.
- **Estado**: `pendiente` hasta que alguien con dispositivo la ejecute (con fecha y resultado).

El MVP no se declara completamente validado mientras existan verificaciones físicas pendientes.
Eso no justifica quitarlas del alcance: se mantiene la obligación de ejecutarlas cuando haya
dispositivos disponibles.

## Consecuencias

- El feedback de Android es local (compilación, tests JVM, instrumentadas en emulador) y el ciclo
  de CI es más corto: queda como red de seguridad final del PR, no como único compilador.
- Los errores de compilación de `:app` y de tests instrumentados se detectan antes de pushear.
- Los bugs corregidos llevan tests de regresión cuando sea aplicable (regla general del repo).

## Opciones consideradas

- **Mantener Termux como único entorno**: descartado — limitaba el ciclo de desarrollo sin
  beneficio; Windows + Android Studio permite compilar y probar localmente.
- **Usar solo CI para validar `:app`**: descartado — más lento y con errores detectados tarde.
- **Instalar el Android SDK command-line tools en Termux (aarch64)**: sigue descartado — la
  compatibilidad práctica (build-tools, emuladores x86) es frágil en aarch64.
- **Emulador local en Termux (qemu)**: sigue descartado — compite por RAM/CPU con la compilación
  y los tests en el mismo dispositivo, y añade riesgo de falsos fallos.

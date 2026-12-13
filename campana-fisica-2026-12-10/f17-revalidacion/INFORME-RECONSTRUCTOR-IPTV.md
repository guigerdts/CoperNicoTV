# INFORME-RECONSTRUCTOR-IPTV — Entregable B (2026-12-13)

## Estado: IMPLEMENTADO (EXPERIMENTAL) · PROBADO AUTOMÁTICAMENTE · CANDIDATO A INTEGRACIÓN · NO ACTIVADO EN PRODUCCIÓN

## 1. Ubicación y commits

Módulo experimental dentro de `fix/f17-cierre`, en `:core` (Kotlin puro, sin dependencias Android, conforme a ADR-0001):

- `core/src/main/kotlin/com/copernicotv/core/reconstruccion/ModelosReconstruccion.kt`
- `core/src/main/kotlin/com/copernicotv/core/reconstruccion/AnalizadorTxt.kt`
- `core/src/main/kotlin/com/copernicotv/core/reconstruccion/ReconstructorConexiones.kt`
- `core/src/test/kotlin/com/copernicotv/core/reconstruccion/ReconstructorConexionesTest.kt`

Commits: `243776e`, `b9476f8`, `820c5d3`. Push a `fix/f17-cierre` @ `1f777c7`. Sin PR.

## 2. Implementado

- `AnalizadorTxt`: detecta PANEL / URL / M3U / XMLTV / LOG / DESCONOCIDO; extrae bloques `╭…╰` y tokens URL con procedencia `archivo:línea#registro`.
- `ReconstructorConexiones`: extrae host, puerto, protocolo, usuario, contraseña, formato y guía por registro; construye candidatos con **`ConexionXtream`** (`validar`, `FormatoSalidaXtream`, `ProtocoloConexion`); deduplica con clave que incluye la contraseña para no descartar variantes; nunca fusiona credenciales de registros distintos aunque compartan servidor; emite plan con duplicados y notas de correlación.
- `PreparadorImportable.preparar`: genera `urlPlayerApi`, `urlLista` y `urlGuia` **con el mismo `ConexionXtream`** que usa la app; devuelve `requiereConfirmacion = true`. No persiste, no activa, no crea un segundo importador.
- Secretos redactados en `toString()` de `CandidatoReconstruido` y `PreparacionImportable`.

## 3. Probado automáticamente

- `./gradlew :core:test --offline` → **BUILD SUCCESSFUL**, 608 tests, 2 omitidos preexistentes. Los 8 tests nuevos cubren: detección de formato (sin confundir inventario con M3U), procedencia por bloque, dos candidatos sin fusión de credenciales, variantes con distinta contraseña, duplicados exactos, reconstrucción desde URL con parámetros, URLs preparadas con confirmación obligatoria y registro incompleto descartado.
- `./gradlew :core:ktlintCheck :core:detekt :app:ktlintCheck :app:detekt --offline` → **BUILD SUCCESSFUL**.
- Revisión de código del hook de pre-commit: los cuatro archivos Kotlin pasaron (tras sustituir `!!` por comprobaciones explícitas).

## 4. Compatibilidad con el flujo existente (FASE 4)

El resultado (`DatosConexionXtream` + URLs de `ConexionXtream`) es exactamente el contrato que consume el flujo real de la app: alta de conexión → `Actualizar lista` (`DescargaListaHttp` + `RedireccionesHttp` + `ImportadorM3U`) → `Actualizar guía` (`EpgRepositorio` + `ParserXmltv`) → confirmación de asociación. **No se duplica ninguno de esos componentes.**

La compatibilidad de importación y persistencia ya está demostrada físicamente en beta.8 con dos fuentes reales/controladas: `Real 19-10 capaA-PASS` (`2539 actualizadas`, `conexion_correcta`) y `F17 C8 Assoc` (asociación EPG confirmada y persistente tras arranque en frío). Véase `INFORME-CIERRE-F17.md`. El módulo reconstructor **no se ha conectado aún a la UI** para evitar activar una funcionalidad no validada en producción.

## 5. Uso de los TXT existentes

El scanner (`INFORME-SCANNER-IPTV.md`) inventarió 41 TXT y procesó localmente el corpus completo sin modificar originales. El reconstructor consume el mismo modelo de registro; no realiza red por su cuenta. No se probaron redes de cuentas de terceros ni autorización desconocida. `zonacero` se mantiene como baseline y no fue tocado.

## 6. Parcial / pendiente / bloqueado

- **Parcial**: preparación y validación de endpoints están implementadas; la descarga real la hace el módulo scanner, y la importación real la hace el flujo existente de la app. No existe aún un botón en la UI que encadene ambos.
- **Pendiente**: conectar el plan a la pantalla de conexiones con confirmación explícita del usuario, previa validación regresiva completa.
- **Bloqueado**: ninguno. La no activación en producción es una decisión deliberada de seguridad, no un bloqueo técnico.

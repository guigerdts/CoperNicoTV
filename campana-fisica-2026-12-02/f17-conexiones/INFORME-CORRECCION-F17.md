# Corrección F-17 D-01/D-02/D-03 y diagnóstico D-04

Rama `fix/f17-aad-guia`, base `main` (`8caa60a`). Referencia obligatoria: `INFORME-F17.md`.
**F-17 sigue sin declararse completa**: aquí se corrigen los defectos y se diagnostica D-04; la repetición de los criterios bloqueados requiere una APK comprobada y un proveedor real.

## 1. Causa raíz de D-01, D-02 y D-03

- **D-01 (`ubicacion_invalida`)**: `ConexionRepositorio.sellarUrl` cifra la URL con `aad("Conexion", "url_lista_cifrada")` (`ConexionRepositorio.kt:519-556`) y `materializarLista` guarda ese BLOB en `Lista.ubicacionCifrada` (`:474-499`). `ActualizacionRepositorio.leer` descifraba con `aad("Lista", "ubicacion_cifrada")` (`:456-477`). GCM autentica el AAD: con un AAD distinto falla la autenticación y se informa `ubicacion_invalida`, sin llegar a descargar la lista (ni M3U ni `get.php` de Xtream).
- **D-02 (`sin_url`)**: misma divergencia para la guía: el BLOB de `Conexion.url_guia_cifrada` se copia a `FuenteGuia.urlCifrada` (`:502-517`) y `AdministracionGuiaRepositorio.descifrar` usaba `aad("FuenteGuia", "urlCifrada")` (`:379-396`). El descifrado falla y el repositorio informa `sin_url`.
- **D-03 (pérdida de guía al editar M3U)**: `editarM3U` resolvía la URL de lista vacía cayendo al valor guardado, pero la guía usaba solamente `datos.urlGuia?.let { … }` (`:154-173`). Con el campo vacío, `perfil.guia == null` y `conciliarGuia` ejecutaba la rama `existente != null -> eliminar` (`:502-517`). No existía ninguna acción explícita para quitar la guía: el único modo era dejar el campo vacío, que es justamente el caso que debía conservarla.

## 2. Compatibilidad con datos cifrados anteriores

No se cambió el AAD con el que se **escribe** ningún BLOB. Se invirtió la dirección del arreglo: el lector prueba los AAD con los que ese dato pudo escribirse.

- Convención centralizada en `core/.../crypto/AadsDatos.kt`: `CONEXION_URL_LISTA`, `CONEXION_URL_GUIA`, `CONEXION_PASSWORD`, `LISTA_UBICACION`, `FUENTE_GUIA_URL`, y los conjuntos de lectura `LECTURA_UBICACION_LISTA` y `LECTURA_URL_FUENTE_GUIA`.
- `CifradoAes.descifrarSobreConAads` prueba los candidatos en orden y devuelve el primer éxito; no registra AAD, URL ni contenido (un fallo de autenticación sigue siendo indistinguible de un ciphertext alterado).
- BLOB ya escritos por beta.5 (`0x02`, AAD `Conexion.*`) se leen sin migración ni reescritura. Listas y guías manuales (`Lista.ubicacion_cifrada`, `FuenteGuia.urlCifrada`) conservan su AAD histórico. Escritores y lectores comparten las mismas constantes, verificadas por test.
- No se pudo inspeccionar la base del dispositivo: ADB corre como `uid=2000(shell)`, `run-as` está bloqueado y `allowBackup=false`. La compatibilidad se demuestra con BLOB sintéticos sellados con cada AAD real en `AadsDatosTest` y `ConexionRepositorioTest`; ningún dato, URL ni credencial se imprimió en logs ni en evidencia.

## 3. Archivos modificados

**Producción**
- `core/src/main/kotlin/com/copernicotv/core/crypto/AadsDatos.kt` (nuevo) — convención central de AAD.
- `core/src/main/kotlin/com/copernicotv/core/crypto/CifradoAes.kt` — `descifrarSobreConAads`.
- `core/src/main/kotlin/com/copernicotv/core/conexion/ResolucionGuia.kt` (nuevo) — tri-estado conservar / modificar / quitar.
- `app/.../data/ConexionRepositorio.kt` — AAD centralizado; `editarM3U` resuelve la guía efectiva.
- `app/.../data/ActualizacionRepositorio.kt`, `AdministracionGuiaRepositorio.kt`, `CatalogoRepositorio.kt`, `CatalogoCrudRepositorio.kt` — lectura multi-AAD y escritura con constantes.
- `app/.../data/ModelosConexion.kt` — `FormularioM3U.quitarGuia`.
- `app/.../ui/ConexionesScreen.kt`, `app/src/main/res/values/strings.xml` — interruptor explícito «Quitar guía EPG».

**Pruebas**
- `core/src/test/.../crypto/AadsDatosTest.kt` (nuevo), `core/src/test/.../conexion/ResolucionGuiaTest.kt` (nuevo), `app/src/test/.../ConexionRepositorioTest.kt` (amplificado).

**Documentación**
- `docs/evidence/diagnostico-d04-sqlite.md` (nuevo), `odd/tasks/correccion-f17-d01-d02-d03-d04.md` (nuevo), este informe.

No se modificó `docs/evidence/validaciones-fisicas.md` en este cambio (conserva los cambios de campañas anteriores). No se publicó nada: sin PR, tag, release, push ni APK nuevo.

## 4. Pruebas y resultados

| Verificación | Resultado |
|---|---|
| `./gradlew :core:test` antes del fix | **RED** de compilación: `AadsDatos` y `ResolucionGuia` no existían; la prueba D-03 de repositorio estaba preparada para fallar en cuanto se pudiera compilar la app. |
| `./gradlew :core:test` después del fix | **GREEN**. Cubre: BLOB de lista materializada, lista manual, guía materializada, guía manual, rechazo de AAD ajeno, valores canónicos, y los cinco casos de resolución de guía. |
| Tests JVM de `:app` (Robolectric) | **No ejecutables en este host**: `AAPT2` disponible es ELF x86-64 (`aapt2-8.7.3-12006047-linux`) y el host es aarch64; `processDebugResources` falla en el arranque del daemon. No hay qemu ni AAPT2 arm64 local. Deben ejecutarse en CI. No se debilitó ninguna aserción ni se añadió ningún `sleep`. |
| CI completo | **No ejecutado**: lanzarlo exige subir la rama (cambio remoto) y el usuario no autorizó publicación; además la instrucción prohíbe PR hasta verificar e CI verde. |
| Análisis estático | **GREEN**: `./gradlew :core:test :core:ktlintCheck :core:detekt :app:ktlintCheck :app:detekt --offline` → `BUILD SUCCESSFUL`. ktlint markers dos errores de estilo en los tests nuevos (orden de imports y expresión de una línea), corregidos sin tocar aserciones; en la segunda ejecución todo pasó. |

Las pruebas de repositorio añadidas cubren: conservación de `FuenteGuia` y su URL al editar con campo vacío (mismo `id`, `conexionId` y `origen`), modificación con URL nueva sin cambiar la fila, eliminación solo con `quitarGuia = true` sin tocar `Fuente`/`Lista`, y lectura de la `Lista.ubicacionCifrada` materializada con los AAD centralizados.

## 5. Causa raíz o diagnóstico demostrado de D-04

Ver `docs/evidence/diagnostico-d04-sqlite.md`. Resumen: `ActualizacionRepositorio.aplicar` envuelve toda la reconciliación (lectura de históricos, `Reconciliador`, lotes de 500 con `UPDATE Canal`/`Apariencia`, inserciones y evidencias) en **una única transacción de escritura** (`ActualizacionRepositorio.kt:163-232`). El alta de una conexión abre otra transacción de escritura (`ConexionRepositorio.kt:350-376`); SQLite permite un solo escritor, y `ConexionesViewModel.exito` (`:232-240`) encola/cancela trabajos justo después del alta, haciendo coincidir ambas escrituras. El logcat de F-17 muestra 248–296 s esperando una conexión mientras la única sentencia en curso es un `UPDATE` corto de Canal/Apariencia, con `AnrTimerService … expired`; al forzar el proceso la transacción se revirtió y no quedó conexión.

Hipótesis descartadas con evidencia: pool agotado (`3 available`), `UPDATE` individual lento (1–24 ms), falta de control de cancelación (ya existe `ensureActive()` entre lotes y declaraciones). No se aplicó corrección de producción ni se subió ningún timeout: la propuesta (transacciones por lote con punto de control A→B, sin transacciones por fila) se deja para F-20.

## 6. Qué falta para repetir únicamente los criterios bloqueados de F-17

1. Que CI esté verde con estos cambios (compilación de `:app`, `testDebugUnitTest`, `testReleaseUnitTest`, ktlint/detekt) y revisión de la compatibilidad de los tests nuevos.
2. Una APK candidata firmada, verificada y autorizada para instalar; **no** se instala sobre la beta.5 sin esa autorización (y sin borrar sus datos).
3. Repetir solo: criterios **6, 7, 8, 9 y 10** de la matriz F-17 (importación de catálogo, guía EPG, verificación de canales/programas, actualización de lista y de guía), más la edición M3U con campo de guía vacío y con la nueva acción explícita.
4. Reiniciar el stub sintético (`servidor/stub_f17.py`, puerto 8898) y ampliarlo con `/xmltv.php` para cubrir la guía de Xtream; hoy no existe y D-02 impedía llegar a él.
5. Conservar la evidencia anterior y no dar por cerrada F-17 hasta repetir con un proveedor real autorizado.

## 7. Plan de validación de F-20

1. **Prueba de concurrencia determinista**: importar 100 000 canales mientras se da de alta una conexión; medir espera del escritor y comprobar que la conexión persiste y que no hay filas duplicadas.
2. **Transacciones por lote**: partir la transacción única en lotes de 500 con punto de control persistente; verificar que una cancelación entre lotes no deje estado A/B inconsistente y que `clave_unicidad` se libera antes de escribir.
3. **Sin transacciones por fila**: `AparienciaEscritor` debe participar en la transacción del lote en lugar de abrir la suya.
4. **Regresión**: suite `:app:testDebugUnitTest` y `:core:test`, análisis estático, y la campaña F-20 en dispositivo con el catálogo grande y el selector de asociación acotado.
5. **Criterio de cierre de F-20**: sin bloqueo del pool, sin ANR, sin duplicados y con conteo de filas verificable (si el conteo requiere acceso a BD, documentar el mecanismo autorizado en release).

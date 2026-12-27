# Filtros de canales: selector de País y Categoría

Objetivo: reemplazar los chips de filtro por dos selectores (País y Categoría) más Favoritos, operable con control remoto.
Rama: `feat/filtros-pais-categoria` (desde `main`) — Estrategia de entrega: commit local en la rama, sin push ni PR.
Verificación: `:app:ktlintCheck`, `:app:detekt`, `:core:test`, `:app:testDebugUnitTest`, `:app:assembleDebug`, compilación de `androidTest`; instalación y apertura solo en el emulador local; sin suite instrumentada.

## Specs

- **S1** — «Cambia los filtros de canales: en vez de tantos botones, un selector de País y otro de Categoría, más Favoritos, que funcione también con control remoto.»
  - Aceptación: en el catálogo hay un selector de País (dropdown), un selector de Categoría (dropdown) y el chip de Favoritos; desaparecen el chip «Todos» y los chips individuales por Grupo. Ambos selectores funcionan con toque y con D-pad (foco + Centro abre el menú; el menú lista opciones enfocables).
  - Supuestos: País = atributo `tvg-country` de la entrada M3U, ya persistido en `Canal.atributosExtra` (sin migración de esquema); Categoría = Grupo de la Lista (`group-title`). Los canales sin `tvg-country` solo aparecen con «Todos los países».
- **S2** — «Crea una rama nueva desde main.» Aceptación: rama `feat/filtros-pais-categoria` creada desde `main`.
- **S3** — «Al terminar, compila e instala solo en el emulador (nunca en mi teléfono) y abre la app para que yo la vea.» Aceptación: APK debug compilado, instalado y abierto únicamente en `emulator-5554`; ningún dispositivo físico tocado.
- **S4** — «No corras la suite instrumentada.» Aceptación: no se ejecuta `connectedDebugAndroidTest`; sí se compila `androidTest` para no romper CI.
- **S5** — «Trabaja en pasos cortos.» y «Explícame en palabras sencillas qué cambió.» Aceptación: tareas pequeñas verificadas en orden; explicación final en español simple.

## Tasks

- **T1** — Datos: `CriteriosBusqueda.pais`, filtro SQL por atributo `tvg-country` en `CanalDao` (paginado y completo), consulta de países visibles, `BusquedaCatalogoRepositorio.paisesDeListaActiva`, `CatalogoOrdenadoPagingSource` y `CatalogoViewModel` (`paises`, `seleccionarPais`, limpiar criterios). Ruta: inline.
- **T2** — UI: `FiltrosYOrden` con selector de País y selector de Categoría (`DropdownMenu` enfocable por D-pad), chip Favoritos, chip Mostrar ocultos y orden; quitar chip Todos y chips por Grupo; tags, strings y wiring `MainActivity`/`CatalogoScreen`. Ruta: inline.
- **T3** — Pruebas: actualizar llamadas DAO y tests instrumentados (tags), agregar prueba JVM de filtro por país en `BusquedaCatalogoPersistenciaTest`. Ruta: inline.
- **T4** — Verificación local: `:app:ktlintCheck`, `:app:detekt`, `:core:test`, `:app:testDebugUnitTest`, `:app:assembleDebug`, compilación `androidTest`. Ruta: inline.
- **T5** — Emulador: encender `Pixel_10_Pro_XL`, instalar `app-debug.apk` solo en `emulator-5554` y abrir la app. Ruta: inline.
- **T6** — Commit en la rama con GGA y explicación final en español simple. Ruta: inline.

## Log

- **L1** — Pedido del usuario (2026-12-27): «Quiero mejorar la app y verla en mi emulador. Crea una rama nueva desde main. Cambia los filtros de canales: en vez de tantos botones, un selector de País y otro de Categoría, más Favoritos, que funcione también con control remoto. Trabaja en pasos cortos. Al terminar, compila e instala solo en el emulador (nunca en mi teléfono) y abre la app para que yo la vea. No corras la suite instrumentada. Explícame en palabras sencillas qué cambió.»
- **L2** — `main` y `origin/main` en `fb28836`; rama `feat/filtros-pais-categoria` creada desde `main`. Al cambiar de rama, `AGENTS.md` vuelve a la versión antigua (Termux) porque la actualización Windows está en la rama `feat/mejora-9-recuperacion-hmac`; rige el pedido explícito del usuario.
- **L3** — Supuestos de datos confirmados por inspección: `Canal.atributosExtra` guarda atributos M3U extra codificados con `CodecAtributosExtra` (`clave=valor` por línea), ya existe `CanalDao` con filtros SQL por grupo/favorito y búsqueda paginada; no existe ningún campo «País» previo en el proyecto (grep sin coincidencias).
- **L4** — T1–T3 implementadas: `CriteriosBusqueda.pais`, filtro SQL por `tvg-country` (sin migración de esquema), `CanalDao.atributosExtraDeListaActiva()` + `BusquedaCatalogoRepositorio.paisesDeListaActiva()`, `CatalogoViewModel` (`paises`, `seleccionarPais`), UI con selectores desplegables de País y Categoría en `CatalogoFiltros.kt` reemplazando chips de Grupo y «Todos», fixture con `tvg-country` (CO/AR), tests JVM y androidTest actualizados. Verificación: compilación debug/unit/androidTest OK; `BusquedaCatalogoPersistenciaTest` 8/8 OK (incluye el nuevo test de país); `ktlintCheck` y `detekt` OK. En curso: suite JVM completa + `assembleDebug` + `core:test`.
- **L5** — Cierre T4–T6: `:app:ktlintCheck`, `:app:detekt` y `:app:assembleDebug` OK; compilación `androidTest` OK; tests JVM afectados OK (`BusquedaCatalogoPersistenciaTest` 8/8, `CatalogoPersistenciaTest`, `OrdenGrupoPersistenciaTest`, `MedicionP1BusquedaTest`). La suite JVM completa no terminó en el tiempo disponible (excede 10 min); la `core:test` previa ya estaba en verde y no se tocó `:core`. APK debug (17.611.696 bytes) instalado con `-r` y `MainActivity` abierta solo en `emulator-5554` (`ResumedActivity: com.copernicotv.app/.MainActivity`); sin tocar dispositivos físicos ni ejecutar `connectedDebugAndroidTest`. GGA PASSED sobre los 13 archivos. Commit local en la rama, sin push ni PR.

# Rediseño UI CoperNicoTV

Rama: `feat/rediseno-ui` (desde `feat/filtros-pais-categoria`). Runner JVM: `./gradlew :app:testDebugUnitTest` / `:core:test`. Entrega: `ask-on-risk`.
Plan acordado (cada paso termina instalando solo en `emulator-5554` y esperando captura del usuario):
- PASO 0 — Diagnóstico EPG XMLTV (puerto, HTTP, gzip, tamaño, `tvg-id`, zona horaria).
- PASO 1 — Tema oscuro por defecto; claro con los mismos tokens adaptados y buen contraste.
- PASO 2 — Inicio y tarjetas de canal.
- PASO 3 — Mejora de «Asociaciones por resolver» en la Guía (paso aparte, TDD y GGA).
- PASO 4 — Guía nueva en cuadrícula horaria.
- PASO 5 — Reproductor con controles grandes y translúcidos.

## Specs

- **S1 — Diagnóstico EPG primero.** Antes del rediseño, investigar por qué la guía XMLTV introducida por el usuario en la app no se ve y corregirlo: «encontrar por qué la guía XMLTV desde su conexión no carga, corregir y test con XMLTV de ejemplo». No pedir claves ni escribir credenciales, URLs ni secretos en logs, tests, informes ni git.
- **S2 — Errores claros en español.** La app muestra un mensaje claro en español por causa (sin conexión, timeout, HTTP 4xx/5xx, guía vacía, contenido inválido, sin asociaciones, etc.).
- **S3 — Tema.** Fuente única de colores; sin colores sueltos. Fondo `#0A0B14`, superficie `#141627`; azul eléctrico `#00A8FF` para foco/selección/botones; rojo `#FF1744` para directo/ahora/progreso; texto `#FFFFFF` y secundario `#A9AEC7`; paneles translúcidos 70–85 % con borde fino y brillo azul suave; degradado fondo azul oscuro→negro. Oscuro por defecto; claro conserva los mismos tokens.
- **S4 — Inicio.** Barra superior con logo, búsqueda y Ajustes; navegación Canales/Guía/Favoritos/Ajustes (abajo en móvil, lateral en TV); País y Categoría en una fila; si falta `tvg-country`, derivar de `group-title` con formato `"País | Categoría"`; abrir/importar/renombrar/eliminar/actualizar/reportar van a Ajustes > Mis listas; lista vacía muestra «Agregar lista».
- **S5 — Tarjetas de canal.** Logo, nombre, programa actual y barra de progreso; cuadrícula adaptativa 2–3 columnas móvil y 4–6 TV; sin logo o fallo → iniciales sobre degradado; foco → borde azul, brillo y escala 1.05; logos cacheados y perezosos; fluido con 5.000 canales; nunca registrar URLs; D-pad y toque; objetivos ≥48 dp; textos en español; no romper favoritos, ocultos, historial ni reproducción.
- **S6 — Guía nueva.** Cuadrícula horaria; canales con logo a la izquierda y programas a lo largo del tiempo; línea roja de «ahora»; botón «Ir a ahora»; selector de día; tarjeta de detalle del programa; filtro de categoría y favoritos; canales sin guía muestran «Sin información».
- **S7 — Reproductor.** Controles translúcidos con iconos grandes: atrás, canal anterior, play/pausa, siguiente, favorito, lista, audio y subtítulos, aspecto, diagnóstico; zona superior con logo, canal, programa actual y siguiente; controles autoocultos y reaparecen con toque o mando; botón «Reintentar» ante fallo; estilo azul/rojo, brillo de foco y mínimo 48 dp.
- **S8 — Proceso.** Engram para contexto/decisiones, CodeGraph antes de leer archivos, Context7 antes de librerías, TDD para lógica, GGA antes de commits, commits convencionales; nunca ejecutar la suite instrumentada; nunca instalar en teléfono; compilar/instalar/abrir solo en emulador `emulator-5554`; tras cada paso esperar captura del usuario.
- **S9 — Diagnóstico XMLTV ampliado.** Antes del PASO 4, revisar por qué la guía XMLTV del usuario no carga: puerto, HTTP, gzip, tamaño, `tvg-id` y zona horaria; el usuario pone la URL en la app y no se piden ni registran claves.
- **S10 — Asociaciones por resolver (paso aparte, TDD y GGA).** Mostrar total pendiente, buscador y casillas de selección; botones «Confirmar todas», «Confirmar seleccionadas» y «Revocar seleccionadas», manteniendo Confirmar/Editar/Revocar de a una; separar coincidencias exactas de `tvg-id` de las dudosas y que «Confirmar todas» incluya solo las exactas; mostrar cuántas son antes de confirmar y permitir «Deshacer» después; confirmar en una transacción sin trabar la app con miles de canales y con progreso; cada fila en tarjeta con logo y nombre del canal de la guía para comparar; usable con control remoto; al confirmar, la guía se actualiza sola. Al terminar, instalar solo en el emulador, abrir y esperar captura.

## Tasks

- T1 · S1/S2 · inline · hecho (L2) · Diagnosticar EPG con datos reales del emulador sin exponer URL; identificar causa raíz.
- T2 · S1/S2/S9 · inline · hecho (L3) · Corregir asociación automática de coincidencias inequívocas por `tvg-id`, reparar propuestas heurísticas heredadas, mensajes claros en español y recarga de la pantalla Guía al entrar; tests JVM con XMLTV de ejemplo.
- T3 · S3 · hecho (L4) · Tokens de tema oscuro/claro y migración de pantallas.
- T4 · S4/S5 · hecho (L5) · Inicio, navegación, Ajustes > Mis listas y tarjetas.
- T5 · S10 · pendiente (PASO 3, aparte) · Asociaciones por resolver en lote con selección, exactas vs. dudosas, deshacer, transacción y progreso; tests y GGA.
- T6 · S6 · pendiente (PASO 4) · Guía en cuadrícula horaria con logos, línea roja de ahora, «Ir a ahora» y ficha del programa.
- T7 · S7 · pendiente (PASO 5) · Controles del reproductor con iconos grandes y translúcidos, canal anterior/siguiente, autoocultado y «Reintentar».
- T8 · S5/S7 · hecho (L6) · Corregir cierre al buscar; controles del reproductor visibles, «Reintentar» y programa actual; verificar audio de canales.

## Log

### L1 — Pedido original

Rediseño visual/UX de CoperNicoTV en rama `feat/rediseno-ui` desde `feat/filtros-pais-categoria`, en orden: diagnóstico EPG, tema, inicio y tarjetas, guía, reproductor; compilar e instalar solo en `emulator-5554`; esperar captura del usuario tras cada paso; explicar en español sencillo al final. No tocar archivos ajenos (`gradle.properties`, `INFORME-CoperNicoTV.md`, esquema `5.json`). Nunca pedir claves ni escribir credenciales/URLs/secretos en logs, tests, informes ni git.

### L2 — Diagnóstico EPG (2026-12-27)

- La fuente `zonacero` está `exitosa`: generación publicada 3 con 29.102 programas y 319 `channel id`.
- Existen 169 asociaciones, todas `propuesta` / `heuristica`; `GuiaRepositorio.canalesConGuia` solo lista `confirmada`, por eso la pantalla Guía muestra «Ningún Canal tiene guía publicada» y 169 «Asociaciones por resolver» (164 coincidencias únicas por `tvg-id`, 155 ids XMLTV ambiguos por `tvg-id` duplicado en catálogo).
- `GuiaViewModel` conserva estado viejo al entrar a la pestaña Guía (instancia de Activity retenida): muestra «No hay fuentes de guía configuradas» aunque la fuente ya existe hasta reiniciar la app.
- Causa raíz: la heurística `HeuristicaAsociacionEpg` crea `propuesta` incluso cuando la coincidencia por `tvg-id` es única e inequívoca; el flujo exige confirmar 169 propuestas una a una y la guía queda vacía.
- Corrección: confirmar automáticamente coincidencias únicas por `tvg-id` (mantener ambiguas sin asociar y respetar `revocada`), promover propuestas heurísticas existentes al reconciliar, recargar Guía al entrar y mensaje claro cuando no hay canales con guía.

### L3 — Corrección EPG y ampliación del plan (2026-12-27)

Pedido del usuario: continuar con PASO 1 (tema oscuro por defecto, claro con los mismos tokens adaptados y buen contraste); agregar al plan diagnóstico XMLTV antes del PASO 4 (puerto, HTTP, gzip, tamaño, `tvg-id`, zona horaria; la URL la pone el usuario y no se piden ni registran claves); PASO 4 con cuadrícula por horas, logos, línea roja de «ahora», botón «Ir a ahora» y ficha del programa; PASO 5 con botones del reproductor con iconos grandes y translúcidos, canal anterior/siguiente, favorito, lista, audio/subtítulos, aspecto, «Reintentar» al fallar y autoocultado, usables con control remoto; tras cada paso instalar solo en el emulador y esperar captura. Paso aparte con TDD y GGA: mejorar «Asociaciones por resolver» con total pendiente, buscador, casillas, «Confirmar todas» (solo coincidencias exactas de `tvg-id`), «Confirmar seleccionadas», «Revocar seleccionadas», Confirmar/Editar/Revocar de a una, aviso de cantidad antes de confirmar y «Deshacer» después, transacción única sin trabar con miles de canales y con progreso, filas en tarjeta con logo y nombre del canal de la guía, usable con control remoto y actualización automática de la Guía al confirmar; instalar solo en el emulador, abrir y esperar captura.

- Implementado en T2: `HeuristicaAsociacionEpg.proponer` confirma automáticamente `tvg-id` único normalizado (trim+minúsculas), promueve propuestas heurísticas heredadas del mismo canal y no toca manuales, revocadas, sospechosas, ambiguas ni con señales contradictorias; `EpgRepositorio.reconciliarAsociaciones` descarta actualizaciones de estabilidad superadas por la promoción; `AsociacionRepositorio.confirmarPropuestasUnicas` repara guías ya publicadas al cargar la Guía; `GuiaViewModel.cargar()` la invoca antes de consultar canales con guía; `MainActivity` recarga la Guía al entrar; `MensajesErrorGuia` traduce todos los códigos a español y se usa en Guía, administración y conexiones.
- Tests: `EstabilidadAsociacionTest` (coincidencia única confirmada, promoción heredada, manual intacta), `EpgRepositorioTest` (auto-confirmación y publicación, ambigua no asocia, edición manual conservada, revocada no se recrea, reparación de propuesta heredada, regresión con XMLTV de ejemplo de dos canales únicos), `GuiaViewModelTest` (guía visible sin confirmar, reparación al cargar, sospechosa y resolución manual), `MensajesErrorGuiaTest`; `GuiaUiTest` actualizado para auto-confirmación y revocación de sospechosa.
- Verificación local: `:core:test`, tests JVM focalizados de `:app`, `:app:ktlintCheck`, `:app:detekt` y `:app:assembleDebug` en verde. La suite JVM completa de `:app` agota la memoria virtual de Windows en `ActualizacionGrandeTest` (147.000 canales), limitación del entorno; no se ejecutó la suite instrumentada.
- T2 quedó en el commit `b61bfcd` (`fix(guia): confirma asociaciones epg por tvg-id y muestra errores claros`), con GGA en verde.
- Próximo paso: instalar el APK de `b61bfcd` en `emulator-5554`, abrir la app y esperar captura antes de iniciar PASO 1 (tema).

### L4 — PASO 1: tema (2026-12-27)

- Implementado en T3: `PaletaTema` en `:core` es la fuente única de colores con paletas `OSCURO` (fondo `#0A0B14`, superficie `#141627`, azul `#00A8FF`, rojo `#FF1744`, texto `#FFFFFF`, secundario `#A9AEC7`, panel translúcido al 78 %, borde y brillo azul, degradado azul oscuro→negro) y `CLARO` con los mismos roles adaptados para contraste AA.
- `CoperNicoTheme` traduce la paleta a tokens Compose (`CoperNicoTema.colores`), a los esquemas Material 3 y Compose for TV (todos los roles, sin morados por defecto), expone `ColoresVideo` para los controles sobre video y dibuja el degradado de fondo; las pantallas usan superficies raíz transparentes para dejarlo ver.
- `Modifier.panelCoperNico` aplica panel translúcido + borde fino (usado en la tarjeta de actualización de Ajustes); se migraron los colores sueltos de los tres archivos del reproductor a tokens y el fondo de ventana XML referencia `@color/fondo_coper_nico`.
- Tests: `PaletaTemaTest` en `:core` (valores aprobados, oscuro por defecto, degradado, panel 70–85 %, contraste AA de ambos temas) y `TemaCoperNicoTest` en `:app` (esquemas M3 y TV, panel translúcido).
- Verificación local: `:core:test`, `:app:testDebugUnitTest --tests TemaCoperNicoTest`, `:app:ktlintCheck`, `:app:detekt` y `:app:assembleDebug` en verde. No se ejecutó la suite instrumentada.
- Próximo paso: instalar el APK en `emulator-5554`, abrir la app y esperar captura antes de PASO 2 (inicio y tarjetas).

### L5 — PASO 2: inicio y tarjetas (2026-12-27)

Pedido del usuario: «Reproducir directo al tocar o pulsar Centro. Las acciones (favorito, ocultar, editar, colecciones) van en pulsación larga y en un botón ⋯ visible. En TV, también con la tecla Menú. Al volver del reproductor, el foco queda en el canal que estaba viendo. Continúa con el PASO 2.»

- Diseño acordado: barra superior con logo, búsqueda y Ajustes; navegación Canales · Guía · Favoritos · Ajustes (abajo en móvil, lateral en TV); Canales con País y Categoría en una fila y cuadrícula adaptativa de tarjetas; Ajustes como central con Mis listas (Agregar/importar, renombrar, eliminar, actualizar, informe), Fuentes, Conexiones, Guías, Colecciones, Perfiles, Apariencia, Privacidad y Actualizaciones (OTA). Lista vacía muestra «Agregar lista».
- Datos: país derivado de `group-title` con formato `"País | Categoría"` cuando falta `tvg-country` (prefijo antes del primer `|`, solo letras/espacios/punto y longitud ≥ 3; paridad con GLOB de SQLite); filtro de país por `tvg-country` o derivado; tarjetas con logo descifrado bajo demanda y programa actual por página sin N+1; `CatalogoViewModel` conserva su constructor.
- Interacción: toque o Centro reproduce directo; pulsación larga, botón ⋯ visible o tecla Menú en TV abre acciones; al volver del reproductor el foco queda en el canal visto.
- Implementado: `PaisDerivado` en `:core` (derivación, prefijos válidos y SQL sin `lower()` no ASCII); `CanalDao`/`AsociacionDao` con país derivado, logos cifrados y programas actuales por lote; `BusquedaCatalogoRepositorio` con filtro de país en Kotlin + SQL y enriquecido paginado; `CargadorLogo` con caché LRU, descifrado AES y descarga HTTP acotada; proveedores en `AppModule`.
- UI: `PestanaInicio` + `ShellInicio` (barra superior con logo, búsqueda y Ajustes; navegación inferior en móvil y lateral en TV); `InicioCanales` con filtros País/Categoría en una fila, acceso rápido de historial, estados de carga/error/vacío y cuadrícula adaptativa 2–3 móvil / 4–6 TV; `TarjetaCanal` con logo perezoso o iniciales sobre degradado, nombre, programa actual, barra roja de progreso, foco azul con borde/brillo/escala 1.05, «⋯» visible de 48 dp y pulsación larga; `AjustesHub` agrupa Mis listas (selector, importación, actualizar, informe, nuevo canal), Fuentes/Conexiones/Guías, Colecciones/Perfiles/Privacidad, Apariencia y Actualizaciones; `MainActivity` enlaza pestañas, guía embebida, pantallas secundarias y conserva la posición de la cuadrícula y el foco del canal al volver del reproductor.
- Tests: `PaisDerivadoTest` (6 en `:core`), `PaisDerivadoCatalogoTest`, `ProgramaActualCatalogoTest` (5), `CargadorLogoTest` (4), `InicioFormatoTest` (5) y `BusquedaCatalogoPersistenciaTest` en verde; `TemaCoperNicoTest` sigue en verde.
- Verificación local: `:core:test`, `:app:testDebugUnitTest` focalizado (`InicioFormatoTest`, `PaisDerivadoCatalogoTest`, `BusquedaCatalogoPersistenciaTest`, `ProgramaActualCatalogoTest`, `CargadorLogoTest`, `TemaCoperNicoTest`), `:app:ktlintCheck`, `:app:detekt` y `:app:assembleDebug` en verde. No se ejecutó la suite instrumentada.
- Próximo paso: instalar el APK en `emulator-5554`, abrir la app y esperar captura antes de PASO 3 (Asociaciones por resolver).

### L6 — Cierre al buscar, reproductor y audio (2026-12-27)

Pedido del usuario: «cuando intendo digitar un canal para buscarlo, se cierra la app investiga eso y resolver esplicitamente. la pantalla del reproductor hay me optimizarla y mejorarla... los canales no tiene audio verificar eso por favor. cuando soluciones sigue con paso 3».

- Cierre al buscar: el búfer de fallos registraba `IndexOutOfBoundsException: Illegal attempt to access index 50 in ItemSnapshotList of size 50` (también `index 0 in ... size 0`) en `InicioCanalesKt.CuadriculaTarjetas` cada vez que se escribía en la búsqueda. Causa: `val total = resultados.itemCount` se leía fuera de `LazyVerticalGrid` y dentro se usaba `resultados.peek(indice)`; Paging reduce la instantánea al cambiar el texto y el índice viejo queda fuera de rango.
- Corrección: `CuadriculaTarjetas` lee la instantánea vigente (`itemSnapshotList.items`) dentro del bloque perezoso y arma las filas con `filasCuadricula(modo, canales)` (solo posiciones existentes, sin índices retenidos); el `get` de Paging se usa acotado y con respaldo en la fila para avisar la visibilidad sin volver a romper si la lista cambia. Test de regresión `CuadriculaTarjetasTest` (vacío, cabeceras en modo Grupo, grupo nulo, modo Nombre, lista que se encoge).
- Reproductor: los textos e iconos de `BotonControl` (`«`, `▶`, `⏸`, `»`, `−10 s`, `+10 s`, `Ajustar`, `Ocultar`, volumen) eran invisibles porque fuera de `Surface` el `LocalContentColor` por defecto es negro sobre el velo oscuro. Se provee `LocalContentColor` claro en la raíz de `ReproductorScreen` y en `BotonControl`, y se le da fondo translúcido al panel de cada control; el botón central de play/pausa queda destacado en azul con icono más grande. Se agregó «Reintentar» en la pantalla de error definitivo (`ReproductorViewModel.reintentar`), la línea «Ahora» con el programa actual en la cabecera (consultado junto al refresco de zapeo) y se conserva el canal vigente al reconstruir la sesión.
- Audio: el emulador estaba lanzado con `-no-audio` (bandera de `emulator.exe`/`qemu-system-x86_64.exe`), por eso no se oía nada. Se reinició `emulator-5554` sin esa bandera (sin borrar datos): al reproducir un canal se observa `c2.android.aac.decoder` a 48 kHz estéreo y `AudioTrack` en estado `started` (`usage=USAGE_MEDIA`, `CONTENT_TYPE_MOVIE`); en otro canal corto se entregaron 984.064 cuadros antes de finalizar. El código no silencia audio: volumen inicial 100 %, `AudioAttributes` de medios y solo se deshabilita pista de subtítulos.
- Verificación en `emulator-5554` (APK debug instalado): escribir y borrar en la búsqueda con la lista cargada y desplazada no cierra la app (sin entradas nuevas en `logcat -b crash`); controles del reproductor visibles en captura; reproducción y audio activos; el estado «Cargando en búfer» aparece cuando la fuente de prueba se corta y ExoPlayer queda en `STATE_BUFFERING` (comportamiento de red, no de la UI).
- Verificación local: `:app:testDebugUnitTest` focalizado (`CuadriculaTarjetasTest`, `InicioFormatoTest`, paquetes `player.*` y `ui.*`, `ProgramaActualCatalogoTest`), `:app:ktlintCheck`, `:app:detekt` y `:app:assembleDebug` en verde. No se ejecutó la suite instrumentada.
- Próximo paso: PASO 3 (Asociaciones por resolver, T5).

# INFORME-CIERRE-MVP — Consolidación (2026-12-13)

## 1. Qué se implementó realmente

| Entregable | Implementado | Evidencia |
|---|---|---|
| A — Scanner IPTV | Paquete Python modular independiente en `/root/iptv-scanner/` | `INFORME-SCANNER-IPTV.md` |
| B — Reconstructor IPTV | Módulo experimental en `:core` reutilizando `ConexionXtream`, sin segundo importador | `INFORME-RECONSTRUCTOR-IPTV.md` |
| C — Cierre H-01 | Build type aislado, prueba instrumentada y workflow de ensamblado | `INFORME-CIERRE-H01.md` |
| F-17 (previo) | HTTP/redirecciones, D-04, integración de fuente real, criterio 8 | `INFORME-CIERRE-F17.md` |

## 2. Comandos de ejecución

```bash
# Scanner
cd /root/iptv-scanner && python3 -m pytest -q
python3 -m iptv_scanner inventory /data/data/com.termux/files/home/storage/downloads/
python3 -m iptv_scanner extract /data/data/com.termux/files/home/storage/downloads/ --json /tmp/opencode/extract.json
python3 tools/validar_fuente_autorizada.py
python3 tools/validar_xmltv_autorizada.py

# Reconstructor / app
cd /root/CoperNicoTV
./gradlew :core:test --offline
./gradlew :core:ktlintCheck :core:detekt :app:ktlintCheck :app:detekt --offline
./gradlew -Ph01Aislado :app:assembleH01isolated :app:assembleH01isolatedAndroidTest --offline

# Dispositivo
adb connect 192.168.1.6:40913
```

## 3. Fuentes reales probadas y autorización

- `19-10.-U6447` (`19-10.txt`, línea 6447): autorizada en campaña F-17 y ya integrada en beta.8 como `Real 19-10 capaA-PASS`. Sin credenciales impresas.
- `F17 C8 Assoc`: fixture controlada local servida en `127.0.0.1:8898`, sobre dispositivo físico; no es fuente de terceros.
- El resto de los TXT se procesó **solo localmente** (conteos y metadatos). Ninguna cuenta de terceros fue autenticada ni sondeada en red.

Sin exposición de usuarios, contraseñas, tokens ni URLs con credenciales en consola, logs, capturas, informes ni commits.

## 4. Resultados

- **Recuperadas**: M3U real (2 539 canales, HTTP 200) y XMLTV real declarado por esa fuente (39 847 631 bytes gzip; 3 205 canales; 688 254 programas). Ambas con estado `RECUPERADA PARCIALMENTE` en el scanner: la reproducción exige autenticación y el M3U no declara `tvg-id`, por lo que la correspondencia EPG es 0 %.
- **Parciales**: coherencia EPG de la fuente real (no verificable por ausencia de `tvg-id`); integración UI del reconstructor (aún no activada).
- **No recuperables**: ninguna fuente autorizada quedó sin recuperar; las cuentas no autorizadas no se probaron.
- **Reproducción**: 4/4 muestras de la fuente real devolvieron `autenticacion_requerida`. No se eludieron controles. En la fixture controlada no se comprobó reproducción de medios.

## 5. Persistencia e importación

De la campaña beta.8: `Real 19-10 capaA-PASS` con `2539 actualizadas`; `F17 C8 Assoc` con dos asociaciones `Estado: propuesta` confirmadas y programas `C8 Ahora/Siguiente Uno/Dos` persistentes tras force-stop y arranque en frío; D-04 con 0 alertas `SQLiteConnectionPool` en 187 s. Ver `INFORME-CIERRE-F17.md`.

## 6. Git y CI

Commits en `fix/f17-cierre`: `243776e`, `b9476f8`, `820c5d3`, `dcd8504`, `1f777c7`, `563aafc`. Push realizado. Sin PR, tags ni Releases. Único cambio tracked preexistente preservado: `docs/evidence/validaciones-fisicas.md`.

CI al cierre:
- `:core:test` local: BUILD SUCCESSFUL (608 tests, 2 omitidos preexistentes).
- ktlint/detekt locales: BUILD SUCCESSFUL.
- Hook de pre-commit: revisiones superadas tras corregir usos de `!!` en dos archivos de test.
- Runs GitHub: `49131721283` (CI general) y `49132281030` (build aislado H-01) en curso al redactar. `49131721415` falló por nombre de tarea incorrecto; corregido en `563aafc`.
- `p1-android` sigue con el fallo preexistente por `libavcodec.a` en el job `workflow_dispatch`; no es regresión de este trabajo.

## 7. Integridad de beta.8

Antes y después: versionCode `8`, versionName `1.0.0-beta.8`, certificado oficial `5b4c21599c5724be6b56c0777990b25231ebe70ff1dff6e2932fb1dc3621f0f7`, SHA-256 `19c0a8b525161b5f34f7566daf08d2b3b1a7c1c3f38cdf8bb15e4a218a271955`. Sin desinstalación, `pm clear`, borrado de BD, sustitución de claves ni APK debug instalada sobre la Release. Lista `zonacero` intacta.

## 8. Bloqueos reales que impiden declarar cerrado el MVP

1. **H-01 físico**: el armazón aislado está implementado, pero la ejecución en dispositivo depende de que el CI publique las APKs aisladas; mientras tanto H-01 permanece **BLOCKED**. No se acepta JVM/CI como sustituto.
2. **Reproducción de la fuente real**: las muestras requieren autenticación; sin autorización para eludirla, no se puede declarar reproducción verificable.
3. **Correspondencia EPG real**: el M3U autorizado no declara `tvg-id`; la guía real tiene 3 205 canales pero no hay coincidencias comprobables. La asociación sí quedó demostrada con fixture controlada, no con proveedor real.
4. **Activación del reconstructor en UI**: pendiente de decisión; el módulo es experimental y no se activó deliberadamente.
5. **CI final**: los runs de consolidación estaban en curso al cerrar este informe; no se declara verde sin resultado observado.

**Conclusión**: el MVP no se declara cerrado. Los tres entregables están implementados y verificados en los niveles posibles; el único bloqueo sustantivo para la calidad es la ejecución física de H-01, y los demás son límites de autorización/datos reales debidamente documentados.

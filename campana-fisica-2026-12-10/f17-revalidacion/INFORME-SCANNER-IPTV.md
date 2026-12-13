# INFORME-SCANNER-IPTV — Entregable A (2026-12-13)

## Estado: IMPLEMENTADO · PROBADO AUTOMÁTICAMENTE · PROBADO CON FUENTE REAL · PARCIAL

## 1. Ubicación y ejecución

Herramienta **independiente** de CoperNicoTV: `/root/iptv-scanner/`. No modifica el repositorio Android ni los TXT originales.

```bash
cd /root/iptv-scanner
python3 -m pytest -q
python3 -m iptv_scanner inventory /data/data/com.termux/files/home/storage/downloads/
python3 -m iptv_scanner extract /data/data/com.termux/files/home/storage/downloads/ --json /tmp/opencode/extract.json
python3 tools/validar_fuente_autorizada.py
python3 tools/validar_xmltv_autorizada.py
python3 -m iptv_scanner report /root/iptv-scanner/output-real
```

Entorno: Python 3.13.7; `requests`, `lxml`, `pytest` disponibles; DNS resuelto con `socket` (sin módulo `dns`).

## 2. Implementado

Módulos: `config.py` (política, timeouts, consentimiento), `models.py` (tipos y `FinalStatus`), `security.py` (redacción, permisos 0600, consent log), `ingest.py`, `extract.py`, `network.py`, `xtream.py`, `m3u.py` (streaming), `xmltv.py` (iterparse streaming + cobertura), `decode.py` (gzip/zlib), `playback.py` (muestras acotadas y concurrencia limitada), `export.py` y `cli.py`.

Formatos reconocidos: TXT desorganizado (bloques `╭…╰`, etiquetas `→`, codificaciones utf-8/latin-1/cp1252), M3U/M3U8 (archivo o URL), Xtream (`player_api.php`, `get.php`, `xmltv.php`), XMLTV, servidor/puerto/usuario/contraseña separados, directorios y registros duplicados o parciales. `github-recovery-codes.txt` se excluye por completo.

Seguridad: red por defecto desactivada; requiere consentimiento explícito por fuente y `--allow-network-auth`. Máximo 3 redirects, solo `http`/`https`, rechazo de credenciales en autoridad, TLS siempre verificado, sin reenvío de credenciales a otro host. Sin fuerza bruta, credential stuffing ni escaneo masivo. Salidas con secretos redactados.

## 3. Probado automáticamente

`python3 -m pytest -q` → **12 passed**. Cubre: detección de formatos, extracción de paneles y URLs, no fusión de credenciales entre registros con el mismo dominio, redacción, política de redirects, parser M3U (duplicados, sin URL, `url-tvg`), cobertura XMLTV y correspondencia `tvg-id`, clasificación de streams, matriz de estados finales, consentimiento opt-in y exportación sin secretos.

## 4. Probado con fuente real (autorizada)

Fuente: `19-10.-U6447` de `19-10.txt` (línea 6447), autorizada en la campaña F-17 y verificada en beta.8 como `Real 19-10 capaA-PASS`. Solo conteos y clasificaciones; sin credenciales impresas.

| Prueba | Resultado |
|---|---|
| Capa A HTTP | `http_200`, `audio/x-mpegurl; charset=utf-8` |
| M3U real | `#EXTM3U` sí; **2 539** entradas/canales; 0 duplicados; 0 sin URL; 1 guía declarada; **0 `tvg-id`**; utf-8 |
| Grupos | 1 |
| Muestras de reproducción | 4/4 `autenticacion_requerida` (las URLs de stream requieren credenciales); ningún formato verificado |
| Estado final M3U | **RECUPERADA PARCIALMENTE** |
| XMLTV declarado | `http://cdn.epg.one/epg.xml.gz` — 39 847 631 bytes, gzip descomprimido |
| XMLTV parseado | `root=True`, **3 205** canales, **688 254** programas, 0 programas huérfanos, 0 errores |
| Correspondencia `tvg-id` ↔ XMLTV | 0 (el M3U real no declara `tvg-id`); cobertura 0 % |

Evidencia: `/root/iptv-scanner/output-real/output/19-10-capaA-PASS/` (`lista.m3u`, `guia.xml`, `diagnostico.json`, `informe.html`, `manifiesto.json`, `xmltv-real.json`). Búsqueda de secretos en la evidencia: **sin coincidencias**.

## 5. Corpus local procesado

`inventory`: 15 617 registros (`url_list` 12 040, `panel` 3 563, `unknown` 12, `m3u` 1, `log` 1). `extract`: 7 211 candidatos únicos — 6 750 Xtream (`get.php`), 264 `xmltv.php`, 14 M3U; 8 573 duplicados descartados; 83 notas de correlación por dominio sin fusión de credenciales. Un candidato incompleto (bloque cabecera sin host) queda marcado como tal, no inventado.

## 6. Parcial / pendiente / bloqueado

- **Parcial**: no se obtuvo reproducción verificable de la fuente real (las muestras exigen autenticación; no se eludieron los controles). No se probaron cuentas de terceros.
- **Pendiente**: exportar la guía real al repositorio como fixture versionado (el XMLTV tiene 39 MB; se conserva solo el diagnóstico sanitizado).
- **Bloqueado**: ningún escenario de este entregable queda bloqueado por permisos; la autorización para fuentes adicionales no fue concedida y no se probaron.

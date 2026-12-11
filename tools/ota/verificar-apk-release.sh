#!/usr/bin/env bash
# Verificación de la APK Release de validación F-17.
#
# Reutiliza las comprobaciones de `.github/workflows/release.yml`: huella del
# certificado con apksigner, badging con aapt2, SHA-256 del archivo y tamaño.
# No imprime secretos: solo valores públicos del APK y del certificado.
set -euo pipefail

APK="${1:?Uso: verificar-apk-release.sh RUTA_APK}"
CERT_ESPERADO="${OTA_CERT_SHA256:?Falta OTA_CERT_SHA256}"
CODE_ESPERADO="${OTA_VERSION_CODE:?Falta OTA_VERSION_CODE}"
NAME_ESPERADO="${OTA_VERSION_NAME:?Falta OTA_VERSION_NAME}"

[ -f "${APK}" ] || { echo "No existe la APK: ${APK}" >&2; exit 1; }
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
[ -n "${SDK}" ] || { echo "Falta ANDROID_HOME/ANDROID_SDK_ROOT" >&2; exit 1; }
BUILD_TOOLS="$(ls -1d "${SDK}"/build-tools/* 2>/dev/null | sort -V | tail -1)"
[ -n "${BUILD_TOOLS}" ] || { echo "No hay build-tools en ${SDK}" >&2; exit 1; }

SALIDA_APKSIGNER="$(
  "${BUILD_TOOLS}/apksigner" verify --verbose --print-certs "${APK}" 2>&1 || true
)"
CERT_APK="$(
  printf '%s\n' "${SALIDA_APKSIGNER}" |
    sed -n 's/.*certificate SHA-256 digest: *//p' | head -1
)"
if ! [[ "${CERT_APK}" =~ ^[0-9a-fA-F]{64}$ ]]; then
  echo "No se pudo leer la huella del certificado del APK." >&2
  printf '%s\n' "${SALIDA_APKSIGNER}" >&2
  exit 1
fi
if [ "${CERT_APK}" != "${CERT_ESPERADO}" ]; then
  echo "La firma del APK (${CERT_APK}) no coincide con la oficial (${CERT_ESPERADO})." >&2
  exit 1
fi

SALIDA_BADGING="$("${BUILD_TOOLS}/aapt2" dump badging "${APK}" 2>&1 || true)"
PAQUETE="$(
  printf '%s\n' "${SALIDA_BADGING}" | sed -n "s/^package: name='\([^']*\)'.*/\1/p" | head -1
)"
CODE_APK="$(
  printf '%s\n' "${SALIDA_BADGING}" | sed -n "s/.*versionCode='\([0-9]\+\)'.*/\1/p" | head -1
)"
NAME_APK="$(
  printf '%s\n' "${SALIDA_BADGING}" | sed -n "s/.*versionName='\([^']*\)'.*/\1/p" | head -1
)"
MIN_SDK="$(
  printf '%s\n' "${SALIDA_BADGING}" |
    sed -n "s/^minSdkVersion:'\([0-9]\{1,\}\)'.*/\1/p; s/^sdkVersion:'\([0-9]\{1,\}\)'.*/\1/p" |
    head -1
)"
TARGET_SDK="$(
  printf '%s\n' "${SALIDA_BADGING}" | sed -n "s/^targetSdkVersion:'\([0-9]\{1,\}\)'.*/\1/p" | head -1
)"
ABIS="$(printf '%s\n' "${SALIDA_BADGING}" | sed -n 's/^native-code: //p' | head -1)"

[ "${PAQUETE}" = "com.copernicotv.app" ] || { echo "Package inesperado: ${PAQUETE}" >&2; exit 1; }
[ "${CODE_APK}" = "${CODE_ESPERADO}" ] || { echo "versionCode inesperado: ${CODE_APK}" >&2; exit 1; }
[ "${NAME_APK}" = "${NAME_ESPERADO}" ] || { echo "versionName inesperado: ${NAME_APK}" >&2; exit 1; }
[[ "${MIN_SDK}" =~ ^[0-9]+$ ]] || { echo "minSdk ilegible: ${MIN_SDK}" >&2; exit 1; }
[[ "${TARGET_SDK}" =~ ^[0-9]+$ ]] || { echo "targetSdk ilegible: ${TARGET_SDK}" >&2; exit 1; }

SHA256="$(sha256sum "${APK}" | cut -d' ' -f1)"
TAMANO="$(stat -c %s "${APK}")"
[ "${TAMANO}" -gt 0 ] && [ "${TAMANO}" -le 524288000 ] || { echo "Tamaño inválido: ${TAMANO}" >&2; exit 1; }

{
  echo "cert_sha256=${CERT_APK}"
  echo "package=${PAQUETE}"
  echo "version_code=${CODE_APK}"
  echo "version_name=${NAME_APK}"
  echo "min_sdk=${MIN_SDK}"
  echo "target_sdk=${TARGET_SDK}"
  echo "abis=${ABIS}"
  echo "sha256=${SHA256}"
  echo "size=${TAMANO}"
} >> "${GITHUB_OUTPUT:-/dev/null}"

echo "APK verificada: package=${PAQUETE} versionCode=${CODE_APK} versionName=${NAME_APK}"
echo "Certificado SHA-256: ${CERT_APK}"
echo "minSdk=${MIN_SDK} targetSdk=${TARGET_SDK} ABI=${ABIS:-sin native-code}"
echo "APK SHA-256: ${SHA256} (${TAMANO} bytes)"

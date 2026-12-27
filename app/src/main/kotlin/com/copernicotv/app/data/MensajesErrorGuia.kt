package com.copernicotv.app.data

/**
 * Traduce los códigos de error de la guía a mensajes claros en español.
 *
 * Los códigos son estables para diagnóstico; la UI nunca muestra el código
 * crudo ni la URL de la guía. Este objeto concentra el texto que ve el usuario
 * tanto en la pantalla de Guía como en la administración de fuentes.
 */
object MensajesErrorGuia {
    @Suppress("CyclomaticComplexMethod")
    fun mensaje(codigo: String): String =
        when (codigo) {
            "timeout" -> "El servidor de la guía no respondió a tiempo (tiempo agotado)."
            "sin_conexion" -> "No se pudo conectar con el servidor de la guía. Revise la conexión a internet."
            "dns_no_resuelto" -> "No se encontró el servidor de la guía (no se pudo resolver el nombre)."
            "conexion_rechazada" -> "El servidor de la guía rechazó la conexión."
            "http_4xx" -> "El servidor de la guía rechazó la solicitud (error HTTP 4xx). Revise que el enlace sea correcto."
            "http_5xx" -> "El servidor de la guía devolvió un error (HTTP 5xx). Intente más tarde."
            "bloqueo_http" -> "Android bloqueó la conexión sin cifrar. Use un enlace HTTPS para la guía."
            "esquema_no_admitido" -> "El enlace de la guía debe empezar por http o https."
            "sin_url" -> "La guía no tiene un enlace guardado. Edítela y escriba su dirección."
            "guia_vacia" -> "La guía descargada está vacía. Revise el enlace o intente más tarde."
            "sin_programas" -> "La guía no contiene programas. Revise que el enlace apunte al XMLTV correcto."
            "raiz_invalida" ->
                "El contenido descargado no es una guía XMLTV válida (falta la etiqueta <tv>). " +
                    "Revise que el enlace apunte al archivo XMLTV y no a una página web."
            "xml_malformado" -> "La guía tiene un error de formato (XML mal formado)."
            "eof_abrupto" -> "La guía llegó incompleta (la descarga se cortó antes de terminar)."
            "encoding_invalido" -> "La guía usa una codificación de texto no admitida."
            "lectura" -> "No se pudo leer la guía descargada."
            "configuracion" -> "No se pudo preparar el lector de la guía."
            "importacion_fallida" -> "No se pudo procesar la guía: el contenido está incompleto o no es XMLTV válido."
            "nombre_vacio" -> "Escriba un nombre para la guía."
            "url_requerida" -> "Escriba el enlace de la guía."
            "url_invalida" -> "El enlace de la guía no es válido."
            "indice_hmac_no_operativo" -> "La seguridad de la aplicación no está lista para guardar la guía."
            "no_encontrada" -> "La guía ya no existe."
            "guia_carga_fallida" -> "No se pudo leer la guía guardada. Intente de nuevo."
            "guia_asociacion_fallida" -> "No se pudo cambiar la asociación del canal. Intente de nuevo."
            else -> "La guía no se pudo procesar."
        }
}

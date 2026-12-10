package com.copernicotv.core.crypto

/**
 * Convención única de AAD para los valores cifrados que se copian entre tablas.
 *
 * Un BLOB sellado por `Conexion.url_lista_cifrada` se materializa en
 * `Lista.ubicacion_cifrada`, y el de `Conexion.url_guia_cifrada` en
 * `FuenteGuia.urlCifrada`. El AAD viaja con el BLOB: el lector debe probar los
 * AAD con los que ese dato pudo escribirse, sin reescribir ni perder URLs.
 * Las listas y guías manuales conservan su AAD histórico de destino.
 */
object AadsDatos {
    private const val TABLA_CONEXION = "Conexion"
    private const val TABLA_LISTA = "Lista"
    private const val TABLA_FUENTE_GUIA = "FuenteGuia"
    private const val COLUMNA_URL_LISTA = "url_lista_cifrada"
    private const val COLUMNA_URL_GUIA = "url_guia_cifrada"
    private const val COLUMNA_PASSWORD = "password_cifrada"
    private const val COLUMNA_UBICACION = "ubicacion_cifrada"
    private const val COLUMNA_URL_FUENTE_GUIA = "urlCifrada"

    val CONEXION_URL_LISTA: String = CifradoAes.aad(TABLA_CONEXION, COLUMNA_URL_LISTA)
    val CONEXION_URL_GUIA: String = CifradoAes.aad(TABLA_CONEXION, COLUMNA_URL_GUIA)
    val CONEXION_PASSWORD: String = CifradoAes.aad(TABLA_CONEXION, COLUMNA_PASSWORD)
    val LISTA_UBICACION: String = CifradoAes.aad(TABLA_LISTA, COLUMNA_UBICACION)
    val FUENTE_GUIA_URL: String = CifradoAes.aad(TABLA_FUENTE_GUIA, COLUMNA_URL_FUENTE_GUIA)

    /** AAD posibles de una `Lista.ubicacionCifrada`, en orden de escritura. */
    val LECTURA_UBICACION_LISTA: List<String> = listOf(CONEXION_URL_LISTA, LISTA_UBICACION)

    /** AAD posibles de una `FuenteGuia.urlCifrada`, en orden de escritura. */
    val LECTURA_URL_FUENTE_GUIA: List<String> = listOf(CONEXION_URL_GUIA, FUENTE_GUIA_URL)

    /** AAD canónico de una columna de la tabla `Conexion`. */
    fun deConexion(columna: String): String = CifradoAes.aad(TABLA_CONEXION, columna)
}

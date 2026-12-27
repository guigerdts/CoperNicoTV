package com.copernicotv.app

import com.copernicotv.app.crypto.AlmacenClaveDatos
import com.copernicotv.app.crypto.ClavesApp
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * Claves deterministas para pruebas JVM.
 *
 * En producción las claves viven en Android Keystore y no son exportables; en
 * pruebas se inyecta material fijo para poder verificar cifrado y HMAC.
 *
 * La clave HMAC solo existe si el test la crea explícitamente con
 * [crearClaveHmac]: así las pruebas de pérdida de clave (Q2) usan la misma
 * semántica que Keystore — [claveHmac] jamás genera una clave sustituta.
 */
class ClavesEnMemoria : ClavesApp {
    private val candadoAes = Any()

    @Volatile
    private var materialAes: SecretKey = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
    private val accesosAes = AtomicInteger(0)
    private val rotacionesAes = AtomicInteger(0)

    @Volatile
    private var aesPresente: Boolean = true

    /**
     * Raíz AES operativa. Igual que en Android Keystore, leerla cuando falta
     * materializa una raíz nueva: el material guardado no se reutiliza, así que
     * los sobres cifrados con la raíz perdida dejan de descifrar.
     */
    override val claveAes: SecretKey
        get() {
            accesosAes.incrementAndGet()
            synchronized(candadoAes) {
                if (!aesPresente) {
                    materialAes = SecretKeySpec(ByteArray(32) { (it * 7 + 0x5A).toByte() }, "AES")
                    aesPresente = true
                    rotacionesAes.incrementAndGet()
                }
                return materialAes
            }
        }

    override fun contieneClaveAes(): Boolean = aesPresente

    /** Lectura no operativa: no cuenta como acceso a la propiedad `claveAes`. */
    override fun claveAesExistente(): SecretKey? = if (aesPresente) materialAes else null

    /** Simula la pérdida de la raíz AES; solo pruebas. */
    fun borrarClaveAes() {
        aesPresente = false
    }

    /** Cantidad de lecturas de la propiedad operativa `claveAes`; solo pruebas. */
    fun accesosClaveAes(): Int = accesosAes.get()

    /** Cantidad de raíces AES nuevas materializadas tras la pérdida; solo pruebas. */
    fun rotacionesClaveAes(): Int = rotacionesAes.get()

    private val candado = Any()
    private val hmacPorGeneracion = mutableMapOf<Int, SecretKey>()
    private val creacionesPorGeneracion = mutableMapOf<Int, Int>()

    override fun contieneClaveHmac(generacion: Int): Boolean = synchronized(candado) { hmacPorGeneracion.containsKey(generacion) }

    override fun claveHmac(generacion: Int): SecretKey? = synchronized(candado) { hmacPorGeneracion[generacion] }

    override fun crearClaveHmac(generacion: Int): SecretKey =
        synchronized(candado) {
            hmacPorGeneracion.getOrPut(generacion) {
                creacionesPorGeneracion[generacion] = (creacionesPorGeneracion[generacion] ?: 0) + 1
                SecretKeySpec(ByteArray(32) { (it * 3 + generacion).toByte() }, "HmacSHA256")
            }
        }

    /**
     * Elimina la clave HMAC de una generación para simular su pérdida.
     *
     * Solo existe en el doble de pruebas: producción nunca expone una operación
     * para borrar claves.
     */
    fun borrarClaveHmac(generacion: Int) {
        synchronized(candado) { hmacPorGeneracion.remove(generacion) }
    }

    /** Cantidad de veces que se materializó una clave para [generacion]; solo pruebas. */
    fun creacionesHmac(generacion: Int): Int = synchronized(candado) { creacionesPorGeneracion[generacion] ?: 0 }
}

/**
 * Doble de `AlmacenClaveDatos` para pruebas JVM: sobre en memoria, sin
 * archivo ni Base64. Guarda copias para que el llamador no pueda mutar el
 * almacenamiento después de guardar.
 */
class AlmacenClaveDatosEnMemoria : AlmacenClaveDatos {
    var sobre: ByteArray? = null
    val guardados = AtomicInteger(0)

    override fun leer(): ByteArray? = sobre?.copyOf()

    override fun guardar(sobre: ByteArray) {
        this.sobre = sobre.copyOf()
        guardados.incrementAndGet()
    }
}

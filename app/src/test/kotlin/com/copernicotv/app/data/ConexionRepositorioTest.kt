package com.copernicotv.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.copernicotv.app.AlmacenClaveDatosEnMemoria
import com.copernicotv.app.ClavesEnMemoria
import com.copernicotv.app.crypto.ClavesDatos
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.core.conexion.FormatoSalidaXtream
import com.copernicotv.core.conexion.ProtocoloConexion
import com.copernicotv.core.conexion.TipoConexion
import com.copernicotv.core.crypto.AadsDatos
import com.copernicotv.core.crypto.CifradoAes
import com.copernicotv.core.crypto.ResultadoDescifrado
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * S4, S5 y S6: administración de conexiones sobre el esquema v5.
 *
 * Verifica lo que el contrato promete y una prueba de UI no puede ver: que la
 * conexión materialice una sola Fuente/Lista, que la edición conserve la misma
 * Lista (favoritos, historial, ocultos y asociaciones), que los secretos no
 * queden en claro en la base y que borrar el perfil borre sus BLOB.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConexionRepositorioTest {
    private lateinit var db: AppDatabase
    private val claves = ClavesEnMemoria()
    private val clavesDatos = ClavesDatos(claves, AlmacenClaveDatosEnMemoria())
    private val contexto: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun abrir() {
        contexto.deleteDatabase(NOMBRE_BD)
        db =
            Room
                .databaseBuilder(contexto, AppDatabase::class.java, NOMBRE_BD)
                .allowMainThreadQueries()
                .build()
    }

    @After
    fun cerrar() {
        runCatching { db.close() }
        contexto.deleteDatabase(NOMBRE_BD)
    }

    @Test
    fun `crea xtream y materializa fuente lista y guia`() {
        runBlocking {
            val resultado = repositorio().crearXtream(xtream("Casa"))
            val id = (resultado as ResultadoConexion.Creada).id

            val conexion = db.conexionDao().porId(id)
            assertNotNull(conexion)
            assertNotNull(conexion?.fuenteId)
            assertNotNull(conexion?.listaId)

            val conexionActual = checkNotNull(conexion)
            val fuente = db.fuenteDao().porId(checkNotNull(conexionActual.fuenteId))
            assertEquals("Casa", fuente?.nombre)

            val lista = db.listaDao().porId(checkNotNull(conexionActual.listaId))
            assertEquals("Casa", lista?.nombre)
            assertEquals("activa", lista?.estado)
            assertEquals("https", lista?.esquema)

            val guia = db.fuenteGuiaDao().porConexion(id)
            assertNotNull(guia)
            assertEquals("xtream", guia?.origen)
            assertEquals(id, guia?.conexionId)
        }
    }

    @Test
    fun `no guarda la contrasena ni la url de lista en claro`() {
        runBlocking {
            val resultado = repositorio().crearXtream(xtream("Casa"))
            val id = (resultado as ResultadoConexion.Creada).id

            val crudo = leerCrudo()
            assertFalse("La contraseña no debe aparecer en claro", crudo.contains(CONTRASENA))
            assertFalse("La URL de lista no debe aparecer en claro", crudo.contains("get.php"))
            assertFalse("El usuario viaja dentro de la URL cifrada", crudo.contains("get.php?username="))

            val detalle = repositorio().detalle(id)
            assertNotNull(detalle)
            val detalleActual = checkNotNull(detalle)
            assertTrue(detalleActual.passwordPresente)
            assertTrue(detalleActual.urlListaPresente)
            assertEquals("https://panel.example.com:8080/…", detalleActual.urlListaRedactada)
            assertFalse(checkNotNull(detalleActual.urlListaRedactada).contains(CONTRASENA))
        }
    }

    @Test
    fun `editar conserva la lista y no duplica el catalogo`() {
        runBlocking {
            val repositorio = repositorio()
            val creada = repositorio.crearXtream(xtream("Casa")) as ResultadoConexion.Creada
            val antes = db.conexionDao().porId(creada.id)

            val editada =
                repositorio.editarXtream(
                    creada.id,
                    xtream("Casa nueva", servidor = "otro.example.com"),
                )
            assertEquals(ResultadoConexion.Actualizada, editada)

            val despues = db.conexionDao().porId(creada.id)
            assertEquals(antes?.fuenteId, despues?.fuenteId)
            assertEquals(antes?.listaId, despues?.listaId)
            assertEquals(1, db.fuenteDao().contar())
            assertEquals(1, db.listaDao().contar())
            val despuesActual = checkNotNull(despues)
            assertEquals("Casa nueva", db.fuenteDao().porId(checkNotNull(despuesActual.fuenteId))?.nombre)
            assertEquals("otro.example.com", despues.servidor)
        }
    }

    @Test
    fun `editar sin contrasena conserva la guardada`() {
        runBlocking {
            val repositorio = repositorio()
            val creada = repositorio.crearXtream(xtream("Casa")) as ResultadoConexion.Creada

            val editada = repositorio.editarXtream(creada.id, xtream("Casa", contrasena = null))
            assertEquals(ResultadoConexion.Actualizada, editada)
            assertEquals(CONTRASENA, repositorio.datosXtream(creada.id)?.contrasena)
        }
    }

    @Test
    fun `rechaza un nombre de conexion duplicado`() {
        runBlocking {
            val repositorio = repositorio()
            repositorio.crearXtream(xtream("Casa"))

            val repetida = repositorio.crearXtream(xtream("Casa"))
            assertEquals(ResultadoConexion.Error(CodigosConexion.NOMBRE_DUPLICADO), repetida)
            assertEquals(1, db.conexionDao().contar())
        }
    }

    @Test
    fun `eliminar borra secretos materializacion y guia propia`() {
        runBlocking {
            val repositorio = repositorio()
            val creada = repositorio.crearXtream(xtream("Casa")) as ResultadoConexion.Creada

            assertEquals(ResultadoConexion.Eliminada, repositorio.eliminar(creada.id))

            assertEquals(0, db.conexionDao().contar())
            assertEquals(0, db.fuenteDao().contar())
            assertEquals(0, db.listaDao().contar())
            assertEquals(0, db.fuenteGuiaDao().contar())
            assertFalse(leerCrudo().contains(CONTRASENA))
        }
    }

    @Test
    fun `activar una conexion desactiva las demas y su lista`() {
        runBlocking {
            val repositorio = repositorio()
            val primera = repositorio.crearXtream(xtream("Casa")) as ResultadoConexion.Creada
            val segunda = repositorio.crearXtream(xtream("Playa", servidor = "playa.example.com")) as ResultadoConexion.Creada

            assertEquals(ResultadoConexion.Actualizada, repositorio.activar(segunda.id))

            val vistas = repositorio.observarTodas().first().associateBy { it.id }
            assertFalse(vistas.getValue(primera.id).activa)
            assertTrue(vistas.getValue(segunda.id).activa)

            val listas = db.listaDao().listar()
            assertEquals(1, listas.count { it.estado == "activa" })
            assertEquals(db.conexionDao().porId(segunda.id)?.listaId, listas.first { it.estado == "activa" }.id)
        }
    }

    @Test
    fun `desactivar la conexion activa activa otra lista`() {
        runBlocking {
            val repositorio = repositorio()
            repositorio.crearXtream(xtream("Casa"))
            val segunda = repositorio.crearXtream(xtream("Playa", servidor = "playa.example.com")) as ResultadoConexion.Creada

            assertEquals(ResultadoConexion.Actualizada, repositorio.desactivar(segunda.id))

            assertFalse(checkNotNull(db.conexionDao().porId(segunda.id)).activa)
            val activas = db.listaDao().listar().filter { it.estado == "activa" }
            assertEquals(1, activas.size)
            assertTrue(activas.single().id != db.conexionDao().porId(segunda.id)?.listaId)
        }
    }

    @Test
    fun `m3u redacta la url y conserva la guia declarada`() {
        runBlocking {
            val repositorio = repositorio()
            val creada =
                repositorio.crearM3U(
                    FormularioM3U(
                        nombre = "Lista",
                        urlLista = "https://lists.example.com/playlist.m3u8?token=secreto-123",
                        urlGuia = "https://lists.example.com/guia.xml",
                    ),
                ) as ResultadoConexion.Creada

            val detalle = repositorio.detalle(creada.id)
            assertEquals(TipoConexion.M3U, detalle?.tipo)
            assertEquals("https://lists.example.com/…", detalle?.urlListaRedactada)
            assertEquals("https://lists.example.com/…", detalle?.urlGuiaRedactada)
            assertFalse(checkNotNull(detalle?.urlListaRedactada).contains("secreto-123"))
            assertNotNull(db.fuenteGuiaDao().porConexion(creada.id))
            assertEquals("m3u", db.fuenteGuiaDao().porConexion(creada.id)?.origen)
            assertFalse(leerCrudo().contains("secreto-123"))
        }
    }

    @Test
    fun `editar M3U con campo de guia vacio conserva la fuente EPG`() {
        runBlocking {
            val repositorio = repositorio()
            val creada = repositorio.crearM3U(m3u("Lista", guia = GUIA)) as ResultadoConexion.Creada
            val antes = checkNotNull(db.fuenteGuiaDao().porConexion(creada.id))
            val urlAntes = descifrarGuia(checkNotNull(antes.urlCifrada))

            val editada = repositorio.editarM3U(creada.id, m3u("Lista", guia = null))
            assertEquals(ResultadoConexion.Actualizada, editada)

            val despues = db.fuenteGuiaDao().porConexion(creada.id)
            assertNotNull("La guía debe conservarse si el campo queda vacío", despues)
            assertEquals(antes.id, despues?.id)
            assertEquals(antes.conexionId, despues?.conexionId)
            assertEquals(antes.origen, despues?.origen)
            val despuesGuia = checkNotNull(despues)
            assertEquals(urlAntes, descifrarGuia(checkNotNull(despuesGuia.urlCifrada)))
        }
    }

    @Test
    fun `la lista materializada desde M3U se lee con el aad con el que se selló`() {
        runBlocking {
            val repositorio = repositorio()
            val creada = repositorio.crearM3U(m3u("Lista")) as ResultadoConexion.Creada
            val listaId = checkNotNull(db.conexionDao().porId(creada.id)?.listaId)
            val lista = checkNotNull(db.listaDao().porId(listaId))

            assertEquals(
                URL_LISTA,
                descifrarConAads(checkNotNull(lista.ubicacionCifrada), AadsDatos.LECTURA_UBICACION_LISTA),
            )
        }
    }

    @Test
    fun `editar M3U con nueva guia modifica la url sin cambiar la fila`() {
        runBlocking {
            val repositorio = repositorio()
            val creada = repositorio.crearM3U(m3u("Lista", guia = GUIA)) as ResultadoConexion.Creada
            val antes = checkNotNull(db.fuenteGuiaDao().porConexion(creada.id))

            assertEquals(ResultadoConexion.Actualizada, repositorio.editarM3U(creada.id, m3u("Lista", guia = GUIA_NUEVA)))

            val despues = checkNotNull(db.fuenteGuiaDao().porConexion(creada.id))
            assertEquals(antes.id, despues.id)
            assertEquals(antes.conexionId, despues.conexionId)
            assertEquals(GUIA_NUEVA, descifrarGuia(checkNotNull(despues.urlCifrada)))
        }
    }

    @Test
    fun `quitar guia de forma explicita elimina solo esa fuente EPG`() {
        runBlocking {
            val repositorio = repositorio()
            val creada = repositorio.crearM3U(m3u("Lista", guia = GUIA)) as ResultadoConexion.Creada

            assertEquals(
                ResultadoConexion.Actualizada,
                repositorio.editarM3U(creada.id, m3u("Lista", quitarGuia = true)),
            )

            assertEquals(0, db.fuenteGuiaDao().contar())
            assertEquals(1, db.fuenteDao().contar())
            assertEquals(1, db.listaDao().contar())
            assertNotNull(db.conexionDao().porId(creada.id)?.listaId)
        }
    }

    private fun repositorio(): ConexionRepositorio {
        val indice = IndiceHmacRepositorio(db, claves)
        return ConexionRepositorio(db, claves, clavesDatos, indice)
    }

    private fun m3u(
        nombre: String,
        urlLista: String = URL_LISTA,
        guia: String? = null,
        quitarGuia: Boolean = false,
    ): FormularioM3U =
        FormularioM3U(
            nombre = nombre,
            urlLista = urlLista,
            urlGuia = guia,
            quitarGuia = quitarGuia,
        )

    /** La URL se selló con el AAD de la columna de origen (Conexion). */
    private fun descifrarGuia(sobre: ByteArray): String = descifrarConAads(sobre, AadsDatos.LECTURA_URL_FUENTE_GUIA)

    private fun descifrarConAads(
        sobre: ByteArray,
        aads: List<String>,
    ): String {
        val resultado = CifradoAes.descifrarSobreConAads(claves.claveAes, clavesDatos.clave(), aads, sobre)
        return (resultado as ResultadoDescifrado.Ok).bytes.toString(Charsets.UTF_8)
    }

    private fun xtream(
        nombre: String,
        servidor: String = "panel.example.com",
        contrasena: String? = CONTRASENA,
    ): FormularioXtream =
        FormularioXtream(
            nombre = nombre,
            servidor = servidor,
            puerto = 8080,
            protocolo = ProtocoloConexion.HTTPS,
            usuario = "usuario-demo",
            contrasena = contrasena,
            formatoSalida = FormatoSalidaXtream.M3U8,
        )

    /**
     * Lee las columnas sensibles como bytes.
     *
     * Es la única forma de comprobar que el secreto no quedó en claro: `detalle`
     * ya lo redacta, así que una prueba sobre la API no probaría nada.
     */
    private fun leerCrudo(): String {
        val cursor =
            db.openHelper.readableDatabase.query(
                "SELECT nombre, servidor, usuario, CAST(passwordCifrada AS TEXT), " +
                    "CAST(urlListaCifrada AS TEXT), CAST(urlGuiaCifrada AS TEXT) FROM Conexion",
            )
        val texto = StringBuilder()
        cursor.use {
            while (it.moveToNext()) {
                for (columna in 0 until it.columnCount) {
                    texto.append(it.getString(columna) ?: "")
                    texto.append('|')
                }
            }
        }
        return texto.toString()
    }

    private companion object {
        const val NOMBRE_BD = "conexiones.db"
        const val CONTRASENA = "s3cr3t0-unica-9f"
        const val URL_LISTA = "https://lists.example.com/playlist.m3u8"
        const val GUIA = "https://lists.example.com/guia.xml"
        const val GUIA_NUEVA = "https://lists.example.com/guia-nueva.xml"
    }
}

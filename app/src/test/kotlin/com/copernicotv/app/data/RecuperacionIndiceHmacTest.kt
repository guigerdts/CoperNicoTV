package com.copernicotv.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.copernicotv.app.AlmacenClaveDatosEnMemoria
import com.copernicotv.app.ClavesEnMemoria
import com.copernicotv.app.crypto.ClavesApp
import com.copernicotv.app.crypto.ClavesDatos
import com.copernicotv.app.crypto.ClavesOperativas
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.entities.CanalEntity
import com.copernicotv.app.data.db.entities.FavoritoEntity
import com.copernicotv.app.data.db.entities.FuenteEntity
import com.copernicotv.app.data.db.entities.HistorialEntity
import com.copernicotv.app.data.db.entities.ListaEntity
import com.copernicotv.app.data.db.entities.OcultacionCanalEntity
import com.copernicotv.core.crypto.AadsDatos
import com.copernicotv.core.crypto.CifradoAes
import com.copernicotv.core.crypto.HmacUrl
import com.copernicotv.core.crypto.ResultadoDescifrado
import com.copernicotv.core.hmac.FaseIndiceHmac
import com.copernicotv.core.hmac.MotivoHmacPendiente
import com.copernicotv.core.identity.CampoUrl
import com.copernicotv.core.identity.CanonicalizadorUrl
import com.copernicotv.core.identity.ResultadoCanonizacion
import com.copernicotv.core.m3u.ImportadorM3U
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import javax.crypto.SecretKey

/**
 * Recuperación del índice HMAC (mejora #9, S1–S5).
 *
 * La pérdida real la declara la guardia de arranque; el diagnóstico y la
 * preparación de la recuperación son de solo lectura hasta la confirmación
 * explícita, y la reconstrucción nunca crea claves en silencio ni borra
 * filas o claves antiguas.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecuperacionIndiceHmacTest {
    private lateinit var db: AppDatabase
    private val contexto: Context = ApplicationProvider.getApplicationContext()
    private val claves = ClavesEnMemoria()
    private val almacen = AlmacenClaveDatosEnMemoria()
    private val operativas = ClavesOperativas()
    private lateinit var clavesDatos: ClavesDatos
    private lateinit var indice: IndiceHmacRepositorio
    private lateinit var guardia: GuardiaArranqueIndiceHmac
    private lateinit var actualizacion: ActualizacionRepositorio
    private lateinit var coordinador: CoordinadorRecuperacionHmac

    private val ahora: Instant = Instant.parse("2026-01-01T00:00:00Z")

    @Before
    fun abrir() {
        db =
            Room
                .inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        indice = IndiceHmacRepositorio(db, claves, operativas)
        guardia = GuardiaArranqueIndiceHmac(indice)
        conectar()
    }

    /**
     * Componen los servicios como en un proceso nuevo de la app.
     *
     * Tras perder la raíz AES la app real reinicia y `ClavesDatos` arranca sin
     * clave en memoria: el sobre viejo no desprotege con la raíz nueva y se
     * genera una clave de datos nueva. Volver a llamar aquí reproduce ese
     * reinicio sin arrastrar la clave cacheada.
     */
    private fun conectar() {
        clavesDatos = ClavesDatos(claves, almacen)
        val reconstructor =
            ReconstructorIndiceHmac(
                db,
                indice,
                claves,
                clavesDatos,
                operativas,
                ReconstruccionValorHmac(indice, claves, clavesDatos),
            )
        val diagnostico = DiagnosticoRecuperacionHmac(claves, almacen)
        actualizacion = ActualizacionRepositorio(db, claves, clavesDatos, indice, contexto)
        coordinador =
            CoordinadorRecuperacionHmac(
                indice,
                reconstructor,
                diagnostico,
                claves,
                operativas,
                actualizacion,
            )
    }

    @After
    fun cerrar() {
        db.close()
    }

    @Test
    fun `la perdida detectada deja diagnostico de solo lectura sin crear claves`() =
        runBlocking {
            iniciarOperativo()
            val fuenteId = insertarFuente()
            insertarCanal(fuenteId, URL_CANAL)
            declararPerdida()
            val accesosAes = claves.accesosClaveAes()

            val situacion = coordinador.situacion(ahora)

            assertEquals(FaseIndiceHmac.RECUPERACION_PENDIENTE, situacion.estado.fase)
            assertTrue(situacion.diagnostico.aesPresente)
            assertEquals(EstadoClaveDatos.DESPROTEGIBLE, situacion.diagnostico.claveDatos)
            assertFalse(situacion.diagnostico.claveHmacActivaPresente)
            assertFalse(situacion.diagnostico.requiereReimportacion)
            assertEquals("el diagnóstico no toca la clave AES operativa", accesosAes, claves.accesosClaveAes())
            assertEquals("el diagnóstico no crea la clave objetivo", 0, claves.creacionesHmac(2))
            assertFalse(claves.contieneClaveHmac(2))
        }

    @Test
    fun `el diagnostico no invoca la clave AES operativa`() =
        runBlocking {
            iniciarOperativo()
            val fuenteId = insertarFuente()
            insertarCanal(fuenteId, URL_CANAL)
            declararPerdida()
            val soloLectura = DiagnosticoRecuperacionHmac(ClavesSinAesOperativa(claves), almacen)

            val diagnostico = soloLectura.diagnosticar(indice.estado(ahora))

            assertEquals(EstadoClaveDatos.DESPROTEGIBLE, diagnostico.claveDatos)
            assertFalse(diagnostico.requiereReimportacion)
        }

    @Test
    fun `sin confirmacion explicita no inicia la reconstruccion ni crea clave objetivo`() =
        runBlocking {
            iniciarOperativo()
            val fuenteId = insertarFuente()
            insertarCanal(fuenteId, URL_CANAL)
            declararPerdida()

            val resultado = coordinador.prepararRecuperacion(confirmado = false, ahora = ahora)

            assertTrue(resultado is ResultadoPreparacion.SinConfirmacion)
            assertEquals(FaseIndiceHmac.RECUPERACION_PENDIENTE, indice.estado(ahora).fase)
            assertEquals(0, claves.creacionesHmac(2))
            assertFalse(claves.contieneClaveHmac(2))
            assertEquals(0L, indice.estado(ahora).filasReconstruidas)
        }

    @Test
    fun `con confirmacion reconstruye en generacion nueva y deja el indice operativo`() =
        runBlocking {
            iniciarOperativo()
            val fuenteId = insertarFuente()
            val canalId = insertarCanal(fuenteId, URL_CANAL)
            val listaId = insertarLista(fuenteId, URL_LISTA)
            declararPerdida()
            val creacionesV1 = claves.creacionesHmac(1)

            val resultado = coordinador.prepararRecuperacion(confirmado = true, ahora = ahora)

            val estado = (resultado as ResultadoPreparacion.Completada).estado
            assertEquals(FaseIndiceHmac.OPERATIVO, estado.fase)
            assertEquals("hmac:v2", estado.versionActiva)
            assertTrue(claves.contieneClaveHmac(2))
            assertArrayEquals(sobreDe(2, CampoUrl.CANAL_URL_STREAM, URL_CANAL), hmacCanal(canalId))
            assertArrayEquals(sobreDe(2, CampoUrl.LISTA_UBICACION, URL_LISTA), hmacLista(listaId))
            // S5: ni filas ni claves se destruyen; la generación perdida no se regenera.
            assertTrue(db.canalDao().porId(canalId) != null)
            assertFalse(claves.contieneClaveHmac(1))
            assertEquals("la generación perdida no se recrea", creacionesV1, claves.creacionesHmac(1))
            assertEquals(0, indice.pendientes().size)
        }

    @Test
    fun `con filas irrecuperables queda bloqueado parcial sin borrar filas ni clave vieja`() =
        runBlocking {
            iniciarOperativo()
            val fuenteId = insertarFuente()
            val bueno = insertarCanal(fuenteId, URL_CANAL)
            val roto = insertarCanal(fuenteId, "$URL_CANAL?roto=1", cifrado = ByteArray(40) { 0x01 })
            // Clave de otra generación ya existente: la recuperación no debe eliminarla.
            claves.crearClaveHmac(3)
            declararPerdida()

            val resultado = coordinador.prepararRecuperacion(confirmado = true, ahora = ahora)

            val estado = (resultado as ResultadoPreparacion.Completada).estado
            assertEquals(FaseIndiceHmac.BLOQUEADO_PARCIAL, estado.fase)
            assertEquals("hmac:v2", estado.versionObjetivo)
            val situacion = coordinador.situacion(ahora)
            val pendiente = situacion.pendientes.single()
            assertEquals("Canal", pendiente.entidad)
            assertEquals(roto, pendiente.entidadId)
            assertEquals("urlStreamHmac", pendiente.columna)
            assertEquals(MotivoHmacPendiente.CIPHERTEXT_CORRUPTO, pendiente.motivo)
            assertTrue("la fila no reconstruible sigue en el catálogo", db.canalDao().porId(roto) != null)
            assertTrue("la fila reconstruida sigue en el catálogo", db.canalDao().porId(bueno) != null)
            assertTrue("la clave preexistente no se elimina", claves.contieneClaveHmac(3))
            assertArrayEquals(sobreDe(2, CampoUrl.CANAL_URL_STREAM, URL_CANAL), hmacCanal(bueno))
        }

    @Test
    fun `el reingreso de la ultima pendiente cierra la recuperacion en operativo`() =
        runBlocking {
            iniciarOperativo()
            val fuenteId = insertarFuente()
            insertarCanal(fuenteId, URL_CANAL)
            val roto = insertarCanal(fuenteId, "$URL_CANAL?roto=1", cifrado = ByteArray(40) { 0x01 })
            declararPerdida()
            coordinador.prepararRecuperacion(confirmado = true, ahora = ahora)
            val pendiente = indice.pendientes().single()

            val resultado = coordinador.reingresar(pendiente, "$URL_CANAL?reparada=1", ahora)

            val estado = (resultado as ResultadoReingreso.Ok).estado
            assertEquals(FaseIndiceHmac.OPERATIVO, estado.fase)
            assertEquals("hmac:v2", estado.versionActiva)
            assertEquals(0, indice.pendientes().size)
            assertArrayEquals(
                sobreDe(2, CampoUrl.CANAL_URL_STREAM, "$URL_CANAL?reparada=1"),
                hmacCanal(roto),
            )
        }

    @Test
    fun `si falta la raiz AES pide reimportar y no inicia ni crea claves`() =
        runBlocking {
            iniciarOperativo()
            val fuenteId = insertarFuente()
            insertarCanal(fuenteId, URL_CANAL)
            declararPerdida()
            claves.borrarClaveAes()

            val situacion = coordinador.situacion(ahora)

            assertFalse(situacion.diagnostico.aesPresente)
            assertEquals(EstadoClaveDatos.SIN_RAIZ_AES, situacion.diagnostico.claveDatos)
            assertTrue(situacion.diagnostico.requiereReimportacion)

            val resultado = coordinador.prepararRecuperacion(confirmado = true, ahora = ahora)

            assertTrue(resultado is ResultadoPreparacion.RequiereReimportacion)
            assertEquals(FaseIndiceHmac.RECUPERACION_PENDIENTE, indice.estado(ahora).fase)
            assertEquals(0, claves.creacionesHmac(2))
            assertFalse(claves.contieneClaveHmac(2))
        }

    @Test
    fun `un sobre de clave de datos que no desprotege pide reimportar sin reescribirlo`() =
        runBlocking {
            iniciarOperativo()
            val fuenteId = insertarFuente()
            insertarCanal(fuenteId, URL_CANAL)
            declararPerdida()
            val corrupto = requireNotNull(almacen.sobre).copyOf()
            corrupto[corrupto.lastIndex] = (corrupto.last().toInt() xor 0x01).toByte()
            almacen.sobre = corrupto
            val guardados = almacen.guardados.get()

            val situacion = coordinador.situacion(ahora)

            assertTrue(situacion.diagnostico.aesPresente)
            assertEquals(EstadoClaveDatos.SOBRE_NO_DESPROTEGIBLE, situacion.diagnostico.claveDatos)
            assertTrue(situacion.diagnostico.requiereReimportacion)
            assertEquals("el diagnóstico no reenvuelve ni guarda nada", guardados, almacen.guardados.get())

            val resultado = coordinador.prepararRecuperacion(confirmado = true, ahora = ahora)

            assertTrue(resultado is ResultadoPreparacion.RequiereReimportacion)
            assertEquals(FaseIndiceHmac.RECUPERACION_PENDIENTE, indice.estado(ahora).fase)
            assertEquals(0, claves.creacionesHmac(2))
        }

    @Test
    fun `sobre ausente pide reimportar`() =
        runBlocking {
            iniciarOperativo()
            val fuenteId = insertarFuente()
            insertarCanal(fuenteId, URL_CANAL)
            declararPerdida()
            almacen.sobre = null

            val situacion = coordinador.situacion(ahora)

            assertEquals(EstadoClaveDatos.SOBRE_AUSENTE, situacion.diagnostico.claveDatos)
            assertTrue(situacion.diagnostico.requiereReimportacion)
        }

    @Test
    fun `el drenaje de pendientes reingresa varias filas y cierra la recuperacion en operativo`() =
        runBlocking {
            iniciarOperativo()
            val fuenteId = insertarFuente()
            insertarCanal(fuenteId, URL_CANAL)
            val rotoA = insertarCanal(fuenteId, "$URL_CANAL?a=1", cifrado = ByteArray(40) { 0x01 })
            val rotoB = insertarCanal(fuenteId, "$URL_CANAL?b=1", cifrado = ByteArray(40) { 0x02 })
            declararPerdida()
            coordinador.prepararRecuperacion(confirmado = true, ahora = ahora)
            val pendientes = indice.pendientes()
            assertEquals(2, pendientes.size)

            val inexistente = ValorReingreso("Canal", 999_999L, "urlStreamHmac", URL_CANAL)
            val valores =
                listOf(inexistente) +
                    pendientes.map { pendiente ->
                        ValorReingreso(
                            pendiente.entidad,
                            pendiente.entidadId,
                            pendiente.columna,
                            "$URL_CANAL?reingreso=${pendiente.entidadId}",
                        )
                    }
            val resultado = coordinador.reingresarPendientes(valores, ahora)

            assertEquals(2, resultado.resueltos)
            assertEquals(1, resultado.rechazados.size)
            assertEquals("fila_desaparecida", resultado.rechazados.single().motivo)
            assertEquals(FaseIndiceHmac.OPERATIVO, resultado.estado.fase)
            assertEquals(0, indice.pendientes().size)
            assertArrayEquals(
                sobreDe(2, CampoUrl.CANAL_URL_STREAM, "$URL_CANAL?reingreso=$rotoA"),
                hmacCanal(rotoA),
            )
            assertArrayEquals(
                sobreDe(2, CampoUrl.CANAL_URL_STREAM, "$URL_CANAL?reingreso=$rotoB"),
                hmacCanal(rotoB),
            )
        }

    @Test
    fun `reimportar sin confirmacion no crea claves ni toca el catalogo tras perder AES`() =
        runBlocking {
            val escenario = prepararEscenarioAesPerdida()
            val hmacAntes = hmacCanal(escenario.canalUno)
            val sobreAntes = almacen.guardados.get()
            val creacionesV1 = claves.creacionesHmac(1)

            val resultado =
                coordinador.reimportarLista(
                    escenario.listaId,
                    TEXTO_UNO.byteInputStream(),
                    confirmado = false,
                    ahora,
                )

            val sinConfirmacion = resultado as ResultadoReimportacion.SinConfirmacion
            assertTrue(sinConfirmacion.diagnostico.requiereReimportacion)
            assertEquals(EstadoClaveDatos.SIN_RAIZ_AES, sinConfirmacion.diagnostico.claveDatos)
            assertEquals(FaseIndiceHmac.RECUPERACION_PENDIENTE, indice.estado(ahora).fase)
            assertFalse(claves.contieneClaveHmac(2))
            assertEquals(0, claves.creacionesHmac(2))
            assertEquals(0, claves.rotacionesClaveAes())
            assertEquals(sobreAntes, almacen.guardados.get())
            assertEquals(creacionesV1, claves.creacionesHmac(1))
            assertArrayEquals(hmacAntes, hmacCanal(escenario.canalUno))
        }

    @Test
    fun `reimportar con confirmacion tras perder AES conserva favoritos historial y ocultaciones`() =
        runBlocking {
            val escenario = prepararEscenarioAesPerdida()
            val creacionesV1 = claves.creacionesHmac(1)

            val resultado =
                coordinador.reimportarLista(
                    escenario.listaId,
                    TEXTO_UNO.byteInputStream(),
                    confirmado = true,
                    ahora,
                )

            val aplicada = resultado as ResultadoReimportacion.Aplicada
            assertEquals(2, aplicada.generacionObjetivo)
            assertEquals(FaseIndiceHmac.RECUPERACION_EN_CURSO, aplicada.estado.fase)
            assertEquals("hmac:v2", aplicada.estado.versionObjetivo)
            assertEquals(0, aplicada.resumen.nuevas)
            assertEquals(1, aplicada.resumen.actualizadas)
            assertTrue(claves.contieneClaveHmac(2))
            assertFalse(claves.contieneClaveHmac(1))
            assertEquals("la generación perdida no se recrea", creacionesV1, claves.creacionesHmac(1))
            assertEquals(1, claves.rotacionesClaveAes())

            val canales = db.canalDao().porFuente(escenario.fuenteId)
            assertEquals("ninguna fila de Canal se borra", 2, canales.size)
            val canalUno = requireNotNull(db.canalDao().porId(escenario.canalUno))
            assertArrayEquals(
                sobreDe(2, CampoUrl.CANAL_URL_STREAM, URL_UNO),
                canalUno.urlStreamHmac,
            )
            val descifrado =
                CifradoAes.descifrarSobre(
                    claves.claveAes,
                    clavesDatos.clave(),
                    CifradoAes.aad("Canal", "url_stream_cifrada"),
                    canalUno.urlStreamCifrada,
                )
            assertEquals(URL_UNO, (descifrado as ResultadoDescifrado.Ok).bytes.toString(Charsets.UTF_8))
            val canalDos = requireNotNull(db.canalDao().porId(escenario.canalDos))
            assertEquals(escenario.canalDos, canalDos.id)
            val viejoSinClave =
                CifradoAes.descifrarSobre(
                    claves.claveAes,
                    clavesDatos.clave(),
                    CifradoAes.aad("Canal", "url_stream_cifrada"),
                    canalDos.urlStreamCifrada,
                )
            assertTrue(
                "el Canal ausente de la reimportación conserva su contenido ilegible sin borrarse",
                viejoSinClave is ResultadoDescifrado.Fallo,
            )

            assertEquals(1, db.favoritoDao().existe(escenario.canalUno))
            assertEquals(1, db.ocultacionCanalDao().existe(escenario.canalUno))
            assertTrue(db.historialDao().porCanal(escenario.canalUno) != null)
            assertEquals(1, db.favoritoDao().contar())
            assertEquals(1, db.ocultacionCanalDao().contar())
        }

    @Test
    fun `reimportar con el indice operativo se rechaza sin crear claves`() =
        runBlocking {
            iniciarOperativo()
            val fuenteId = insertarFuente()
            val listaId = insertarLista(fuenteId, URL_LISTA)
            val canalId = insertarCanal(fuenteId, URL_CANAL)
            val hmacAntes = hmacCanal(canalId)

            val resultado =
                coordinador.reimportarLista(listaId, TEXTO_UNO.byteInputStream(), confirmado = true, ahora)

            assertTrue(resultado is ResultadoReimportacion.FaseInvalida)
            assertEquals(0, claves.creacionesHmac(2))
            assertEquals(0, claves.rotacionesClaveAes())
            assertArrayEquals(hmacAntes, hmacCanal(canalId))
        }

    /**
     * Escenario de pérdida total (uninstall/reinstall): índice operativo con
     * dos canales importados y estado de usuario, luego pérdida de la clave
     * HMAC y de la raíz AES, con un proceso nuevo de la app.
     */
    private suspend fun prepararEscenarioAesPerdida(): EscenarioAesPerdida {
        iniciarOperativo()
        val fuenteId = insertarFuente()
        val listaId = insertarLista(fuenteId, URL_LISTA)
        val raizV1 = requireNotNull(claves.claveHmac(1))
        val importado =
            ImportadorM3U.importar(
                texto = TEXTO_DOS,
                claveHmac = operativas.hmacOperativa(raizV1),
                generacionHmac = 1,
            )
        actualizacion.actualizarConImportado(listaId, importado)
        val canales = db.canalDao().porFuente(fuenteId)
        val canalUno = canales.single { it.tvgId == "uno" }.id
        val canalDos = canales.single { it.tvgId == "dos" }.id
        db.favoritoDao().insertar(FavoritoEntity(canalId = canalUno, creadoEn = ahora))
        db.historialDao().insertar(HistorialEntity(canalId = canalUno, fecha = ahora))
        db.ocultacionCanalDao().insertar(OcultacionCanalEntity(canalId = canalUno, creadoEn = ahora))
        declararPerdida()
        claves.borrarClaveAes()
        conectar()
        return EscenarioAesPerdida(fuenteId, listaId, canalUno, canalDos)
    }

    private data class EscenarioAesPerdida(
        val fuenteId: Long,
        val listaId: Long,
        val canalUno: Long,
        val canalDos: Long,
    )

    /** Instalación virgen: guardia inicializa v1 y la clave de datos tiene sobre. */
    private suspend fun iniciarOperativo() {
        assertEquals(GuardiaArranqueIndiceHmac.ResultadoArranque.Inicializado, guardia.evaluar(ahora))
        assertEquals(FaseIndiceHmac.OPERATIVO, indice.estado(ahora).fase)
        clavesDatos.clave()
    }

    /** Pérdida real de la clave HMAC con sobres persistidos. */
    private suspend fun declararPerdida() {
        claves.borrarClaveHmac(1)
        assertEquals(GuardiaArranqueIndiceHmac.ResultadoArranque.PerdidaDetectada, guardia.evaluar(ahora))
        assertEquals(FaseIndiceHmac.RECUPERACION_PENDIENTE, indice.estado(ahora).fase)
    }

    private suspend fun insertarFuente(): Long =
        db.fuenteDao().insertar(
            FuenteEntity(
                nombre = "Fuente de prueba",
                estado = "activa",
                usarIntervaloGlobal = true,
                creadoEn = ahora,
                actualizadoEn = ahora,
            ),
        )

    private suspend fun insertarLista(
        fuenteId: Long,
        url: String,
    ): Long =
        db.listaDao().insertar(
            ListaEntity(
                fuenteId = fuenteId,
                nombre = "Lista de prueba",
                ubicacionCifrada = cifrarConAad(AadsDatos.LISTA_UBICACION, url),
                ubicacionHmac = sobreDe(1, CampoUrl.LISTA_UBICACION, url),
                esquema = "m3u",
                orden = 0,
                estado = "activa",
                creadoEn = ahora,
                actualizadoEn = ahora,
            ),
        )

    private suspend fun insertarCanal(
        fuenteId: Long,
        url: String,
        sobre: ByteArray = sobreDe(1, CampoUrl.CANAL_URL_STREAM, url),
        cifrado: ByteArray = cifrar("Canal", "url_stream_cifrada", url),
    ): Long =
        db.canalDao().insertar(
            CanalEntity(
                fuenteId = fuenteId,
                nombre = "Canal de prueba",
                urlStreamCifrada = cifrado,
                urlStreamHmac = sobre,
                claveDerivable = true,
                creadoEn = ahora,
                actualizadoEn = ahora,
            ),
        )

    private fun sobreDe(
        generacion: Int,
        campo: CampoUrl,
        url: String,
        cv: Int = 1,
    ): ByteArray {
        // No crea claves: la raíz debe existir antes de sellar.
        val raiz = requireNotNull(claves.claveHmac(generacion)) { "falta la raíz HMAC v$generacion" }
        val canonica = CanonicalizadorUrl.canonizar(url, campo) as ResultadoCanonizacion.Ok
        return HmacUrl
            .calcularSobre(
                clave = operativas.hmacOperativa(raiz),
                generacion = generacion,
                campo = campo,
                clase = canonica.clase,
                urlCanonica = canonica.urlCanonica,
                versionCanonica = cv,
            ).toByteArray(Charsets.UTF_8)
    }

    private fun cifrar(
        tabla: String,
        columna: String,
        url: String,
    ): ByteArray = cifrarConAad(CifradoAes.aad(tabla, columna), url)

    private fun cifrarConAad(
        aad: String,
        url: String,
    ): ByteArray =
        CifradoAes.cifrar(
            claves.claveAes,
            aad,
            url.toByteArray(Charsets.UTF_8),
        )

    private suspend fun hmacCanal(id: Long): ByteArray = requireNotNull(db.canalDao().porId(id)?.urlStreamHmac)

    private suspend fun hmacLista(id: Long): ByteArray =
        db.reconstruccionHmacDao().loteListas(0, Long.MAX_VALUE, 10).first { it.id == id }.ubicacionHmac

    private companion object {
        const val URL_CANAL = "https://example.com/canal.m3u8"
        const val URL_LISTA = "https://example.com/lista.m3u"
        const val URL_UNO = "https://example.com/uno"
        const val URL_DOS = "https://example.com/dos"
        val TEXTO_UNO = "#EXTM3U\n#EXTINF:-1 tvg-id=\"uno\" group-title=\"G\",Uno\n$URL_UNO\n"
        val TEXTO_DOS =
            TEXTO_UNO + "#EXTINF:-1 tvg-id=\"dos\" group-title=\"G\",Dos\n$URL_DOS\n"
    }
}

/**
 * Claves cuya propiedad operativa `claveAes` falla al leerse: el diagnóstico
 * de solo lectura debe funcionar sin pasar por ella.
 */
private class ClavesSinAesOperativa(
    private val base: ClavesEnMemoria,
) : ClavesApp by base {
    override val claveAes: SecretKey
        get() = error("el diagnóstico no debe materializar la clave AES operativa")
}

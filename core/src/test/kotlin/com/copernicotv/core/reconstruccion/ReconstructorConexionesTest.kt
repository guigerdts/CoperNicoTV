package com.copernicotv.core.reconstruccion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReconstructorConexionesTest {
    private val panelA =
        """
        ╭─── CONEXION FICTICIA A ───
        ┋🧩 Panel → FICTICIO_A
        ┋⚙️ Protocolo → http
        ┋🌐 Servidor → panel-a.ejemplo.test
        ┋📶 Puerto → 8080
        ┋👤 Usuario → usuario_uno
        ┋🔐 Contraseña → clave_ficticia_uno
        ┋️ Formatos → m3u8
        ╰──────────────────────────
        """.trimIndent()

    private val panelB =
        """
        ╭─── CONEXION FICTICIA B ───
        ┋⚙️ Protocolo → https
        ┋🌐 Servidor → panel-b.ejemplo.test
        ┋📶 Puerto → 443
        ┋👤 Usuario → usuario_dos
        ┋🔐 Contraseña → clave_ficticia_dos
        ╰──────────────────────────
        """.trimIndent()

    @Test
    fun `detecta formatos sin confundir inventario con lista m3u`() {
        assertEquals(FormatoRegistro.PANEL, AnalizadorTxt.detectar(panelA))
        assertEquals(FormatoRegistro.URL, AnalizadorTxt.detectar("http://ejemplo.test/get.php?username=u&password=p"))
        assertEquals(FormatoRegistro.M3U, AnalizadorTxt.detectar("#EXTM3U\n#EXTINF:-1,Canal\nhttp://x/stream"))
        assertEquals(FormatoRegistro.XMLTV, AnalizadorTxt.detectar("<?xml?><tv><channel id='x'/></tv>"))
    }

    @Test
    fun `extrae bloques con procedencia por linea y registro`() {
        val registros = AnalizadorTxt.analizar(panelA + "\n" + panelB, "mezcla.txt")
        assertEquals(2, registros.size)
        assertEquals("mezcla.txt", registros.first().procedencia.archivo)
        assertTrue(registros.first().procedencia.linea >= 1)
        assertEquals(1, registros.first().procedencia.registro)
        assertEquals(2, registros[1].procedencia.registro)
    }

    @Test
    fun `reconstruye dos candidatos sin fusionar credenciales`() {
        val registros = AnalizadorTxt.analizar(panelA + "\n" + panelB, "mezcla.txt")
        val plan = ReconstructorConexiones.reconstruir(registros)
        assertEquals(2, plan.candidatos.size)
        assertTrue(plan.candidatos.all { it.completo })
        assertFalse(plan.candidatos[0].contrasena == plan.candidatos[1].contrasena)
        assertEquals("panel-a.ejemplo.test", plan.candidatos[0].servidor)
    }

    @Test
    fun `registros con el mismo servidor no fusionan credenciales`() {
        val segundo = panelA.replace("clave_ficticia_uno", "clave_ficticia_distinta")
        val registros = AnalizadorTxt.analizar(panelA + "\n" + segundo, "mezcla.txt")
        val plan = ReconstructorConexiones.reconstruir(registros)
        assertEquals(2, plan.candidatos.size)
        assertFalse(plan.candidatos[0].contrasena == plan.candidatos[1].contrasena)
        assertTrue(plan.correlaciones.any { "NO fusionadas" in it })
    }

    @Test
    fun `duplicados exactos se descartan con nota`() {
        val registros = AnalizadorTxt.analizar(panelA + "\n" + panelA, "mezcla.txt")
        val plan = ReconstructorConexiones.reconstruir(registros)
        assertEquals(1, plan.candidatos.size)
        assertEquals(1, plan.duplicados.size)
    }

    @Test
    fun `reconstruye desde url con parametros`() {
        val url = "http://panel.ejemplo.test:8080/get.php?username=usuario_url&password=clave_ficticia&type=m3u_plus&output=ts"
        val registros = AnalizadorTxt.analizar(url, "urls.txt")
        val plan = ReconstructorConexiones.reconstruir(registros)
        assertEquals(1, plan.candidatos.size)
        assertEquals("panel.ejemplo.test", plan.candidatos.first().servidor)
        assertEquals(8080, plan.candidatos.first().puerto)
        assertEquals("ts", plan.candidatos.first().formatoSalida.valor)
    }

    @Test
    fun `prepara fuente con urls reales y exige confirmacion`() {
        val registros = AnalizadorTxt.analizar(panelA, "mezcla.txt")
        val candidato = ReconstructorConexiones.reconstruir(registros).candidatos.single()
        val preparada = PreparadorImportable.preparar(candidato)
        assertTrue(preparada.requiereConfirmacion)
        assertTrue(preparada.errores.isEmpty())
        assertEquals(true, preparada.urlPlayerApi?.contains("player_api.php"))
        assertEquals(true, preparada.urlLista?.contains("get.php"))
        assertEquals(true, preparada.urlLista?.contains("output=m3u8"))
        assertEquals(true, preparada.urlGuia?.contains("xmltv.php"))
        assertFalse(preparada.toString().contains("clave_ficticia_uno"))
    }

    @Test
    fun `registro incompleto no produce candidato`() {
        val incompleto = "╭──╰\n┋🌐 Servidor → solo.ejemplo.test\n"
        val registros = AnalizadorTxt.analizar(incompleto, "incompleto.txt")
        val plan = ReconstructorConexiones.reconstruir(registros)
        assertTrue(plan.candidatos.isEmpty())
    }
}

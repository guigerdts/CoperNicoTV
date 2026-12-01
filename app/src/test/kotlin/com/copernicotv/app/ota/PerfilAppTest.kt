package com.copernicotv.app.ota

import androidx.test.core.app.ApplicationProvider
import com.copernicotv.app.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * P1 (beta.5): la versión instalada que muestra Ajustes sale del APK
 * compilado, no de un estado persistido ni de la versión disponible.
 *
 * La prueba fija la única fuente (`BuildConfig` a través de [PerfilApp]) para
 * que una futura actualización no pueda volver a mostrar una versión vieja
 * cacheada en DataStore, preferencias OTA o un manifiesto.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PerfilAppTest {
    @Test
    fun `la version instalada coincide con el apk compilado`() {
        val perfil = PerfilApp(ApplicationProvider.getApplicationContext())

        val version = perfil.versionInstalada()

        assertEquals(BuildConfig.VERSION_NAME, version.versionName)
        assertEquals(BuildConfig.VERSION_CODE.toLong(), version.versionCode)
    }
}

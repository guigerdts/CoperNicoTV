package com.copernicotv.app.di

import android.content.Context
import androidx.room.Room
import com.copernicotv.app.crypto.ClavesApp
import com.copernicotv.app.crypto.ClavesDatos
import com.copernicotv.app.crypto.ClavesKeystore
import com.copernicotv.app.data.BusquedaCatalogoRepositorio
import com.copernicotv.app.data.CargadorLogo
import com.copernicotv.app.data.IndiceHmacRepositorio
import com.copernicotv.app.data.SondaConexion
import com.copernicotv.app.data.TiemposHttp
import com.copernicotv.app.data.VerificacionCleartext
import com.copernicotv.app.data.cache.AlmacenCache
import com.copernicotv.app.data.cache.Descargador
import com.copernicotv.app.data.cache.DescargadorHttp
import com.copernicotv.app.data.cache.RepositorioCache
import com.copernicotv.app.data.db.AppDatabase
import com.copernicotv.app.data.db.Migraciones
import com.copernicotv.app.data.db.SembrarEstadoIndiceHmac
import com.copernicotv.app.data.db.dao.AparienciaDao
import com.copernicotv.app.data.db.dao.CacheM3UDao
import com.copernicotv.app.data.db.dao.CacheXmltvDao
import com.copernicotv.app.data.db.dao.CanalDao
import com.copernicotv.app.data.db.dao.ColeccionCanalDao
import com.copernicotv.app.data.db.dao.ColeccionDao
import com.copernicotv.app.data.db.dao.DetalleAusenciaDao
import com.copernicotv.app.data.db.dao.EstadoActualizacionDao
import com.copernicotv.app.data.db.dao.EstadoIndiceHmacDao
import com.copernicotv.app.data.db.dao.EvidenciaColisionDao
import com.copernicotv.app.data.db.dao.FavoritoDao
import com.copernicotv.app.data.db.dao.FuenteDao
import com.copernicotv.app.data.db.dao.GrupoDao
import com.copernicotv.app.data.db.dao.HistorialDao
import com.copernicotv.app.data.db.dao.HmacPendienteDao
import com.copernicotv.app.data.db.dao.ListaDao
import com.copernicotv.app.data.db.dao.ObservacionPendienteDao
import com.copernicotv.app.data.db.dao.OcultacionCanalDao
import com.copernicotv.app.data.db.dao.OcultacionGrupoDao
import com.copernicotv.app.data.db.dao.PerfilDao
import com.copernicotv.app.data.db.dao.ProgresoReproduccionDao
import com.copernicotv.app.data.db.dao.ReconstruccionHmacDao
import com.copernicotv.app.data.descargarLogoHttp
import com.copernicotv.app.data.descifrarUrlLogo
import com.copernicotv.app.data.politicaCleartextPermitida
import com.copernicotv.core.epg.PoliticaReintentoGuia
import com.copernicotv.core.identity.CaseFolder
import com.copernicotv.core.identity.CaseFolderCompleto
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

/** Grafo de la aplicación: base Room v1, DAOs y claves de Keystore. */
@Module
@InstallIn(SingletonComponent::class)
@Suppress("TooManyFunctions")
object AppModule {
    private const val DIRECTORIO_CACHE = "cache-transporte"

    @Provides
    @Singleton
    fun baseDeDatos(
        @ApplicationContext contexto: Context,
    ): AppDatabase =
        Room
            .databaseBuilder(contexto, AppDatabase::class.java, AppDatabase.NOMBRE)
            .addMigrations(
                Migraciones.MIGRACION_1_2,
                Migraciones.MIGRACION_2_3,
                Migraciones.MIGRACION_3_4,
                Migraciones.MIGRACION_4_5,
                Migraciones.MIGRACION_5_6,
            )
            .addCallback(SembrarEstadoIndiceHmac.callback())
            .build()

    @Provides
    fun tiemposHttp(): TiemposHttp = TiemposHttp()

    @Provides
    fun fuenteDao(db: AppDatabase): FuenteDao = db.fuenteDao()

    @Provides
    fun listaDao(db: AppDatabase): ListaDao = db.listaDao()

    @Provides
    fun grupoDao(db: AppDatabase): GrupoDao = db.grupoDao()

    @Provides
    fun canalDao(db: AppDatabase): CanalDao = db.canalDao()

    @Provides
    fun aparienciaDao(db: AppDatabase): AparienciaDao = db.aparienciaDao()

    @Provides
    fun detalleAusenciaDao(db: AppDatabase): DetalleAusenciaDao = db.detalleAusenciaDao()

    @Provides
    fun evidenciaColisionDao(db: AppDatabase): EvidenciaColisionDao = db.evidenciaColisionDao()

    @Provides
    fun observacionPendienteDao(db: AppDatabase): ObservacionPendienteDao = db.observacionPendienteDao()

    @Provides
    fun estadoActualizacionDao(db: AppDatabase): EstadoActualizacionDao = db.estadoActualizacionDao()

    @Provides
    fun coleccionDao(db: AppDatabase): ColeccionDao = db.coleccionDao()

    @Provides
    fun historialDao(db: AppDatabase): HistorialDao = db.historialDao()

    @Provides
    fun favoritoDao(db: AppDatabase): FavoritoDao = db.favoritoDao()

    @Provides
    fun progresoDao(db: AppDatabase): ProgresoReproduccionDao = db.progresoDao()

    @Provides
    fun ocultacionCanalDao(db: AppDatabase): OcultacionCanalDao = db.ocultacionCanalDao()

    @Provides
    fun ocultacionGrupoDao(db: AppDatabase): OcultacionGrupoDao = db.ocultacionGrupoDao()

    @Provides
    fun perfilDao(db: AppDatabase): PerfilDao = db.perfilDao()

    @Provides
    fun estadoIndiceHmacDao(db: AppDatabase): EstadoIndiceHmacDao = db.estadoIndiceHmacDao()

    @Provides
    fun hmacPendienteDao(db: AppDatabase): HmacPendienteDao = db.hmacPendienteDao()

    @Provides
    fun reconstruccionHmacDao(db: AppDatabase): ReconstruccionHmacDao = db.reconstruccionHmacDao()

    @Provides
    fun cacheM3UDao(db: AppDatabase): CacheM3UDao = db.cacheM3UDao()

    @Provides
    fun cacheXmltvDao(db: AppDatabase): CacheXmltvDao = db.cacheXmltvDao()

    @Provides
    @Singleton
    fun almacenCache(
        @ApplicationContext contexto: Context,
        claves: ClavesApp,
    ): AlmacenCache = AlmacenCache(File(contexto.filesDir, DIRECTORIO_CACHE), claves)

    @Provides
    @Singleton
    fun descargadorHttp(): Descargador = DescargadorHttp()

    /** E7-T7: la política real del sistema, inyectable por las pruebas. */
    @Provides
    @Singleton
    fun verificaCleartext(): VerificacionCleartext = VerificacionCleartext(::politicaCleartextPermitida)

    /** S7: reintento controlado de las guías EPG. */
    @Provides
    @Singleton
    fun politicaReintentoGuia(): PoliticaReintentoGuia = PoliticaReintentoGuia.PREDETERMINADA

    /**
     * S4: prueba de conexión. Se provee aquí porque sus dos dependencias tienen
     * valores por defecto y un constructor `@Inject` con todos los parámetros
     * por defecto choca con el constructor sin argumentos que genera Kotlin.
     */
    @Provides
    @Singleton
    fun sondaConexion(verificaCleartext: VerificacionCleartext): SondaConexion = SondaConexion(verificaCleartext = verificaCleartext)

    /** S4/S5: logos del catálogo descifrados y descargados bajo demanda. */
    @Provides
    @Singleton
    fun cargadorLogo(
        db: AppDatabase,
        claves: ClavesApp,
        clavesDatos: ClavesDatos,
    ): CargadorLogo =
        CargadorLogo(
            leerLogo = { canalId -> db.canalDao().logoCifrado(canalId) },
            descifrarUrl = { cifrado -> descifrarUrlLogo(cifrado, claves, clavesDatos) },
            descargar = { url -> descargarLogoHttp(url) },
        )

    @Provides
    @Singleton
    fun busquedaCatalogoRepositorio(
        db: AppDatabase,
        cargadorLogo: CargadorLogo,
    ): BusquedaCatalogoRepositorio = BusquedaCatalogoRepositorio(db, cargadorLogo)

    @Provides
    @Singleton
    fun repositorioCache(
        db: AppDatabase,
        almacen: AlmacenCache,
        descargador: Descargador,
        clavesDatos: ClavesDatos,
        indice: IndiceHmacRepositorio,
    ): RepositorioCache = RepositorioCache(db, almacen, descargador, clavesDatos, indice)

    /** Case folding completo conforme a Unicode 15.1.0 para la identidad. */
    @Provides
    @Singleton
    fun caseFolder(): CaseFolder = CaseFolderCompleto

    @Provides
    fun coleccionCanalDao(db: AppDatabase): ColeccionCanalDao = db.coleccionCanalDao()

    @Provides
    @Singleton
    fun claves(implementacion: ClavesKeystore): ClavesApp = implementacion
}

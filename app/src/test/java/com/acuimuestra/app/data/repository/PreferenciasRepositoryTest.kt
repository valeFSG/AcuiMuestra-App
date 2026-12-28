package com.acuimuestra.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import com.acuimuestra.app.data.model.Ubicacion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreferenciasRepositoryTest {

    private val dataStore = mockk<DataStore<Preferences>>()

    private fun repositorioCon(preferencias: Preferences): PreferenciasRepository {
        every { dataStore.data } returns flowOf(preferencias)
        return PreferenciasRepository(dataStore)
    }

    @Test
    fun sinPreferenciaGuardada_usaElTemaDelSistema() = runTest {
        assertEquals(ModoTema.SISTEMA, repositorioCon(emptyPreferences()).modoTema.first())
    }

    @Test
    fun leeElModoGuardado() = runTest {
        val preferencias = preferencesOf(PreferenciasRepository.CLAVE_MODO_TEMA to "OSCURO")
        assertEquals(ModoTema.OSCURO, repositorioCon(preferencias).modoTema.first())
    }

    @Test
    fun valorDesconocido_vuelveAlTemaDelSistema() = runTest {
        val preferencias = preferencesOf(PreferenciasRepository.CLAVE_MODO_TEMA to "AZUL")
        assertEquals(ModoTema.SISTEMA, repositorioCon(preferencias).modoTema.first())
    }

    @Test
    fun guardarModo_loEscribeEnDataStore() = runTest {
        val guardadas = mutableListOf<Preferences>()
        coEvery { dataStore.updateData(any()) } coAnswers {
            val transformar = firstArg<suspend (Preferences) -> Preferences>()
            transformar(emptyPreferences()).also { guardadas += it }
        }

        repositorioCon(emptyPreferences()).guardarModoTema(ModoTema.CLARO)

        assertEquals("CLARO", guardadas.single()[PreferenciasRepository.CLAVE_MODO_TEMA])
    }

    @Test
    fun siguiente_recorreLosTresModos() {
        assertEquals(ModoTema.CLARO, ModoTema.SISTEMA.siguiente())
        assertEquals(ModoTema.OSCURO, ModoTema.CLARO.siguiente())
        assertEquals(ModoTema.SISTEMA, ModoTema.OSCURO.siguiente())
    }

    @Test
    fun ultimaUbicacion_sinDatos_esNula() = runTest {
        assertNull(repositorioCon(emptyPreferences()).ultimaUbicacion())
        val incompleta = preferencesOf(PreferenciasRepository.CLAVE_CENTRO to 1L, PreferenciasRepository.CLAVE_TREN to 2L)
        assertNull(repositorioCon(incompleta).ultimaUbicacion())
        assertNull(repositorioCon(preferencesOf(PreferenciasRepository.CLAVE_CENTRO to 1L)).ultimaUbicacion())
    }

    @Test
    fun recordarUbicacion_laGuardaYLaLee() = runTest {
        val guardadas = mutableListOf<Preferences>()
        coEvery { dataStore.updateData(any()) } coAnswers {
            val transformar = firstArg<suspend (Preferences) -> Preferences>()
            transformar(emptyPreferences()).also { guardadas += it }
        }

        repositorioCon(emptyPreferences()).recordarUbicacion(Ubicacion(1, 2, 3))

        assertEquals(Ubicacion(1, 2, 3), repositorioCon(guardadas.single()).ultimaUbicacion())
    }

    @Test
    fun trabajador_seGuardaYSeLee() = runTest {
        assertNull(repositorioCon(emptyPreferences()).ultimoTrabajador())
        val guardadas = mutableListOf<Preferences>()
        coEvery { dataStore.updateData(any()) } coAnswers {
            val transformar = firstArg<suspend (Preferences) -> Preferences>()
            transformar(emptyPreferences()).also { guardadas += it }
        }
        repositorioCon(emptyPreferences()).recordarTrabajador("Valentina Santana")
        assertEquals("Valentina Santana", repositorioCon(guardadas.single()).ultimoTrabajador())
    }
}

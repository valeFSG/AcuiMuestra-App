package com.acuimuestra.app.viewmodel

import kotlinx.coroutines.Dispatchers
import com.acuimuestra.app.Datos
import com.acuimuestra.app.MainDispatcherRule
import com.acuimuestra.app.data.model.Centro
import com.acuimuestra.app.data.model.Usuario
import com.acuimuestra.app.data.remote.HoraRegistro
import com.acuimuestra.app.data.remote.RelojRed
import com.acuimuestra.app.data.repository.CatalogoRepository
import com.acuimuestra.app.data.repository.MuestraRepository
import com.acuimuestra.app.data.repository.UsuarioRepository
import com.acuimuestra.app.vision.Caja
import com.acuimuestra.app.vision.DetectorChoritosLocal
import com.acuimuestra.app.vision.FotoAnalizada
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RegistroReferenciaTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val foto = FotoAnalizada(
        1000, 1000,
        listOf(
            Caja(100f, 100f, 350f, 200f), Caja(500f, 100f, 800f, 200f),
            Caja(100f, 400f, 300f, 500f), Caja(500f, 400f, 750f, 500f),
            Caja(100f, 700f, 400f, 900f, grupo = 3)
        ),
        pxPorCmReferencia = 50.0,
        referencia = Caja(800f, 800f, 1000f, 1000f)
    )

    private fun crear(): RegistroViewModel {
        val catalogo = mockk<CatalogoRepository>()
        val usuarios = mockk<UsuarioRepository>()
        val reloj = mockk<RelojRed>()
        every { catalogo.centros() } returns flowOf(listOf(Centro(1, "Centro Ficticio Norte")))
        every { usuarios.usuarioActual } returns MutableStateFlow<Usuario?>(Datos.operador)
        every { usuarios.trabajador } returns MutableStateFlow("Valentina Santana")
        coEvery { reloj.ahora() } returns HoraRegistro(millis = 5_000, verificada = true)
        return RegistroViewModel(mockk<MuestraRepository> { every { cuelgasPatron() } returns flowOf(emptyList()) }, catalogo, usuarios, reloj, null, null, object : DetectorChoritosLocal {
            override suspend fun analizar(fotoUri: String) = foto
        }, calculo = Dispatchers.Main)
    }

    @Test
    fun conCuadradoDeReferencia_elCalibreSaleSolo() = runTest {
        val vm = crear()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.estado.collect {} }
        vm.onFotoChange("file:///a.jpg")
        val f = vm.estado.value.formulario

        assertEquals(7, f.conteoDetector)
        assertEquals(setOf(4), f.excluidas)
        val calibre = f.calibreFoto
        assertNotNull(calibre)
        assertEquals(4, calibre!!.medidos)
        assertEquals(listOf(50.0, 60.0, 40.0, 50.0), calibre.mediciones.map { it.largoMm })

        assertEquals("7", f.conteo)
        assertEquals(calibre.promedioMm.toString(), f.calibrePromedioMm)
        assertEquals(4, f.calibreAplicado!!.medidos)

        vm.tocarFotoCalibre(0.2f, 0.15f)
        assertEquals(setOf(0, 4), vm.estado.value.formulario.excluidas)
        assertEquals(3, vm.estado.value.formulario.calibreFoto!!.medidos)

        vm.tocarFotoCalibre(0.95f, 0.05f)
        assertEquals(1, vm.estado.value.formulario.puntosEscala.size)
        vm.limpiarEscala()
        assertTrue(vm.estado.value.formulario.puntosEscala.isEmpty())
        assertEquals(3, vm.estado.value.formulario.calibreFoto!!.medidos)
    }

    @Test
    fun tocarUnaMarca_laBorra() = runTest {
        val vm = crear()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.estado.collect {} }
        vm.agregarMarca(0.2f, 0.2f)
        vm.agregarMarca(0.6f, 0.6f)
        assertEquals(2, vm.estado.value.formulario.marcas.size)
        vm.agregarMarca(0.21f, 0.205f)
        assertEquals(listOf(Marca(0.6f, 0.6f)), vm.estado.value.formulario.marcas)
        vm.agregarMarca(0.65f, 0.6f)
        assertEquals(2, vm.estado.value.formulario.marcas.size)
    }
}

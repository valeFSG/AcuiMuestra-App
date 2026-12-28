package com.acuimuestra.app.viewmodel

import kotlinx.coroutines.Dispatchers
import com.acuimuestra.app.Datos
import com.acuimuestra.app.MainDispatcherRule
import com.acuimuestra.app.data.model.Centro
import com.acuimuestra.app.data.model.Linea
import com.acuimuestra.app.data.model.Muestra
import com.acuimuestra.app.data.model.Tren
import com.acuimuestra.app.data.model.Usuario
import com.acuimuestra.app.data.remote.HoraRegistro
import com.acuimuestra.app.data.remote.RelojRed
import com.acuimuestra.app.data.repository.CatalogoRepository
import com.acuimuestra.app.data.repository.MuestraRepository
import com.acuimuestra.app.data.repository.UsuarioRepository
import com.acuimuestra.app.vision.Caja
import com.acuimuestra.app.vision.DetectorChoritosLocal
import com.acuimuestra.app.vision.FotoAnalizada
import com.acuimuestra.app.vision.MedicionFoto
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RegistroCalibreTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val repositorio = mockk<MuestraRepository>()
    private val catalogo = mockk<CatalogoRepository>()
    private val usuarios = mockk<UsuarioRepository>()
    private val reloj = mockk<RelojRed>()
    private val sesion = MutableStateFlow<Usuario?>(Datos.operador)
    private val foto = FotoAnalizada(
        1000, 1000,
        listOf(
            Caja(100f, 100f, 350f, 200f), Caja(500f, 100f, 800f, 200f),
            Caja(100f, 400f, 300f, 500f), Caja(500f, 400f, 750f, 500f)
        )
    )
    private lateinit var viewModel: RegistroViewModel
    private val formulario get() = viewModel.estado.value.formulario

    @Before
    fun preparar() {
        every { catalogo.centros() } returns flowOf(listOf(Centro(1, "Centro Ficticio Norte")))
        every { catalogo.trenes(any()) } returns flowOf(listOf(Tren(1, 1, "Tren 1")))
        every { catalogo.lineas(any()) } returns flowOf(listOf(Linea(1, 1, "Línea 1")))
        every { usuarios.usuarioActual } returns sesion
        every { usuarios.trabajador } returns MutableStateFlow("Valentina Santana")
        coEvery { reloj.ahora() } returns HoraRegistro(millis = 5_000, verificada = true)
        coEvery { catalogo.resolver(any(), any(), any()) } returns com.acuimuestra.app.data.model.Ubicacion(1, 1, 1)
        coEvery { repositorio.datosPeso(any(), any()) } returns emptyList()
        every { repositorio.cuelgasPatron() } returns flowOf(emptyList())
        viewModel = RegistroViewModel(repositorio, catalogo, usuarios, reloj, null, null, object : DetectorChoritosLocal {
            override suspend fun analizar(fotoUri: String) = foto
        }, calculo = Dispatchers.Main)
        viewModel.onTallaCosechaChange(50)
    }

    private fun TestScope.observar() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
    }

    private fun conEscala() {
        viewModel.onFotoChange("file:///foto.jpg")
        viewModel.tocarFotoCalibre(0.1f, 0.5f)
        viewModel.tocarFotoCalibre(0.35f, 0.5f)
    }

    @Test
    fun conEscala_mideCadaChoritoYArmaRangos() = runTest {
        observar()
        conEscala()
        val c = formulario.calibreFoto!!
        assertEquals(listOf(50.0, 60.0, 40.0, 50.0), c.mediciones.map { it.largoMm })
        assertEquals(listOf(0, 1, 2, 1), c.distribucion)
        assertEquals(75, c.enTallaPct)
    }

    @Test
    fun cambiarTallaDeCosecha_recalculaEnTalla() = runTest {
        observar()
        conEscala()
        viewModel.usarCalibre()
        viewModel.onTallaCosechaChange(55)
        assertEquals(55, formulario.tallaCosechaMm)
        assertEquals(25, formulario.calibreFoto!!.enTallaPct)
        assertEquals(25, formulario.calibreAplicado!!.enTallaPct)
        viewModel.onTallaCosechaChange(500)
        assertEquals(ReglasRegistro.MAX_TALLA, formulario.tallaCosechaMm)
    }

    @Test
    fun tocarUnChorito_loQuitaYTocarloDeNuevo_loDevuelve() = runTest {
        observar()
        conEscala()
        viewModel.tocarFotoCalibre(0.2f, 0.45f)
        assertEquals(setOf(2), formulario.excluidas)
        assertEquals(3, formulario.calibreFoto!!.medidos)
        assertEquals(100, formulario.calibreFoto!!.enTallaPct)

        viewModel.tocarFotoCalibre(0.2f, 0.45f)
        assertTrue(formulario.excluidas.isEmpty())
        assertEquals(4, formulario.calibreFoto!!.medidos)
    }

    @Test
    fun tocarFueraDeLosChoritos_reiniciaLaEscala() = runTest {
        observar()
        conEscala()
        viewModel.tocarFotoCalibre(0.95f, 0.95f)
        assertEquals(1, formulario.puntosEscala.size)
        assertNull(formulario.calibreFoto)
    }

    @Test
    fun sinEscala_tocarUnChorito_poneUnPuntoDeEscala() = runTest {
        observar()
        viewModel.onFotoChange("file:///foto.jpg")
        viewModel.tocarFotoCalibre(0.2f, 0.15f)
        assertEquals(1, formulario.puntosEscala.size)
        assertTrue(formulario.excluidas.isEmpty())
    }

    @Test
    fun alternarChorito_fueraDeRangoOSinFoto_noHaceNada() = runTest {
        observar()
        viewModel.alternarChorito(0)
        assertTrue(formulario.excluidas.isEmpty())
        viewModel.onFotoChange("file:///foto.jpg")
        viewModel.alternarChorito(9)
        assertTrue(formulario.excluidas.isEmpty())
        viewModel.alternarChorito(1)
        assertEquals(setOf(1), formulario.excluidas)
        assertNull(formulario.calibreFoto)
    }

    @Test
    fun estimacionPorPeso_usaElPorcentajeEnTalla() = runTest {
        observar()
        conEscala()
        viewModel.usarCalibre()
        viewModel.onConteoChange("40")
        viewModel.onPesoChange("1000")
        assertEquals(40, formulario.estimacion!!.porKg)
        assertNull(formulario.estimacion!!.total)

        viewModel.onPesoTotalChange("250")
        val e = formulario.estimacion!!
        assertEquals(10_000, e.total)
        assertEquals(7_500, e.enTalla)
    }

    @Test
    fun pesoTotalInvalido_muestraError() = runTest {
        observar()
        viewModel.onConteoChange("4")
        viewModel.onPesoTotalChange("200000")
        viewModel.validarConteo()
        assertEquals("Debe ser menor o igual a 100000 kg", formulario.errores[CampoRegistro.PESO_TOTAL])
        viewModel.onPesoTotalChange("20")
        assertNull(formulario.errores[CampoRegistro.PESO_TOTAL])
    }

    @Test
    fun guardar_conCalibreAplicado_guardaLaMedicionCompleta() = runTest {
        observar()
        viewModel.seleccionarCentro(1)
        viewModel.onTrenChange("Tren 1")
        viewModel.onLineaChange("Línea 1")
        conEscala()
        viewModel.usarCalibre()
        viewModel.onConteoChange("4")
        viewModel.onPesoChange("1000")
        viewModel.onPesoTotalChange("12,5")
        viewModel.onUrgenteChange(false)
        val guardada = slot<Muestra>()
        coEvery { repositorio.guardar(capture(guardada)) } returns 1L

        viewModel.guardar()

        with(guardada.captured) {
            assertEquals(50.0, calibrePromedioMm!!, 0.0)
            assertEquals(40.0, calibreMinMm!!, 0.0)
            assertEquals(60.0, calibreMaxMm!!, 0.0)
            assertEquals(75, enTallaPct)
            assertEquals(12.5, pesoTotalKg!!, 0.0)
            assertEquals(4, MedicionFoto.decodificar(medicionFoto).size)
        }
    }

    @Test
    fun guardar_sinUsarCalibre_noGuardaMedicion() = runTest {
        observar()
        viewModel.seleccionarCentro(1)
        viewModel.onTrenChange("Tren 1")
        viewModel.onLineaChange("Línea 1")
        conEscala()
        viewModel.onConteoChange("4")
        viewModel.onUrgenteChange(true)
        val guardada = slot<Muestra>()
        coEvery { repositorio.guardar(capture(guardada)) } returns 1L

        viewModel.guardar()

        assertNotNull(formulario.calibreFoto)
        assertNull(guardada.captured.medicionFoto)
        assertNull(guardada.captured.enTallaPct)
    }

    @Test
    fun cambiarFoto_borraCalibreYExclusiones() = runTest {
        observar()
        conEscala()
        viewModel.usarCalibre()
        viewModel.tocarFotoCalibre(0.2f, 0.45f)
        viewModel.onFotoChange("file:///otra.jpg")
        assertTrue(formulario.excluidas.isEmpty())
        assertNull(formulario.calibreAplicado)
    }

    @Test
    fun distanciaElegida_cambiaLaMedida() = runTest {
        observar()
        conEscala()
        viewModel.onCmEscalaChange(10.0)
        assertEquals(10.0, formulario.cmEscala, 0.0)
        assertEquals(100.0, formulario.calibreFoto!!.mediciones.first().largoMm, 0.0)
        viewModel.onCmEscalaChange(500.0)
        assertEquals(RegistroViewModel.MAX_CM_ESCALA, formulario.cmEscala, 0.0)
        viewModel.onCmEscalaChange(0.0)
        assertEquals(RegistroViewModel.MIN_CM_ESCALA, formulario.cmEscala, 0.0)
        viewModel.onCmEscalaChange(5.0)
        viewModel.tocarFotoCalibre(0.2f, 0.45f)
        assertEquals(3, formulario.calibreFoto!!.medidos)
        viewModel.limpiarEscala()
        assertNull(formulario.calibreFoto)
    }
}

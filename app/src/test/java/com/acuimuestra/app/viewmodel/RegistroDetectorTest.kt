package com.acuimuestra.app.viewmodel

import kotlinx.coroutines.Dispatchers
import com.acuimuestra.app.Datos
import com.acuimuestra.app.MainDispatcherRule
import com.acuimuestra.app.data.model.Centro
import com.acuimuestra.app.data.model.Usuario
import com.acuimuestra.app.data.remote.RelojRed
import com.acuimuestra.app.data.repository.CatalogoRepository
import com.acuimuestra.app.data.repository.MuestraRepository
import com.acuimuestra.app.data.repository.UsuarioRepository
import com.acuimuestra.app.vision.Caja
import com.acuimuestra.app.vision.DetectorChoritosLocal
import com.acuimuestra.app.vision.FotoAnalizada
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RegistroDetectorTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val catalogo = mockk<CatalogoRepository>()
    private val usuarios = mockk<UsuarioRepository>()
    private val sesion = MutableStateFlow<Usuario?>(Datos.operador)
    private val fotoCuatro = FotoAnalizada(
        1000, 1000,
        listOf(
            Caja(100f, 100f, 350f, 200f), Caja(500f, 100f, 750f, 200f),
            Caja(100f, 400f, 350f, 500f), Caja(500f, 400f, 750f, 500f)
        )
    )
    private var respuesta: suspend (String) -> FotoAnalizada? = { fotoCuatro }
    private lateinit var viewModel: RegistroViewModel

    private val formulario get() = viewModel.estado.value.formulario

    @Before
    fun preparar() {
        every { catalogo.centros() } returns flowOf(listOf(Centro(1, "Centro Ficticio Norte")))
        every { usuarios.usuarioActual } returns sesion
        every { usuarios.trabajador } returns MutableStateFlow("Valentina Santana")
        viewModel = crear(object : DetectorChoritosLocal {
            override suspend fun analizar(fotoUri: String) = respuesta(fotoUri)
        })
        viewModel.onTallaCosechaChange(50)
    }

    private fun crear(detector: DetectorChoritosLocal?) = RegistroViewModel(
        mockk<MuestraRepository> { every { cuelgasPatron() } returns flowOf(emptyList()) }, catalogo, usuarios, mockk<RelojRed>(), null, null, detector, calculo = Dispatchers.Main
    )

    private fun TestScope.observar() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
    }

    @Test
    fun alCambiarLaFoto_detectaYPrecargaLasMarcas() = runTest {
        observar()
        viewModel.onFotoChange("file:///foto.jpg")

        assertFalse(formulario.detectando)
        assertEquals(4, formulario.conteoDetector)
        assertEquals(4, formulario.marcas.size)
        assertEquals(0.225f, formulario.marcas.first().x, 0.001f)
        assertEquals(0.15f, formulario.marcas.first().y, 0.001f)
    }

    @Test
    fun usarConteoDetector_llenaElConteo() = runTest {
        observar()
        viewModel.onFotoChange("file:///foto.jpg")
        viewModel.limpiarMarcas()

        viewModel.usarConteoDetector()

        assertEquals("4", formulario.conteo)
        assertEquals(4, formulario.conteoMarcado)
        assertEquals(4, formulario.marcas.size)
    }

    @Test
    fun usarConteoDetector_sinDeteccionOVacia_noHaceNada() = runTest {
        observar()
        viewModel.usarConteoDetector()
        assertEquals("", formulario.conteo)

        respuesta = { FotoAnalizada(100, 100, emptyList()) }
        viewModel.onFotoChange("file:///vacia.jpg")
        viewModel.usarConteoDetector()
        assertEquals("", formulario.conteo)
        assertEquals(0, formulario.conteoDetector)
    }

    @Test
    fun siElDetectorFallaOResponseNulo_quedaSinAnalisis() = runTest {
        observar()
        respuesta = { error("sin modelo") }
        viewModel.onFotoChange("file:///a.jpg")
        assertNull(formulario.fotoAnalizada)
        assertFalse(formulario.detectando)

        respuesta = { null }
        viewModel.onFotoChange("file:///b.jpg")
        assertNull(formulario.fotoAnalizada)
        assertTrue(formulario.marcas.isEmpty())
    }

    @Test
    fun sinDetector_noAnaliza() = runTest {
        viewModel = crear(null)
        observar()
        viewModel.onFotoChange("file:///foto.jpg")
        assertFalse(formulario.detectando)
        assertNull(formulario.fotoAnalizada)
    }

    @Test
    fun resultadoDeFotoAnterior_seDescarta() = runTest {
        observar()
        val pendiente = CompletableDeferred<FotoAnalizada?>()
        respuesta = { pendiente.await() }
        viewModel.onFotoChange("file:///vieja.jpg")
        assertTrue(formulario.detectando)

        respuesta = { null }
        viewModel.onFotoChange("file:///nueva.jpg")
        pendiente.complete(fotoCuatro)

        assertEquals("file:///nueva.jpg", formulario.fotoUri)
        assertNull(formulario.fotoAnalizada)
    }

    @Test
    fun mismaFotoOQuitarla_noVuelveADetectar() = runTest {
        observar()
        var llamadas = 0
        respuesta = { llamadas++; fotoCuatro }
        viewModel.onFotoChange("file:///foto.jpg")
        viewModel.onFotoChange("file:///foto.jpg")
        assertEquals(1, llamadas)

        viewModel.onFotoChange(null)
        assertEquals(1, llamadas)
        assertNull(formulario.fotoAnalizada)
    }

    @Test
    fun detectarDeNuevo_respetaLasMarcasDelOperador() = runTest {
        observar()
        viewModel.detectarDeNuevo()
        assertNull(formulario.fotoAnalizada)

        respuesta = { null }
        viewModel.onFotoChange("file:///foto.jpg")
        viewModel.agregarMarca(0.5f, 0.5f)
        respuesta = { fotoCuatro }
        viewModel.detectarDeNuevo()

        assertEquals(4, formulario.conteoDetector)
        assertEquals(1, formulario.marcas.size)
    }

    @Test
    fun detectarDeNuevo_mientrasDetecta_noRepite() = runTest {
        observar()
        val pendiente = CompletableDeferred<FotoAnalizada?>()
        var llamadas = 0
        respuesta = { llamadas++; pendiente.await() }
        viewModel.onFotoChange("file:///foto.jpg")
        viewModel.detectarDeNuevo()
        assertEquals(1, llamadas)
        pendiente.complete(fotoCuatro)
        assertEquals(4, formulario.conteoDetector)
    }

    @Test
    fun escalaConDosPuntos_calculaElCalibreYSeUsa() = runTest {
        observar()
        viewModel.onFotoChange("file:///foto.jpg")

        viewModel.agregarPuntoEscala(0.1f, 0.5f)
        assertNull(formulario.calibreFoto)
        viewModel.agregarPuntoEscala(0.35f, 0.5f)

        val calibre = formulario.calibreFoto
        assertNotNull(calibre)
        assertEquals(50.0, calibre!!.promedioMm, 0.01)
        assertEquals(100, calibre.enTallaPct)

        viewModel.usarCalibre()
        assertEquals("50.0", formulario.calibrePromedioMm)
    }

    @Test
    fun tercerPunto_reiniciaLaEscalaYLimpiar_borraTodo() = runTest {
        observar()
        viewModel.onFotoChange("file:///foto.jpg")
        viewModel.agregarPuntoEscala(0.1f, 0.5f)
        viewModel.agregarPuntoEscala(0.35f, 0.5f)
        viewModel.agregarPuntoEscala(2f, -1f)

        assertEquals(listOf(Marca(1f, 0f)), formulario.puntosEscala)
        assertNull(formulario.calibreFoto)

        viewModel.limpiarEscala()
        assertTrue(formulario.puntosEscala.isEmpty())
    }

    @Test
    fun escalaSinFotoOPuntosIguales_noCalcula() = runTest {
        observar()
        viewModel.agregarPuntoEscala(0.1f, 0.1f)
        viewModel.agregarPuntoEscala(0.4f, 0.1f)
        assertNull(formulario.calibreFoto)

        viewModel.onFotoChange("file:///foto.jpg")
        viewModel.agregarPuntoEscala(0.2f, 0.2f)
        viewModel.agregarPuntoEscala(0.2f, 0.2f)
        assertNull(formulario.calibreFoto)

        viewModel.usarCalibre()
        assertEquals("", formulario.calibrePromedioMm)
    }
}

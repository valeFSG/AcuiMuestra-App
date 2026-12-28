package com.acuimuestra.app.viewmodel

import com.acuimuestra.app.Datos
import com.acuimuestra.app.MainDispatcherRule
import com.acuimuestra.app.data.model.Centro
import com.acuimuestra.app.data.model.DatoPeso
import com.acuimuestra.app.data.model.Muestra
import com.acuimuestra.app.data.model.Ubicacion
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
import kotlinx.coroutines.Dispatchers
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
import java.util.Locale
import kotlin.math.pow

@OptIn(ExperimentalCoroutinesApi::class)
class RegistroJornadaTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val repositorio = mockk<MuestraRepository>()
    private val catalogo = mockk<CatalogoRepository>()
    private val usuarios = mockk<UsuarioRepository>()
    private val reloj = mockk<RelojRed>()
    private val sesion = MutableStateFlow<Usuario?>(Datos.operador)
    private var reloj_local = 100_000L
    private val foto = FotoAnalizada(
        1000, 1000,
        listOf(
            Caja(100f, 100f, 350f, 200f), Caja(500f, 100f, 800f, 200f),
            Caja(100f, 400f, 300f, 500f), Caja(500f, 400f, 750f, 500f),
            Caja(100f, 700f, 360f, 800f)
        )
    )
    private val guardadas = mutableListOf<Muestra>()
    private lateinit var viewModel: RegistroViewModel
    private val f get() = viewModel.estado.value.formulario

    @Before
    fun preparar() {
        every { catalogo.centros() } returns flowOf(listOf(Centro(1, "Centro Ficticio Norte")))
        every { usuarios.usuarioActual } returns sesion
        every { usuarios.trabajador } returns MutableStateFlow("Valentina Santana")
        coEvery { reloj.ahora() } returns HoraRegistro(millis = 5_000, verificada = true)
        coEvery { catalogo.resolver(any(), any(), any()) } returns Ubicacion(1, 1, 1)
        coEvery { repositorio.datosPeso(any(), any()) } returns emptyList()
        every { repositorio.cuelgasPatron() } returns flowOf(emptyList())
        val captura = slot<Muestra>()
        coEvery { repositorio.guardar(capture(captura)) } answers { guardadas += captura.captured; guardadas.size.toLong() }
        viewModel = crear()
    }

    private fun crear() = RegistroViewModel(
        repositorio, catalogo, usuarios, reloj, null, null,
        object : DetectorChoritosLocal {
            override suspend fun analizar(fotoUri: String) = foto
        },
        ahora = { reloj_local },
        calculo = Dispatchers.Main
    )

    private fun TestScope.observar() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
    }

    private fun ubicacion(linea: String = "py403") {
        viewModel.seleccionarCentro(1)
        viewModel.onTrenChange("PY")
        viewModel.onLineaChange(linea)
    }

    private fun conCalibre(uri: String) {
        viewModel.onFotoChange(uri)
        viewModel.tocarFotoCalibre(0.1f, 0.5f)
        viewModel.tocarFotoCalibre(0.35f, 0.5f)
    }

    @Test
    fun variasFotos_sumanConteoYCalibreYSeGuardan() = runTest {
        observar()
        ubicacion()
        conCalibre("file:///a.jpg")
        viewModel.usarConteoDetector()
        assertEquals("5", f.conteo)

        assertTrue(viewModel.agregarOtraFoto())
        assertEquals(1, f.partes.size)
        assertNull(f.fotoUri)
        assertEquals(5, f.conteoPartes)
        assertEquals(5, f.calibreAplicado!!.medidos)

        conCalibre("file:///b.jpg")
        assertEquals(5, f.calibreAplicado!!.medidos)
        viewModel.usarConteoDetector()
        assertEquals("10", f.conteo)
        viewModel.usarCalibre()
        assertEquals(10, f.calibreAplicado!!.medidos)

        reloj_local += 75_000
        viewModel.onUrgenteChange(false)
        viewModel.guardar()

        with(guardadas.single()) {
            assertEquals("file:///a.jpg", fotoUri)
            assertEquals("file:///b.jpg", fotosExtra)
            assertEquals(10, conteo)
            assertEquals(75, duracionSeg)
            assertEquals(5, MedicionFoto.decodificar(medicionFoto).size)
        }
    }

    @Test
    fun agregarOtraFoto_sinFotoNoHaceNadaYQuitarParteDeshace() = runTest {
        observar()
        assertFalse(viewModel.agregarOtraFoto())
        viewModel.quitarUltimaParte()
        assertTrue(f.partes.isEmpty())

        viewModel.onFotoChange("file:///a.jpg")
        viewModel.agregarOtraFoto()
        assertEquals(5, f.conteoPartes)
        viewModel.quitarUltimaParte()
        assertTrue(f.partes.isEmpty())
        assertNull(f.calibreAplicado)
    }

    @Test
    fun jornada_cuentaMuestrasPorLineaYPasaALaSiguiente() = runTest {
        observar()
        ubicacion()
        viewModel.onMetaChange(2)
        assertEquals(1, f.numeroEnLinea)

        repeat(2) { n ->
            viewModel.onFotoChange("file:///$n.jpg")
            viewModel.onConteoChange("40")
            viewModel.onUrgenteChange(false)
            viewModel.guardar()
            assertEquals(n + 1, f.muestrasEnLinea)
            if (n == 0) {
                assertFalse(f.lineaCompleta)
                viewModel.siguienteMuestra(otraLinea = false)
                assertEquals("py403", f.linea)
                assertEquals(2, f.numeroEnLinea)
                assertNull(f.fotoUri)
                assertNull(f.muestraGuardadaId)
            }
        }
        assertTrue(f.lineaCompleta)
        viewModel.siguienteMuestra(otraLinea = true)
        assertEquals("py404", f.linea)
        assertEquals("PY", f.tren)
        assertEquals(2, f.metaPorLinea)
        assertEquals(1, f.numeroEnLinea)

        viewModel.onFotoChange("file:///c.jpg")
        viewModel.onConteoChange("40")
        viewModel.onUrgenteChange(true)
        viewModel.guardar()
        assertEquals(1, f.muestrasEnLinea)
        assertEquals("py404", f.lineaContada)

        viewModel.onMetaChange(99)
        assertEquals(ReglasRegistro.MAX_META, f.metaPorLinea)
        viewModel.onMetaChange(0)
        assertEquals(1, f.metaPorLinea)
    }

    private fun texto(largos: List<Double>) = largos.joinToString(";") { String.format(Locale.US, "0.1,0.1,0.2,0.2,%.1f", it) }

    @Test
    fun pesoPorCalibre_seAprendeDeLasMuestrasPesadasYSeGuarda() = runTest {
        val datos = (0 until 6).map { i ->
            val largos = List(10) { 40.0 + i * 2 + it }
            DatoPeso(largos.sumOf { 0.0002 * it.pow(3.0) }, texto(largos), 10)
        }
        coEvery { repositorio.datosPeso(1, any()) } returns datos
        observar()
        ubicacion()
        assertNotNull(f.ajustePeso)
        assertEquals(6, f.ajustePeso!!.muestras)

        conCalibre("file:///a.jpg")
        viewModel.usarCalibre()
        viewModel.usarConteoDetector()
        val estimado = f.pesoEstimadoG!!
        val esperado = listOf(50.0, 60.0, 40.0, 50.0, 52.0).sumOf { 0.0002 * it.pow(3.0) }
        assertEquals(esperado, estimado, esperado * 0.05)
        assertNotNull(f.estimacion)

        viewModel.onPesoChange("1000")
        assertNull(f.pesoEstimadoG)
        viewModel.onPesoChange("")

        viewModel.onUrgenteChange(false)
        viewModel.guardar()
        assertEquals(estimado, guardadas.single().pesoEstimadoG!!, 0.0)

        viewModel.siguienteMuestra(otraLinea = false)
        assertNotNull(f.ajustePeso)
    }

    @Test
    fun errorAlResolverLaUbicacion_noGuarda() = runTest {
        coEvery { catalogo.resolver(any(), any(), any()) } throws IllegalStateException("db")
        observar()
        ubicacion()
        viewModel.onFotoChange("file:///a.jpg")
        viewModel.onConteoChange("10")
        viewModel.onUrgenteChange(false)
        viewModel.guardar()
        assertEquals("No se pudo guardar la muestra", f.errorGeneral)
        assertTrue(guardadas.isEmpty())
        assertEquals(0, f.muestrasEnLinea)
    }

    @Test
    fun centroEscrito_seCreaAlGuardarYSugerenciaLoElige() = runTest {
        coEvery { catalogo.idCentro("Camanchaca Huelmo") } returns 7L
        observar()
        viewModel.onCentroChange("Camanchaca Huelmo")
        assertNull(f.centroId)
        viewModel.onCentroChange("centro ficticio norte")
        assertEquals(1L, f.centroId)
        viewModel.onCentroChange("Camanchaca Huelmo")
        viewModel.onTrenChange("T1")
        viewModel.onLineaChange("L1")
        viewModel.onFotoChange("file:///a.jpg")
        viewModel.onUrgenteChange(false)
        viewModel.guardar()
        io.mockk.coVerify { catalogo.resolver(7L, "T1", "L1") }

        viewModel.siguienteMuestra(otraLinea = false)
        assertEquals("Camanchaca Huelmo", f.centroNombre)
        viewModel.seleccionarCentro(1, "Centro Ficticio Norte")
        assertEquals("Centro Ficticio Norte", f.centroNombre)
        viewModel.seleccionarCentro(1, "Centro Ficticio Norte")
        assertEquals(1L, f.centroId)
    }

    @Test
    fun alDetectar_llenaElConteoSolo() = runTest {
        observar()
        viewModel.onFotoChange("file:///a.jpg")
        assertEquals("5", f.conteo)
        assertEquals(5, f.conteoMarcado)
        viewModel.onConteoChange("7")
        viewModel.detectarDeNuevo()
        assertEquals("7", f.conteo)
    }

    @Test
    fun metodologia_pesoUnitarioDesprendimientoYDesviacionSeGuardan() = runTest {
        observar()
        ubicacion()
        conCalibre("file:///a.jpg")
        viewModel.usarCalibre()
        viewModel.onConteoChange("40")
        viewModel.onPesoChange("480")
        viewModel.onIndividuosChange("20")
        viewModel.onPesoIndividuosChange("250")
        viewModel.onSueltosChange("4")
        with(f.indicadores) {
            assertEquals(12.5, pesoUnitarioG!!, 0.001)
            assertEquals(500.0, pesoEstimadoMuestraG!!, 0.001)
            assertEquals(4, diferenciaPesoPct)
            assertEquals(10.0, desprendimientoPct!!, 0.001)
            assertTrue(pocosMedidos)
            assertFalse(pocosPesados)
        }
        assertTrue(viewModel.validarConteo())
        viewModel.onUrgenteChange(false)
        viewModel.guardar()
        with(guardadas.single()) {
            assertEquals(4, sueltos)
            assertEquals(20, individuosPesados)
            assertEquals(250.0, pesoIndividuosG!!, 0.001)
            assertNotNull(calibreDesvMm)
        }
    }

    @Test
    fun metodologia_validaSueltosEIndividuos() = runTest {
        observar()
        viewModel.onConteoChange("10")
        viewModel.onSueltosChange("11")
        viewModel.onPesoIndividuosChange("100")
        assertFalse(viewModel.validarConteo())
        assertEquals("No pueden ser más que el conteo (10)", f.errores[CampoRegistro.SUELTOS])
        assertEquals("¿Cuántos pesaste?", f.errores[CampoRegistro.INDIVIDUOS])
        viewModel.onSueltosChange("-1")
        assertEquals("No puede ser negativo", f.errores[CampoRegistro.SUELTOS])
        viewModel.onSueltosChange("x")
        assertEquals("Ingresa un número entero", f.errores[CampoRegistro.SUELTOS])
        viewModel.onIndividuosChange("x")
        assertEquals("Ingresa un número entero", f.errores[CampoRegistro.INDIVIDUOS])
        viewModel.onIndividuosChange("0")
        assertEquals("Debe ser mayor a 0", f.errores[CampoRegistro.INDIVIDUOS])
        viewModel.onIndividuosChange("501")
        assertEquals("Máximo 500", f.errores[CampoRegistro.INDIVIDUOS])
        viewModel.onPesoIndividuosChange("")
        viewModel.onIndividuosChange("5")
        assertFalse(viewModel.validarConteo())
        assertEquals("Escribe cuánto pesaron", f.errores[CampoRegistro.PESO_INDIVIDUOS])
        viewModel.onPesoIndividuosChange("60")
        viewModel.onSueltosChange("2")
        assertTrue(viewModel.validarConteo())
        assertTrue(f.indicadores.pocosPesados)
    }
}

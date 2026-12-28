package com.acuimuestra.app.viewmodel

import kotlinx.coroutines.Dispatchers
import com.acuimuestra.app.data.model.CuelgaPatronInfo
import com.acuimuestra.app.Datos
import com.acuimuestra.app.data.local.PosicionGps
import com.acuimuestra.app.data.local.ProveedorGps
import com.acuimuestra.app.MainDispatcherRule
import com.acuimuestra.app.data.model.Centro
import com.acuimuestra.app.data.model.Linea
import com.acuimuestra.app.data.model.Muestra
import com.acuimuestra.app.data.model.Tren
import com.acuimuestra.app.data.model.Ubicacion
import com.acuimuestra.app.data.model.Usuario
import com.acuimuestra.app.data.remote.HoraRegistro
import com.acuimuestra.app.data.remote.RelojRed
import com.acuimuestra.app.data.repository.CatalogoRepository
import com.acuimuestra.app.data.repository.MemoriaUbicacion
import com.acuimuestra.app.data.repository.MuestraRepository
import com.acuimuestra.app.data.repository.UsuarioRepository
import io.mockk.coEvery
import io.mockk.coVerify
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RegistroViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val muestraRepository = mockk<MuestraRepository>()
    private val catalogo = mockk<CatalogoRepository>()
    private val usuarios = mockk<UsuarioRepository>()
    private val reloj = mockk<RelojRed>()
    private val sesion = MutableStateFlow<Usuario?>(Datos.operador)
    private lateinit var viewModel: RegistroViewModel

    private val formulario get() = viewModel.estado.value.formulario

    @Before
    fun preparar() {
        every { catalogo.centros() } returns flowOf(listOf(Centro(1, "Centro Ficticio Norte"), Centro(2, "Centro Ficticio Sur")))
        every { catalogo.trenes(1) } returns flowOf(listOf(Tren(1, 1, "Tren 1")))
        every { catalogo.trenes(2) } returns flowOf(listOf(Tren(3, 2, "Tren 1")))
        every { catalogo.lineas(any()) } returns flowOf(listOf(Linea(1, 1, "Línea 1")))
        every { usuarios.usuarioActual } returns sesion
        every { usuarios.trabajador } returns MutableStateFlow("Valentina Santana")
        coEvery { reloj.ahora() } returns HoraRegistro(millis = 5_000, verificada = true)
        coEvery { muestraRepository.guardar(any()) } returns 9L
        coEvery { muestraRepository.datosPeso(any(), any()) } returns emptyList()
        every { muestraRepository.cuelgasPatron() } returns flowOf(emptyList())
        coEvery { catalogo.resolver(any(), any(), any()) } returns Ubicacion(1, 1, 1)
        coEvery { catalogo.nombres(any(), any()) } returns ("Tren 1" to "Línea 1")
        viewModel = RegistroViewModel(muestraRepository, catalogo, usuarios, reloj, calculo = Dispatchers.Main)
    }

    private fun TestScope.observar() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
    }

    private fun completarUbicacion() {
        viewModel.seleccionarCentro(1)
        viewModel.onTrenChange("Tren 1")
        viewModel.onLineaChange("Línea 1")
        viewModel.onFotoChange("file:///foto.jpg")
        viewModel.onUrgenteChange(false)
    }

    @Test
    fun ubicacionVacia_marcaLosCamposObligatorios() = runTest {
        observar()

        assertFalse(viewModel.validarUbicacion())

        val errores = formulario.errores
        assertEquals("Escribe el centro", errores[CampoRegistro.CENTRO])
        assertNull(errores[CampoRegistro.TREN])
        assertEquals("Escribe la línea", errores[CampoRegistro.LINEA])
    }

    @Test
    fun trenYLineaEscritos_seValidanYSeConservanAlCambiarCentro() = runTest {
        observar()

        completarUbicacion()
        assertTrue(viewModel.validarUbicacion())
        viewModel.onLineaChange("x".repeat(41))
        assertFalse(viewModel.validarUbicacion())
        assertEquals("Máximo 40 caracteres", formulario.errores[CampoRegistro.LINEA])
        viewModel.onLineaChange("py403")
        assertNull(formulario.errores[CampoRegistro.LINEA])

        viewModel.seleccionarCentro(2)
        viewModel.seleccionarCentro(2)

        assertEquals(2L, formulario.centroId)
        assertEquals("Tren 1", formulario.tren)
        assertEquals("py403", formulario.linea)
    }

    @Test
    fun tramo_validaObligatorioYMaximo() = runTest {
        observar()
        completarUbicacion()

        viewModel.onTramoChange("")
        viewModel.validarUbicacion()
        assertEquals("El tramo es obligatorio", formulario.errores[CampoRegistro.TRAMO])

        viewModel.onTramoChange("600")
        assertEquals("Debe ser menor o igual a 500", formulario.errores[CampoRegistro.TRAMO])

        viewModel.onTramoChange("30")
        assertNull(formulario.errores[CampoRegistro.TRAMO])
    }

    @Test
    fun fechaFutura_esInvalida() = runTest {
        observar()
        completarUbicacion()

        viewModel.onFechaHoraChange(System.currentTimeMillis() + 3_600_000)

        assertFalse(viewModel.validarUbicacion())
        assertEquals("La fecha no puede ser futura", formulario.errores[CampoRegistro.FECHA])
    }

    @Test
    fun conteo_seValidaYSeCorrigeEnVivo() = runTest {
        observar()

        viewModel.onConteoChange("0")
        assertNull("Sin intento previo no se muestra error", formulario.errores[CampoRegistro.CONTEO])

        assertFalse(viewModel.validarConteo())
        assertEquals("Debe ser mayor a 0", formulario.errores[CampoRegistro.CONTEO])

        viewModel.onConteoChange("abc")
        assertEquals("Ingresa un número entero", formulario.errores[CampoRegistro.CONTEO])

        viewModel.onConteoChange("200000")
        assertEquals("Debe ser menor o igual a 100000", formulario.errores[CampoRegistro.CONTEO])

        viewModel.onConteoChange("185")
        assertNull(formulario.errores[CampoRegistro.CONTEO])
    }

    @Test
    fun datosOpcionales_validanRangoYAceptanComa() = runTest {
        observar()
        viewModel.onConteoChange("185")
        viewModel.onCalibreChange("200")
        viewModel.onPesoChange("0")
        viewModel.onObservacionesChange("x".repeat(201))

        assertFalse(viewModel.validarConteo())
        assertEquals("Debe ser menor o igual a 150 mm", formulario.errores[CampoRegistro.CALIBRE])
        assertEquals("Ingresa un número válido mayor a 0", formulario.errores[CampoRegistro.PESO])
        assertEquals("Máximo 200 caracteres", formulario.errores[CampoRegistro.OBSERVACIONES])

        viewModel.onCalibreChange("42,5")
        viewModel.onPesoChange("150000")
        viewModel.onObservacionesChange("Línea con buena densidad")

        assertNull(formulario.errores[CampoRegistro.CALIBRE])
        assertEquals("Debe ser menor o igual a 100000 g", formulario.errores[CampoRegistro.PESO])
        assertNull(formulario.errores[CampoRegistro.OBSERVACIONES])
    }

    @Test
    fun guardar_conDatosValidos_guardaConHoraDeRed() = runTest {
        observar()
        completarUbicacion()
        viewModel.onTramoChange("30")
        viewModel.onConteoChange("185")
        viewModel.onObservacionesChange("  Sin daños  ")
        viewModel.onCalibreChange("42,5")
        viewModel.onPesoChange("1200")
        viewModel.agregarMarca(0.2f, 0.3f)
        viewModel.agregarMarca(0.5f, 0.5f)
        viewModel.usarConteoAsistido()
        viewModel.onConteoChange("185")
        val guardada = slot<Muestra>()
        coEvery { muestraRepository.guardar(capture(guardada)) } returns 9L

        viewModel.guardar()

        assertEquals(9L, formulario.muestraGuardadaId)
        assertEquals(5_000L, formulario.fechaGuardada)
        assertTrue(formulario.horaVerificada)
        assertFalse(formulario.guardando)
        with(guardada.captured) {
            assertEquals(185, conteo)
            assertEquals(30, tramoCm)
            assertEquals("Sin daños", observaciones)
            assertEquals(42.5, calibrePromedioMm!!, 0.0)
            assertEquals(1200.0, pesoGramos!!, 0.0)
            assertEquals(Datos.operador.id, operadorId)
            assertEquals(5_000L, fechaHora)
            assertEquals("file:///foto.jpg", fotoUri)
            assertEquals(2, conteoMarcado)
        }
    }

    @Test
    fun guardar_sinIndicarUrgencia_noGuardaYPideRespuesta() = runTest {
        observar()
        viewModel.seleccionarCentro(1)
        viewModel.onTrenChange("Tren 1")
        viewModel.onLineaChange("Línea 1")
        viewModel.onFotoChange("file:///foto.jpg")
        viewModel.onConteoChange("185")

        viewModel.guardar()

        assertEquals("Indica si la muestra es urgente", formulario.errorGeneral)
        coVerify(exactly = 0) { muestraRepository.guardar(any()) }
    }

    @Test
    fun guardar_urgente_seGuardaMarcada() = runTest {
        observar()
        completarUbicacion()
        viewModel.onConteoChange("185")
        viewModel.onUrgenteChange(true)
        val guardada = slot<Muestra>()
        coEvery { muestraRepository.guardar(capture(guardada)) } returns 3L

        viewModel.guardar()

        assertTrue(guardada.captured.urgente)
        assertEquals(true, formulario.urgente)
        viewModel.reiniciar()
        assertNull(formulario.urgente)
    }

    @Test
    fun guardar_conDatosInvalidos_noGuarda() = runTest {
        observar()

        viewModel.guardar()

        coVerify(exactly = 0) { muestraRepository.guardar(any()) }
        assertTrue(formulario.errores.isNotEmpty())
    }

    @Test
    fun guardar_sinSesion_muestraError() = runTest {
        observar()
        sesion.value = null
        completarUbicacion()
        viewModel.onConteoChange("185")

        viewModel.guardar()

        assertEquals("Faltan datos o la sesión expiró", formulario.errorGeneral)
        coVerify(exactly = 0) { muestraRepository.guardar(any()) }
    }

    @Test
    fun guardar_siFallaLaBase_muestraError() = runTest {
        observar()
        completarUbicacion()
        viewModel.onConteoChange("185")
        coEvery { muestraRepository.guardar(any()) } throws IllegalStateException("disco lleno")

        viewModel.guardar()

        assertEquals("No se pudo guardar la muestra", formulario.errorGeneral)
        assertFalse(formulario.guardando)
    }

    @Test
    fun reiniciar_dejaElFormularioVacio() = runTest {
        observar()
        completarUbicacion()
        viewModel.onFotoChange("file:///foto.jpg")

        viewModel.reiniciar()

        assertNull(formulario.centroId)
        assertNull(formulario.fotoUri)
    }

    @Test
    fun fotoObligatoria_noDejaAvanzarSinFoto() = runTest {
        observar()

        assertFalse(viewModel.validarFoto())
        assertEquals("Falta la fotografía de la muestra", formulario.errorGeneral)

        viewModel.onFotoChange("file:///foto.jpg")
        assertNull(formulario.errorGeneral)
        assertTrue(viewModel.validarFoto())
    }

    @Test
    fun conteoAsistido_marcaDeshaceYUsaElTotal() = runTest {
        observar()
        viewModel.onFotoChange("file:///foto.jpg")

        viewModel.usarConteoAsistido()
        assertEquals("", formulario.conteo)

        viewModel.agregarMarca(0.1f, 0.1f)
        viewModel.agregarMarca(1.5f, -0.2f)
        viewModel.agregarMarca(0.4f, 0.6f)
        assertEquals(Marca(1f, 0f), formulario.marcas[1])

        viewModel.deshacerMarca()
        assertEquals(2, formulario.marcas.size)

        viewModel.usarConteoAsistido()
        assertEquals("2", formulario.conteo)
        assertEquals(2, formulario.conteoMarcado)

        viewModel.limpiarMarcas()
        assertTrue(formulario.marcas.isEmpty())
    }

    @Test
    fun cambiarLaFoto_borraLasMarcas() = runTest {
        observar()
        viewModel.onFotoChange("file:///foto.jpg")
        viewModel.agregarMarca(0.5f, 0.5f)
        viewModel.usarConteoAsistido()

        viewModel.onFotoChange("file:///foto.jpg")
        assertEquals(1, formulario.marcas.size)

        viewModel.onFotoChange("file:///otra.jpg")
        assertTrue(formulario.marcas.isEmpty())
        assertNull(formulario.conteoMarcado)
    }

    @Test
    fun reglas_conviertenDecimalesConComa() {
        assertEquals(12.5, ReglasRegistro.aDecimal("12,5")!!, 0.0)
        assertNull(ReglasRegistro.aDecimal(""))
        assertNull(ReglasRegistro.decimalOpcional("", 10.0, "g"))
    }

    @Test
    fun densidad_esConteoPorMetroDeTramo() {
        assertEquals(616.67, ReglasRegistro.densidadPorMetro(185, 30)!!, 0.01)
        assertEquals(500.0, ReglasRegistro.densidadPorMetro(300, 60)!!, 0.0)
        assertNull(ReglasRegistro.densidadPorMetro(185, 0))
        assertNull(ReglasRegistro.densidadPorMetro(null, 30))
        assertNull(ReglasRegistro.densidadPorMetro(0, 30))
    }

    private class MemoriaFalsa(var guardada: Ubicacion? = null, val falla: Boolean = false) : MemoriaUbicacion {
        override suspend fun ultimaUbicacion(): Ubicacion? = if (falla) error("sin datastore") else guardada
        override suspend fun recordarUbicacion(ubicacion: Ubicacion) {
            guardada = ubicacion
        }
    }

    @Test
    fun conUltimaUbicacion_seCompletaSola() = runTest {
        viewModel = RegistroViewModel(muestraRepository, catalogo, usuarios, reloj, MemoriaFalsa(Ubicacion(2, 3, 1)), calculo = Dispatchers.Main)
        observar()

        assertEquals(2L, formulario.centroId)
        assertEquals("Tren 1", formulario.tren)
        assertEquals("Línea 1", formulario.linea)
        assertTrue(formulario.ubicacionRecordada)
        assertTrue(viewModel.validarUbicacion())
    }

    @Test
    fun cambiarCentro_quitaElAvisoDeUbicacionRecordada() = runTest {
        viewModel = RegistroViewModel(muestraRepository, catalogo, usuarios, reloj, MemoriaFalsa(Ubicacion(2, 3, 1)), calculo = Dispatchers.Main)
        observar()

        viewModel.seleccionarCentro(1)

        assertFalse(formulario.ubicacionRecordada)
        assertEquals("Tren 1", formulario.tren)
    }

    @Test
    fun sinMemoriaOConError_quedaVacio() = runTest {
        viewModel = RegistroViewModel(muestraRepository, catalogo, usuarios, reloj, MemoriaFalsa(), calculo = Dispatchers.Main)
        observar()
        assertNull(formulario.centroId)

        viewModel = RegistroViewModel(muestraRepository, catalogo, usuarios, reloj, MemoriaFalsa(falla = true), calculo = Dispatchers.Main)
        assertNull(viewModel.estado.value.formulario.centroId)
    }

    @Test
    fun guardar_recuerdaLaUbicacionYLaUsaEnLaSiguiente() = runTest {
        val memoria = MemoriaFalsa()
        viewModel = RegistroViewModel(muestraRepository, catalogo, usuarios, reloj, memoria, calculo = Dispatchers.Main)
        observar()
        completarUbicacion()
        viewModel.onConteoChange("120")

        viewModel.guardar()
        viewModel.reiniciar()

        assertEquals(Ubicacion(1, 1, 1), memoria.guardada)
        assertEquals("Línea 1", formulario.linea)
        assertTrue(formulario.ubicacionRecordada)
        assertNull(formulario.muestraGuardadaId)
    }

    private fun conGps(bloque: suspend () -> PosicionGps?) = RegistroViewModel(
        muestraRepository, catalogo, usuarios, reloj, null,
        object : ProveedorGps {
            override suspend fun posicionActual(): PosicionGps? = bloque()
        },
        calculo = Dispatchers.Main
    )

    @Test
    fun capturarGps_guardaLaPosicionEnLaMuestra() = runTest {
        viewModel = conGps { PosicionGps(-41.4693, -72.9424, 12.0) }
        observar()

        viewModel.capturarGps()
        assertEquals(EstadoGps.LISTO, formulario.estadoGps)
        assertEquals(-41.4693, formulario.posicion!!.latitud, 0.0)

        completarUbicacion()
        viewModel.onConteoChange("120")
        val guardada = slot<Muestra>()
        coEvery { muestraRepository.guardar(capture(guardada)) } returns 9L
        viewModel.guardar()

        assertEquals(-41.4693, guardada.captured.latitud!!, 0.0)
        assertEquals(-72.9424, guardada.captured.longitud!!, 0.0)
        assertEquals(12.0, guardada.captured.precisionGpsM!!, 0.0)
    }

    @Test
    fun capturarGps_sinSenalOConError_permiteGuardarSinCoordenadas() = runTest {
        viewModel = conGps { null }
        observar()
        viewModel.capturarGps()
        assertEquals(EstadoGps.SIN_SENAL, formulario.estadoGps)
        assertNull(formulario.posicion)

        viewModel = conGps { error("GPS apagado") }
        observar()
        viewModel.capturarGps()
        assertEquals(EstadoGps.SIN_SENAL, formulario.estadoGps)
    }

    @Test
    fun capturarGps_sinProveedor_noHaceNadaYSinPermisoSeInforma() = runTest {
        observar()
        viewModel.capturarGps()
        assertEquals(EstadoGps.INACTIVO, formulario.estadoGps)

        viewModel.gpsSinPermiso()
        assertEquals(EstadoGps.SIN_PERMISO, formulario.estadoGps)
    }

    @Test
    fun capturarGps_mientrasBusca_noRepiteLaConsulta() = runTest {
        var llamadas = 0
        val espera = kotlinx.coroutines.CompletableDeferred<PosicionGps?>()
        viewModel = conGps { llamadas++; espera.await() }
        observar()

        viewModel.capturarGps()
        viewModel.capturarGps()
        assertEquals(EstadoGps.BUSCANDO, formulario.estadoGps)
        espera.complete(null)

        assertEquals(1, llamadas)
        assertEquals(EstadoGps.SIN_SENAL, formulario.estadoGps)
    }

    @Test
    fun cuelgaPatron_conSubmuestrasYMerma_seGuardaCompleta() = runTest {
        observar()
        completarUbicacion()
        viewModel.onTipoMuestreoChange("Cuelga patrón")
        viewModel.onCuelgaPatronChange("  cp-1 ")
        viewModel.onTramoChange("100")
        viewModel.onLargoCuelgaChange("8")
        viewModel.onPesoMallaChange("2000")
        assertTrue(viewModel.validarUbicacion())

        viewModel.onPesoSubmuestraChange("900")
        assertEquals("900", formulario.pesoGramos)
        viewModel.agregarMarca(0.2f, 0.3f)
        assertTrue(viewModel.agregarOtraFoto())
        assertEquals("", formulario.pesoSubmuestra)
        viewModel.onFotoChange("file:///foto2.jpg")
        viewModel.onPesoSubmuestraChange("850,5")
        assertEquals("1750.5", formulario.pesoGramos)
        assertEquals(listOf(900.0, 850.5), formulario.pesosSubmuestras)

        viewModel.onConteoChange("140")
        viewModel.onMermaPesoChange("249,5")
        viewModel.onMermaRotosChange("6")
        viewModel.onMermaVaciosChange("3")
        viewModel.onMermaOtrosChange("")
        assertEquals(9, formulario.mermaUnidades)
        assertEquals(100, formulario.balance.avancePct)
        assertTrue(viewModel.validarConteo())

        val guardada = slot<Muestra>()
        coEvery { muestraRepository.guardar(capture(guardada)) } returns 9L
        viewModel.guardar()

        with(guardada.captured) {
            assertEquals("Valentina Santana", nombreTrabajador)
            assertEquals("Cuelga patrón", tipoMuestreo)
            assertEquals("CP-1", cuelgaPatron)
            assertEquals(8.0, largoCuelgaM!!, 0.0)
            assertEquals(2000.0, pesoMallaG!!, 0.0)
            assertEquals("900;850.5", pesosSubmuestras)
            assertEquals(249.5, mermaPesoG!!, 0.0)
            assertEquals(6, mermaRotos)
            assertEquals(3, mermaVacios)
            assertNull(mermaOtros)
        }
    }

    @Test
    fun quitarSubmuestra_recalculaElPeso() = runTest {
        observar()
        completarUbicacion()
        viewModel.onPesoSubmuestraChange("500")
        viewModel.agregarOtraFoto()
        viewModel.onFotoChange("file:///foto2.jpg")
        viewModel.onPesoSubmuestraChange("400")
        assertEquals("900", formulario.pesoGramos)
        viewModel.quitarUltimaParte()
        assertEquals("400", formulario.pesoGramos)
        assertEquals(0, formulario.partes.size)
        viewModel.quitarUltimaParte()
        assertEquals("400", formulario.pesoGramos)
    }

    @Test
    fun validaciones_tipoCuelgaYMerma() = runTest {
        observar()
        completarUbicacion()
        viewModel.onTramoChange("30")
        viewModel.onTipoMuestreoChange("Otro")
        assertFalse(viewModel.validarUbicacion())
        assertEquals("Escribe el tipo de muestreo", formulario.errores[CampoRegistro.TIPO_OTRO])
        viewModel.onTipoOtroChange("Siembra")
        viewModel.onTipoMuestreoChange("Cuelga patrón")
        assertFalse(viewModel.validarUbicacion())
        assertTrue(formulario.errores.containsKey(CampoRegistro.CUELGA_PATRON))
        viewModel.onTipoMuestreoChange("Otro")
        assertEquals("Siembra", formulario.tipoFinal)
        viewModel.onLargoCuelgaChange("abc")
        viewModel.onPesoMallaChange("-1")
        assertFalse(viewModel.validarUbicacion())
        assertTrue(formulario.errores.containsKey(CampoRegistro.LARGO_CUELGA))
        assertTrue(formulario.errores.containsKey(CampoRegistro.PESO_MALLA))

        viewModel.onPesoMallaChange("1000")
        viewModel.onConteoChange("50")
        viewModel.onMermaPesoChange("1500")
        viewModel.onMermaRotosChange("x")
        viewModel.onMermaVaciosChange("-2")
        viewModel.onMermaOtrosChange("99999999")
        viewModel.onPesoSubmuestraChange("y")
        assertFalse(viewModel.validarConteo())
        assertEquals("No puede ser mayor que el peso total de la malla", formulario.errores[CampoRegistro.MERMA_PESO])
        assertEquals("Ingresa un número entero", formulario.errores[CampoRegistro.MERMA_ROTOS])
        assertEquals("No puede ser negativo", formulario.errores[CampoRegistro.MERMA_VACIOS])
        assertTrue(formulario.errores.containsKey(CampoRegistro.MERMA_OTROS))
        assertTrue(formulario.errores.containsKey(CampoRegistro.PESO_SUBMUESTRA))
        viewModel.onMermaPesoChange("-5")
        viewModel.validarConteo()
        assertEquals("No puede ser negativo", formulario.errores[CampoRegistro.MERMA_PESO])
        viewModel.onMermaPesoChange("abc")
        viewModel.validarConteo()
        assertEquals("Ingresa un número válido", formulario.errores[CampoRegistro.MERMA_PESO])
        viewModel.onPesoMallaChange("")
        viewModel.onMermaPesoChange("300000")
        viewModel.validarConteo()
        assertEquals("Debe ser menor o igual a 200000 g", formulario.errores[CampoRegistro.MERMA_PESO])
    }

    @Test
    fun elegirCuelgaExistente_rellenaUbicacionYSeMantieneEnLaSiguiente() = runTest {
        observar()
        viewModel.elegirCuelgaPatron(CuelgaPatronInfo("CP-1", "Centro Ficticio Norte", "Tren 2", "Línea 4", 1, 0L, 3))
        with(formulario) {
            assertEquals("Cuelga patrón", tipoMuestreo)
            assertEquals("CP-1", cuelgaPatron)
            assertEquals(1L, centroId)
            assertEquals("Tren 2", tren)
            assertEquals("Línea 4", linea)
            assertTrue(esCuelgaPatron)
        }
        viewModel.onLargoCuelgaChange("6")
        viewModel.siguienteMuestra(otraLinea = false)
        assertEquals("Cuelga patrón", formulario.tipoMuestreo)
        assertEquals("6", formulario.largoCuelgaM)
    }
}

package com.acuimuestra.app.viewmodel

import com.acuimuestra.app.Datos
import com.acuimuestra.app.MainDispatcherRule
import com.acuimuestra.app.data.model.EstadoRevision
import com.acuimuestra.app.data.model.MuestraDetalle
import com.acuimuestra.app.data.model.Rol
import com.acuimuestra.app.data.remote.AnalisisIa
import com.acuimuestra.app.data.repository.AnalisisIaRepository
import com.acuimuestra.app.data.repository.ErrorAnalisisIa
import com.acuimuestra.app.data.model.Usuario
import com.acuimuestra.app.data.repository.MuestraRepository
import com.acuimuestra.app.data.repository.UsuarioRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
class DetalleViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val muestraRepository = mockk<MuestraRepository>()
    private val usuarios = mockk<UsuarioRepository>()
    private val muestra = MutableStateFlow<MuestraDetalle?>(Datos.detalle())
    private val sesion = MutableStateFlow<Usuario?>(Datos.supervisor)
    private lateinit var viewModel: DetalleViewModel

    private val estado get() = viewModel.estado.value

    @Before
    fun preparar() {
        every { muestraRepository.detalle(7) } returns muestra
        every { usuarios.usuarioActual } returns sesion
        coEvery { muestraRepository.revisar(any(), any(), any()) } just runs
        coEvery { muestraRepository.corregir(any(), any(), any(), any(), any(), any(), any()) } just runs
        coEvery { muestraRepository.guardarAnalisisIa(any(), any()) } just runs
        viewModel = DetalleViewModel(7, muestraRepository, usuarios)
    }

    private fun TestScope.observar() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
    }

    @Test
    fun supervisor_puedeRevisarUnaMuestraPendiente() = runTest {
        observar()

        assertFalse(estado.cargando)
        assertTrue(estado.puedeRevisar)
        assertFalse(estado.puedeCorregir)

        muestra.value = Datos.detalle(EstadoRevision.VALIDADO)
        assertFalse(estado.puedeRevisar)
    }

    @Test
    fun observar_exigeComentarioDeAlMenos10Caracteres() = runTest {
        observar()

        viewModel.observar()
        assertEquals("El comentario es obligatorio", estado.errorComentario)

        viewModel.onComentarioChange("corto")
        assertEquals("Debe tener al menos 10 caracteres", estado.errorComentario)

        viewModel.onComentarioChange("Repetir el conteo del tramo")
        assertNull(estado.errorComentario)
        coVerify(exactly = 0) { muestraRepository.revisar(any(), any(), any()) }
    }

    @Test
    fun observar_conComentarioValido_cambiaElEstado() = runTest {
        observar()
        viewModel.onComentarioChange("  Repetir el conteo del tramo ")

        viewModel.observar()

        coVerify { muestraRepository.revisar(7, EstadoRevision.OBSERVADO, "Repetir el conteo del tramo") }
        assertEquals("Muestra marcada como observada", estado.mensaje)
        assertEquals("", estado.comentario)
    }

    @Test
    fun validar_sinComentario_conservaElComentarioAnterior() = runTest {
        muestra.value = Datos.detalle(EstadoRevision.CORREGIDO, comentario = "Repetir el conteo")
        observar()

        viewModel.validar()

        coVerify { muestraRepository.revisar(7, EstadoRevision.VALIDADO, "Repetir el conteo") }
        assertEquals("Muestra validada", estado.mensaje)
    }

    @Test
    fun descartar_validaElComentarioAntes() = runTest {
        observar()

        viewModel.descartar()
        assertFalse(viewModel.comentarioEsValido())
        coVerify(exactly = 0) { muestraRepository.revisar(any(), any(), any()) }

        viewModel.onComentarioChange("Muestra duplicada por error")
        viewModel.descartar()

        coVerify { muestraRepository.revisar(7, EstadoRevision.DESCARTADO, "Muestra duplicada por error") }
        assertEquals("Muestra descartada", estado.mensaje)
    }

    @Test
    fun operador_corrigeUnaMuestraObservada() = runTest {
        sesion.value = Datos.operador
        muestra.value = Datos.detalle(EstadoRevision.OBSERVADO, comentario = "Repetir el conteo")
        observar()
        assertTrue(estado.puedeCorregir)

        viewModel.iniciarCorreccion()
        val inicial = estado.correccion
        assertNotNull(inicial)
        assertEquals("185", inicial!!.conteo)
        assertEquals("42.5", inicial.calibre)

        viewModel.onConteoChange("190")
        viewModel.onTramoChange("35")
        viewModel.onObservacionesChange("Conteo repetido")
        viewModel.onCalibreChange("40")
        viewModel.onPesoChange("1250")
        viewModel.onFotoChange("file:///nueva.jpg")
        viewModel.guardarCorreccion()

        coVerify {
            muestraRepository.corregir(7, 190, 35, "Conteo repetido", 40.0, 1250.0, "file:///nueva.jpg")
        }
        assertNull(estado.correccion)
        assertEquals("Corrección guardada. La muestra vuelve a revisión.", estado.mensaje)
    }

    @Test
    fun correccion_conErrores_noSeGuardaYSeCorrigeEnVivo() = runTest {
        sesion.value = Datos.operador
        muestra.value = Datos.detalle(EstadoRevision.OBSERVADO)
        observar()
        viewModel.iniciarCorreccion()

        viewModel.onConteoChange("0")
        viewModel.onTramoChange("")
        viewModel.onCalibreChange("200")
        viewModel.onPesoChange("abc")
        viewModel.onObservacionesChange("x".repeat(201))
        viewModel.guardarCorreccion()

        val c = estado.correccion!!
        assertEquals("Debe ser mayor a 0", c.errorConteo)
        assertEquals("El tramo es obligatorio", c.errorTramo)
        assertEquals("Debe ser menor o igual a 150 mm", c.errorCalibre)
        assertEquals("Ingresa un número válido mayor a 0", c.errorPeso)
        assertEquals("Máximo 200 caracteres", c.errorObservaciones)
        coVerify(exactly = 0) { muestraRepository.corregir(any(), any(), any(), any(), any(), any(), any()) }

        viewModel.onConteoChange("150")
        viewModel.onTramoChange("30")
        viewModel.onCalibreChange("")
        viewModel.onPesoChange("")
        viewModel.onObservacionesChange("ok")
        val corregida = estado.correccion!!
        assertNull(corregida.errorConteo)
        assertNull(corregida.errorTramo)
        assertNull(corregida.errorCalibre)
        assertNull(corregida.errorPeso)
        assertNull(corregida.errorObservaciones)

        viewModel.cancelarCorreccion()
        assertNull(estado.correccion)
    }

    @Test
    fun sinMuestra_noIniciaCorreccionNiGuarda() = runTest {
        muestra.value = null
        observar()

        viewModel.iniciarCorreccion()
        viewModel.guardarCorreccion()

        assertNull(estado.correccion)
        assertFalse(estado.puedeRevisar)
    }

    @Test
    fun validadores_compartidos() {
        assertEquals("Ingresa un número entero", DetalleViewModel.validarEntero("1,5", "El conteo"))
        assertNull(DetalleViewModel.validarEntero("12", "El conteo"))
        assertNull(DetalleViewModel.validarComentario("Comentario suficiente"))
    }

    private val analisisIa = mockk<AnalisisIaRepository>()
    private val resultadoIa = AnalisisIa(150, true, "buena", "Se ven cholgas", 185, 18.9, true, "gemini-flash-latest")

    private fun conIa(): DetalleViewModel = DetalleViewModel(7, muestraRepository, usuarios, analisisIa)

    @Test
    fun analizarConIa_muestraElResultado() = runTest {
        coEvery { analisisIa.analizar("u-7") } returns Result.success(resultadoIa)
        viewModel = conIa()
        observar()

        assertTrue(estado.puedeAnalizar)
        viewModel.analizarConIa()

        assertEquals(EstadoAnalisisIa.Listo(resultadoIa), estado.analisis)
        coVerify { muestraRepository.guardarAnalisisIa(7, match { it.choritos == 150 && it.analizadoPor == "supervisor" }) }
        assertEquals(150, estado.analisisVigente?.choritos)
    }

    @Test
    fun agregarAnalisisAlComentario_completaElComentarioUnaSolaVez() = runTest {
        coEvery { analisisIa.analizar("u-7") } returns Result.success(resultadoIa)
        viewModel = conIa()
        observar()
        viewModel.agregarAnalisisAlComentario()
        assertEquals("", estado.comentario)

        viewModel.analizarConIa()
        viewModel.onComentarioChange("Revisar zona norte")
        viewModel.agregarAnalisisAlComentario()
        viewModel.agregarAnalisisAlComentario()

        val lineas = estado.comentario.lines()
        assertEquals(2, lineas.size)
        assertEquals("Revisar zona norte", lineas[0])
        assertTrue(lineas[1].startsWith("Análisis IA: 150 choritos y 1 cholgas"))
    }

    @Test
    fun analisisGuardado_seMuestraAunqueNoSeHayaAnalizadoAhora() = runTest {
        muestra.value = Datos.detalle().copy(
            analisisIa = com.acuimuestra.app.data.model.AnalisisGuardado(choritos = 90, cholgas = 10, porcentajeCholga = 10.0).aJson()
        )
        observar()

        assertEquals(90, estado.analisisVigente?.choritos)
        viewModel.agregarAnalisisAlComentario()
        assertTrue(estado.comentario.startsWith("Análisis IA: 90 choritos y 10 cholgas"))
    }

    @Test
    fun analizarConIa_conError_muestraElMensaje() = runTest {
        coEvery { analisisIa.analizar(any()) } returns Result.failure(ErrorAnalisisIa("La IA está ocupada"))
        viewModel = conIa()
        observar()

        viewModel.analizarConIa()

        assertEquals(EstadoAnalisisIa.Error("La IA está ocupada"), estado.analisis)
    }

    @Test
    fun analizarConIa_sinRepositorio_noHaceNada() = runTest {
        observar()

        viewModel.analizarConIa()

        assertEquals(EstadoAnalisisIa.Inactivo, estado.analisis)
    }

    @Test
    fun puedeAnalizar_soloSupervisorOAnalistaConFoto() = runTest {
        observar()
        assertTrue(estado.puedeAnalizar)

        sesion.value = Usuario(id = 3, usuario = "analista", clave = "1234", nombreVisible = "Analista", rol = Rol.ANALISTA)
        assertTrue(estado.puedeAnalizar)

        sesion.value = Datos.operador
        assertFalse(estado.puedeAnalizar)

        sesion.value = Datos.supervisor
        muestra.value = Datos.detalle().copy(fotoUri = null)
        assertFalse(estado.puedeAnalizar)
    }

    @Test
    fun cuelgaPatron_cargaSuEvolucion() = runTest {
        coEvery { muestraRepository.historialCuelga("CP-1") } returns listOf(
            Datos.resumen(1).copy(fechaHora = 0L, calibrePromedioMm = 40.0),
            Datos.resumen(2).copy(fechaHora = 2_630_000_000L, calibrePromedioMm = 43.0)
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.evolucion.collect {} }
        assertTrue(viewModel.evolucion.value.isEmpty())

        muestra.value = Datos.detalle().copy(cuelgaPatron = "CP-1")
        val puntos = viewModel.evolucion.value
        assertEquals(2, puntos.size)
        assertEquals(3.0, puntos[1].crecimientoMm!!, 0.01)
    }
}

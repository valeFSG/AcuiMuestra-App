package com.acuimuestra.app.viewmodel

import com.acuimuestra.app.Datos
import com.acuimuestra.app.MainDispatcherRule
import com.acuimuestra.app.data.local.UsuarioDao
import com.acuimuestra.app.data.remote.ActualMarina
import com.acuimuestra.app.data.remote.MarinaApi
import com.acuimuestra.app.data.remote.RespuestaMarina
import com.acuimuestra.app.data.repository.CondicionMarina
import com.acuimuestra.app.data.repository.MarinaRepository
import com.acuimuestra.app.data.repository.UsuarioRepository
import com.acuimuestra.app.data.model.EstadoRevision
import com.acuimuestra.app.data.model.Rol
import com.acuimuestra.app.data.model.Usuario
import com.acuimuestra.app.data.repository.MuestraRepository
import io.mockk.coEvery
import io.mockk.every
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class InicioViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val usuarioDao = mockk<UsuarioDao>()
    private val marinaApi = mockk<MarinaApi>()
    private val respuesta = RespuestaMarina(ActualMarina("2026-11-22T10:00", 0.8, 11.2))

    private fun crearViewModel() = InicioViewModel(UsuarioRepository(usuarioDao), MarinaRepository(marinaApi))

    @Test
    fun muestraElUsuarioYCierraSesion() = runTest {
        coEvery { usuarioDao.autenticar("supervisor", "1234") } returns Datos.supervisor
        coEvery { marinaApi.condicionesActuales(any(), any(), any(), any()) } returns respuesta
        val repositorio = UsuarioRepository(usuarioDao)
        repositorio.iniciarSesion("supervisor", "1234")
        val viewModel = InicioViewModel(repositorio, MarinaRepository(marinaApi))

        assertEquals(Datos.supervisor, viewModel.usuario.value)

        viewModel.cerrarSesion()

        assertNull(viewModel.usuario.value)
    }

    @Test
    fun alIniciar_cargaLasCondicionesDelMar() = runTest {
        coEvery { marinaApi.condicionesActuales(any(), any(), any(), any()) } returns respuesta

        val viewModel = crearViewModel()

        assertEquals(EstadoMarina.Listo(CondicionMarina(0.8, 11.2, "2026-11-22T10:00")), viewModel.marina.value)
    }

    @Test
    fun sinConexion_quedaSinDatosYAlReintentarSeRecupera() = runTest {
        coEvery { marinaApi.condicionesActuales(any(), any(), any(), any()) } throws IOException("sin red")
        val viewModel = crearViewModel()

        assertEquals(EstadoMarina.SinDatos, viewModel.marina.value)

        coEvery { marinaApi.condicionesActuales(any(), any(), any(), any()) } returns respuesta
        viewModel.cargarMarina()

        assertEquals(EstadoMarina.Listo(CondicionMarina(0.8, 11.2, "2026-11-22T10:00")), viewModel.marina.value)
    }

    private val muestras = mockk<MuestraRepository>()
    private val observadas = MutableStateFlow(2)
    private val pendientes = MutableStateFlow(3)
    private val corregidas = MutableStateFlow(1)

    private suspend fun conSesion(usuario: Usuario): InicioViewModel {
        coEvery { usuarioDao.autenticar(usuario.usuario, "1234") } returns usuario
        coEvery { marinaApi.condicionesActuales(any(), any(), any(), any()) } returns respuesta
        every { muestras.contarPorEstado(EstadoRevision.OBSERVADO, usuario.id) } returns observadas
        every { muestras.contarPorEstado(EstadoRevision.PENDIENTE, null) } returns pendientes
        every { muestras.contarPorEstado(EstadoRevision.CORREGIDO, null) } returns corregidas
        val repositorio = UsuarioRepository(usuarioDao)
        repositorio.iniciarSesion(usuario.usuario, "1234")
        return InicioViewModel(repositorio, MarinaRepository(marinaApi), muestras)
    }

    @Test
    fun operador_veSusMuestrasObservadas() = runTest {
        val viewModel = conSesion(Datos.operador)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.aviso.collect {} }

        assertEquals("2 muestras observadas", viewModel.aviso.value?.titulo)
        assertEquals(EstadoRevision.OBSERVADO, viewModel.aviso.value?.estado)

        observadas.value = 0
        assertNull(viewModel.aviso.value)
    }

    @Test
    fun supervisor_veLasMuestrasPorRevisar() = runTest {
        val viewModel = conSesion(Datos.supervisor)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.aviso.collect {} }

        assertEquals("4 muestras por revisar", viewModel.aviso.value?.titulo)
        assertEquals("3 pendientes y 1 corregida esperan tu revisión.", viewModel.aviso.value?.texto)
        assertEquals(EstadoRevision.PENDIENTE, viewModel.aviso.value?.estado)

        viewModel.cerrarSesion()
        assertNull(viewModel.aviso.value)
    }

    @Test
    fun analista_noTieneAvisos() = runTest {
        val analista = Usuario(id = 3, usuario = "analista", clave = "1234", nombreVisible = "Analista", rol = Rol.ANALISTA)
        val viewModel = conSesion(analista)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.aviso.collect {} }

        assertNull(viewModel.aviso.value)
    }

    @Test
    fun textosDeAviso() {
        assertNull(InicioViewModel.avisoOperador(0))
        assertEquals("1 muestra observada", InicioViewModel.avisoOperador(1)?.titulo)
        assertNull(InicioViewModel.avisoSupervisor(0, 0))
        val soloCorregida = InicioViewModel.avisoSupervisor(0, 1)
        assertEquals("1 muestra por revisar", soloCorregida?.titulo)
        assertEquals("1 corregida espera tu revisión.", soloCorregida?.texto)
        assertEquals(EstadoRevision.CORREGIDO, soloCorregida?.estado)
        assertEquals("1 pendiente y 2 corregidas esperan tu revisión.", InicioViewModel.avisoSupervisor(1, 2)?.texto)
    }
}

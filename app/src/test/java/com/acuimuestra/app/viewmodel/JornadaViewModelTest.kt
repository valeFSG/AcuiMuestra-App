package com.acuimuestra.app.viewmodel

import com.acuimuestra.app.Datos
import com.acuimuestra.app.MainDispatcherRule
import com.acuimuestra.app.data.model.Usuario
import com.acuimuestra.app.data.repository.FiltroMuestras
import com.acuimuestra.app.data.repository.MuestraRepository
import com.acuimuestra.app.data.repository.UsuarioRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class JornadaViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val zona = TimeZone.getTimeZone("America/Santiago")
    private val ahora = 1_797_000_000_000L
    private val repositorio = mockk<MuestraRepository>()
    private val usuarios = mockk<UsuarioRepository>()
    private val sesion = MutableStateFlow<Usuario?>(Datos.operador)
    private val filtros = mutableListOf<FiltroMuestras>()

    private fun crear(): JornadaViewModel {
        every { usuarios.usuarioActual } returns sesion
        every { repositorio.resumen(any()) } answers {
            val filtro = firstArg<FiltroMuestras>()
            filtros += filtro
            flowOf(if (filtro.desde == JornadaViewModel.inicioDelDia(ahora, zona)) listOf(Datos.resumen(2), Datos.resumen(1)) else emptyList())
        }
        every { repositorio.detalle(1) } returns flowOf(Datos.detalle().copy(id = 1))
        every { repositorio.detalle(2) } returns flowOf(null)
        return JornadaViewModel(repositorio, usuarios, { ahora }, zona)
    }

    @Test
    fun hoy_muestraLasDelOperadorYPermiteIrAtras() = runTest {
        val vm = crear()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.estado.collect {} }

        val hoy = JornadaViewModel.inicioDelDia(ahora, zona)
        with(vm.estado.value) {
            assertTrue(esHoy)
            assertEquals(hoy, dia)
            assertEquals(listOf(1L, 2L), muestras.map { it.id })
            assertEquals(2, resumen.muestras)
        }
        with(filtros.last()) {
            assertEquals(Datos.operador.id, operadorId)
            assertEquals(hoy, desde)
            assertEquals(JornadaViewModel.siguienteDia(hoy, zona) - 1, hasta)
        }

        vm.diaSiguiente()
        assertEquals(hoy, vm.estado.value.dia)

        vm.diaAnterior()
        assertFalse(vm.estado.value.esHoy)
        assertEquals(JornadaViewModel.anteriorDia(hoy, zona), vm.estado.value.dia)
        assertEquals(0, vm.estado.value.resumen.muestras)

        vm.diaSiguiente()
        assertTrue(vm.estado.value.esHoy)

        assertEquals(listOf(1L), vm.detalles().map { it.id })

        sesion.value = Datos.supervisor
        assertNull(filtros.last().operadorId)
    }

    @Test
    fun dias_seCalculanEnLaZonaHoraria() {
        val inicio = JornadaViewModel.inicioDelDia(ahora, zona)
        assertTrue(inicio <= ahora && ahora - inicio < 86_400_000L)
        assertEquals(inicio, JornadaViewModel.inicioDelDia(inicio + 3_600_000L, zona))
        assertEquals(inicio, JornadaViewModel.anteriorDia(JornadaViewModel.siguienteDia(inicio, zona), zona))
    }
}

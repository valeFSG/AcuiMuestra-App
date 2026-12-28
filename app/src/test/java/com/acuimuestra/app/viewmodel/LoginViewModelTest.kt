package com.acuimuestra.app.viewmodel

import com.acuimuestra.app.Datos
import com.acuimuestra.app.MainDispatcherRule
import com.acuimuestra.app.data.local.UsuarioDao
import com.acuimuestra.app.data.repository.MemoriaTrabajador
import com.acuimuestra.app.data.repository.UsuarioRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class LoginViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val dao = mockk<UsuarioDao>()
    private lateinit var repositorio: UsuarioRepository
    private lateinit var viewModel: LoginViewModel

    @Before
    fun preparar() {
        coEvery { dao.autenticar(any(), any()) } returns null
        coEvery { dao.autenticar("operador", "1234") } returns Datos.operador
        repositorio = UsuarioRepository(dao)
        viewModel = LoginViewModel(repositorio)
    }

    @Test
    fun camposVacios_muestraErrorYNoConsultaLaBase() = runTest {
        viewModel.ingresar()

        assertEquals("Ingresa usuario y contraseña", viewModel.estado.value.error)
        coVerify(exactly = 0) { dao.autenticar(any(), any()) }
    }

    @Test
    fun claveIncorrecta_muestraError() = runTest {
        viewModel.onTrabajadorChange("Valentina Santana")
        viewModel.onUsuarioChange("operador")
        viewModel.onClaveChange("9999")

        viewModel.ingresar()

        val estado = viewModel.estado.value
        assertEquals("Usuario o contraseña incorrectos", estado.error)
        assertFalse(estado.ingresoExitoso)
        assertFalse(estado.cargando)
        assertNull(repositorio.usuarioActual.value)
    }

    @Test
    fun credencialesCorrectas_ingresaYGuardaLaSesion() = runTest {
        viewModel.onTrabajadorChange("  valentina   SANTANA ")
        viewModel.onUsuarioChange(" operador ")
        viewModel.onClaveChange("1234")

        viewModel.ingresar()

        assertTrue(viewModel.estado.value.ingresoExitoso)
        assertEquals(Datos.operador, repositorio.usuarioActual.value)
        assertEquals("Valentina Santana", repositorio.trabajador.value)
        assertEquals("Valentina Santana", repositorio.nombreActual)
    }

    @Test
    fun sinNombreDelTrabajador_noIngresa() = runTest {
        viewModel.onUsuarioChange("operador")
        viewModel.onClaveChange("1234")
        viewModel.onTrabajadorChange("  ")
        viewModel.ingresar()
        assertEquals("Escribe tu nombre en \"¿Quién trabaja hoy?\"", viewModel.estado.value.error)

        viewModel.onTrabajadorChange("123")
        viewModel.ingresar()
        assertEquals("Escribe tu nombre en \"¿Quién trabaja hoy?\"", viewModel.estado.value.error)
        coVerify(exactly = 0) { dao.autenticar(any(), any()) }
    }

    @Test
    fun memoria_proponeElUltimoNombreYRecuerdaElNuevo() = runTest {
        val memoria = object : MemoriaTrabajador {
            var guardado: String? = "Nicol Gonzalez"
            override suspend fun ultimoTrabajador() = guardado
            override suspend fun recordarTrabajador(nombre: String) { guardado = nombre }
        }
        val vm = LoginViewModel(repositorio, memoria)
        assertEquals("Nicol Gonzalez", vm.estado.value.trabajador)

        vm.onTrabajadorChange("valentina santana")
        vm.onUsuarioChange("operador")
        vm.onClaveChange("1234")
        vm.ingresar()

        assertEquals("Valentina Santana", memoria.guardado)
        repositorio.cerrarSesion()
        assertNull(repositorio.trabajador.value)
    }

    @Test
    fun memoriaQueFalla_noImpideIngresar() = runTest {
        val memoria = object : MemoriaTrabajador {
            override suspend fun ultimoTrabajador(): String? = error("sin disco")
            override suspend fun recordarTrabajador(nombre: String) = error("sin disco")
        }
        val vm = LoginViewModel(repositorio, memoria)
        assertEquals("", vm.estado.value.trabajador)
        vm.onTrabajadorChange("Valentina")
        vm.onUsuarioChange("operador")
        vm.onClaveChange("1234")
        vm.ingresar()
        assertTrue(vm.estado.value.ingresoExitoso)
    }

    @Test
    fun escribir_limpiaElErrorYNavegacionReiniciaElIngreso() = runTest {
        viewModel.ingresar()
        viewModel.onUsuarioChange("o")
        assertNull(viewModel.estado.value.error)

        viewModel.onTrabajadorChange("Valentina")
        viewModel.onUsuarioChange("operador")
        viewModel.onClaveChange("1234")
        viewModel.ingresar()
        viewModel.navegacionRealizada()

        assertFalse(viewModel.estado.value.ingresoExitoso)
    }
}

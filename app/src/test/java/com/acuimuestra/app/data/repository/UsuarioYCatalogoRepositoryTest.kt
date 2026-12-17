package com.acuimuestra.app.data.repository

import com.acuimuestra.app.Datos
import com.acuimuestra.app.data.local.CatalogoDao
import com.acuimuestra.app.data.local.UsuarioDao
import com.acuimuestra.app.data.model.Centro
import com.acuimuestra.app.data.model.Linea
import com.acuimuestra.app.data.model.Tren
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsuarioYCatalogoRepositoryTest {

    @Test
    fun iniciarSesion_quitaEspaciosYGuardaElUsuario() = runTest {
        val dao = mockk<UsuarioDao>()
        coEvery { dao.autenticar("operador", "1234") } returns Datos.operador
        val repositorio = UsuarioRepository(dao)

        assertEquals(Datos.operador, repositorio.iniciarSesion("  operador ", "1234"))
        assertEquals(Datos.operador, repositorio.usuarioActual.value)

        repositorio.cerrarSesion()
        assertNull(repositorio.usuarioActual.value)
    }

    @Test
    fun catalogo_entregaCentrosTrenesYLineas() = runTest {
        val dao = mockk<CatalogoDao>()
        every { dao.centros() } returns flowOf(listOf(Centro(1, "Centro Ficticio Norte")))
        every { dao.trenesDeCentro(1) } returns flowOf(listOf(Tren(2, 1, "Tren 1")))
        every { dao.lineasDeTren(2) } returns flowOf(listOf(Linea(3, 2, "Línea 1")))
        val repositorio = CatalogoRepository(dao)

        assertEquals("Centro Ficticio Norte", repositorio.centros().first().single().nombre)
        assertEquals(2L, repositorio.trenes(1).first().single().id)
        assertEquals(3L, repositorio.lineas(2).first().single().id)
    }

    @Test
    fun resolver_usaLosNombresEscritosYCreaLosQueFaltan() = runTest {
        val dao = mockk<CatalogoDao>()
        coEvery { dao.idTren(1, "PY") } returns 4L
        coEvery { dao.idLinea(4, "py403") } returns null
        coEvery { dao.insertarLinea(Linea(trenId = 4, nombre = "py403")) } returns 9L
        coEvery { dao.idTren(1, "Tren 2") } returns null
        coEvery { dao.insertarTren(Tren(centroId = 1, nombre = "Tren 2")) } returns 5L
        coEvery { dao.idLinea(5, "L1") } returns 6L
        coEvery { dao.nombreTren(4) } returns "PY"
        coEvery { dao.nombreLinea(9) } returns "py403"
        coEvery { dao.nombreTren(7) } returns null
        coEvery { dao.nombreLinea(8) } returns null
        val repositorio = CatalogoRepository(dao)

        assertEquals(com.acuimuestra.app.data.model.Ubicacion(1, 4, 9), repositorio.resolver(1, "  PY ", "py403"))
        assertEquals(com.acuimuestra.app.data.model.Ubicacion(1, 5, 6), repositorio.resolver(1, "Tren   2", "L1"))
        assertEquals("PY" to "py403", repositorio.nombres(4, 9))
        assertEquals(null, repositorio.nombres(7, 9))
        assertEquals(null, repositorio.nombres(4, 8))
        assertEquals("a b", CatalogoRepository.limpiar("  a \t b "))
        assertEquals(true, runCatching { repositorio.resolver(1, " ", "x") }.isFailure)
    }

    @Test
    fun idCentro_buscaOCreaYNombreCentro() = runTest {
        val dao = mockk<CatalogoDao>()
        coEvery { dao.idCentro("Huelmo") } returns null
        coEvery { dao.insertarCentro(com.acuimuestra.app.data.model.Centro(nombre = "Huelmo")) } returns 3L
        coEvery { dao.idCentro("Norte") } returns 1L
        coEvery { dao.nombreCentro(1) } returns "Norte"
        val repositorio = CatalogoRepository(dao)
        assertEquals(3L, repositorio.idCentro("  Huelmo "))
        assertEquals(1L, repositorio.idCentro("Norte"))
        assertEquals("Norte", repositorio.nombreCentro(1))
        assertEquals(true, runCatching { repositorio.idCentro(" ") }.isFailure)
    }
}

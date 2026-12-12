package com.acuimuestra.app.data.repository

import com.acuimuestra.app.Datos
import com.acuimuestra.app.data.local.AlmacenFotos
import com.acuimuestra.app.data.local.CatalogoDao
import com.acuimuestra.app.data.local.MuestraDao
import com.acuimuestra.app.data.local.UsuarioDao
import com.acuimuestra.app.data.model.EstadoRevision
import com.acuimuestra.app.data.model.Muestra
import com.acuimuestra.app.data.model.MuestraPendiente
import com.acuimuestra.app.data.model.Ubicacion
import com.acuimuestra.app.data.remote.AcuiMuestraApi
import com.acuimuestra.app.data.remote.CambioEstadoEnvio
import com.acuimuestra.app.data.remote.MuestraRemota
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class SincronizacionRepositoryTest {

    private val muestraDao = mockk<MuestraDao>()
    private val usuarioDao = mockk<UsuarioDao>()
    private val api = mockk<AcuiMuestraApi>()
    private val fotos = mockk<AlmacenFotos>()
    private val repositorio = SincronizacionRepository(muestraDao, usuarioDao, api, fotos) { "operador" }

    private fun errorHttp(codigo: Int) = HttpException(Response.error<Any>(codigo, "{}".toResponseBody(null)))

    private fun pendiente(muestra: Muestra) = MuestraPendiente(
        muestra = muestra,
        centroNombre = "Centro Ficticio Norte",
        trenNombre = "Tren 1",
        lineaNombre = "Línea 1",
        operadorUsuario = "operador"
    )

    private fun remota(estado: EstadoRevision = EstadoRevision.VALIDADO, conteo: Int = 185) = MuestraRemota(
        id = "u-7",
        centro = "Centro Ficticio Norte",
        tren = "Tren 1",
        linea = "Línea 1",
        operador = "operador",
        fechaHora = 1_000,
        horaVerificada = true,
        tramoCm = 30,
        conteo = conteo,
        observaciones = "Sin daños",
        calibrePromedioMm = 42.5,
        pesoGramos = 1200.0,
        estado = estado,
        comentarioSupervisor = null
    )

    @Before
    fun preparar() {
        coEvery { muestraDao.marcarSincronizada(any()) } just runs
        coEvery { muestraDao.insertar(any()) } returns 20L
        coEvery { muestraDao.actualizar(any()) } just runs
        coEvery { muestraDao.buscarUbicacion(any(), any(), any()) } returns Ubicacion(1, 1, 1)
        coEvery { usuarioDao.buscarPorUsuario("operador") } returns Datos.operador
        coEvery { api.crear(any(), any()) } returns remota()
        coEvery { api.cambiarEstado(any(), any(), any()) } returns remota()
        coEvery { api.corregir(any(), any(), any()) } returns remota()
        coEvery { api.listar(any()) } returns emptyList()
        coEvery { api.subirFoto(any(), any(), any()) } just runs
        coEvery { fotos.leerParaEnviar(any()) } returns null
    }

    @Test
    fun enviar_muestraPendiente_laCreaYLaMarcaSincronizada() = runTest {
        coEvery { muestraDao.pendientes() } returns listOf(pendiente(Datos.muestra(estado = EstadoRevision.PENDIENTE)))

        assertEquals(1, repositorio.enviar())

        coVerify { api.crear("operador", match { it.id == "u-7" && it.conteo == 185 && it.fotoNombre == "muestra7.jpg" }) }
        coVerify(exactly = 0) { api.cambiarEstado(any(), any(), any()) }
        coVerify { muestraDao.marcarSincronizada("u-7") }
    }

    @Test
    fun enviar_muestraRevisada_enviaElCambioDeEstadoComoSupervisor() = runTest {
        val observada = Datos.muestra(estado = EstadoRevision.OBSERVADO).copy(comentarioSupervisor = "Repetir el conteo")
        coEvery { muestraDao.pendientes() } returns listOf(pendiente(observada))

        repositorio.enviar()

        coVerify { api.cambiarEstado("supervisor", "u-7", CambioEstadoEnvio(EstadoRevision.OBSERVADO, "Repetir el conteo")) }
    }

    @Test
    fun enviar_muestraCorregida_usaPut() = runTest {
        val corregida = Datos.muestra(estado = EstadoRevision.CORREGIDO).copy(usuarioCambio = "operador", observaciones = "")
        coEvery { muestraDao.pendientes() } returns listOf(pendiente(corregida))

        repositorio.enviar()

        coVerify { api.corregir("operador", "u-7", match { it.observaciones == null }) }
    }

    @Test
    fun enviar_siElServidorRechazaLosDatos_quedaPendiente() = runTest {
        coEvery { muestraDao.pendientes() } returns listOf(pendiente(Datos.muestra()))
        coEvery { api.crear(any(), any()) } throws errorHttp(400)

        assertEquals(0, repositorio.enviar())

        coVerify(exactly = 0) { muestraDao.marcarSincronizada(any()) }
    }

    @Test
    fun enviar_conflictoEnElEstado_igualSeMarcaSincronizada() = runTest {
        coEvery { muestraDao.pendientes() } returns listOf(pendiente(Datos.muestra(estado = EstadoRevision.VALIDADO)))
        coEvery { api.cambiarEstado(any(), any(), any()) } throws errorHttp(409)

        assertEquals(1, repositorio.enviar())

        coVerify { muestraDao.marcarSincronizada("u-7") }
    }

    @Test(expected = HttpException::class)
    fun enviar_errorDelServidor_seReintentaMasTarde() = runTest {
        coEvery { muestraDao.pendientes() } returns listOf(pendiente(Datos.muestra()))
        coEvery { api.crear(any(), any()) } throws errorHttp(500)

        repositorio.enviar()
    }

    @Test(expected = IOException::class)
    fun enviar_sinConexion_lanzaErrorParaReintentar() = runTest {
        coEvery { muestraDao.pendientes() } returns listOf(pendiente(Datos.muestra()))
        coEvery { api.crear(any(), any()) } throws IOException("sin red")

        repositorio.enviar()
    }

    @Test
    fun recibir_muestraNueva_laInsertaComoSincronizada() = runTest {
        coEvery { muestraDao.buscarPorUuid("u-7") } returns null
        coEvery { api.listar("operador") } returns listOf(remota())
        val insertada = slot<Muestra>()
        coEvery { muestraDao.insertar(capture(insertada)) } returns 20L

        assertEquals(1, repositorio.recibir())

        with(insertada.captured) {
            assertEquals("u-7", uuid)
            assertTrue(sincronizada)
            assertEquals(EstadoRevision.VALIDADO, estado)
            assertEquals(Datos.operador.id, operadorId)
            assertNull(fotoUri)
        }
    }

    @Test
    fun recibir_muestraSincronizadaConCambios_laActualizaYConservaLaFoto() = runTest {
        coEvery { muestraDao.buscarPorUuid("u-7") } returns Datos.muestra(sincronizada = true)
        coEvery { api.listar(any()) } returns listOf(remota(EstadoRevision.OBSERVADO))

        assertEquals(1, repositorio.recibir())

        coVerify {
            muestraDao.actualizar(match {
                it.id == 7L && it.estado == EstadoRevision.OBSERVADO && it.fotoUri == "file:///fotos/muestra7.jpg"
            })
        }
    }

    @Test
    fun recibir_noPisaCambiosLocalesNiDatosIguales() = runTest {
        val igual = Datos.muestra(sincronizada = true).copy(estado = EstadoRevision.VALIDADO)
        coEvery { api.listar(any()) } returns listOf(remota(), remota().copy(id = "u-8"))
        coEvery { muestraDao.buscarPorUuid("u-7") } returns igual
        coEvery { muestraDao.buscarPorUuid("u-8") } returns Datos.muestra(id = 8, uuid = "u-8", sincronizada = false)

        assertEquals(0, repositorio.recibir())

        coVerify(exactly = 0) { muestraDao.actualizar(any()) }
        coVerify(exactly = 0) { muestraDao.insertar(any()) }
    }

    @Test
    fun recibir_omiteUbicacionesOUsuariosDesconocidos() = runTest {
        coEvery { muestraDao.buscarPorUuid(any()) } returns null
        coEvery { api.listar(any()) } returns listOf(remota(), remota().copy(id = "u-9", operador = "otro"))
        coEvery { muestraDao.buscarUbicacion(any(), any(), any()) } returnsMany listOf(null, Ubicacion(1, 1, 1))
        coEvery { usuarioDao.buscarPorUsuario("otro") } returns null

        assertEquals(0, repositorio.recibir())
    }

    @Test
    fun recibir_ubicacionNueva_creaCentroTrenYLinea() = runTest {
        val catalogo = mockk<CatalogoDao>()
        val conCatalogo = SincronizacionRepository(muestraDao, usuarioDao, api, fotos, catalogo) { "operador" }
        coEvery { muestraDao.buscarPorUuid(any()) } returns null
        coEvery { muestraDao.buscarUbicacion(any(), any(), any()) } returns null
        coEvery { api.listar(any()) } returns listOf(remota().copy(tren = "Tren 9", linea = "Línea 30"))
        coEvery { catalogo.idCentro("Centro Ficticio Norte") } returns 1L
        coEvery { catalogo.idTren(1L, "Tren 9") } returns null
        coEvery { catalogo.insertarTren(any()) } returns 40L
        coEvery { catalogo.idLinea(40L, "Línea 30") } returns null
        coEvery { catalogo.insertarLinea(any()) } returns 500L
        val guardada = slot<Muestra>()
        coEvery { muestraDao.insertar(capture(guardada)) } returns 20L

        assertEquals(1, conCatalogo.recibir())
        assertEquals(Ubicacion(1, 40, 500), Ubicacion(guardada.captured.centroId, guardada.captured.trenId, guardada.captured.lineaId))
    }

    @Test
    fun recibir_centroNuevo_loCreaYNoAceptaNombresVacios() = runTest {
        val catalogo = mockk<CatalogoDao>()
        val conCatalogo = SincronizacionRepository(muestraDao, usuarioDao, api, fotos, catalogo) { "operador" }
        coEvery { muestraDao.buscarPorUuid(any()) } returns null
        coEvery { muestraDao.buscarUbicacion(any(), any(), any()) } returns null
        coEvery { api.listar(any()) } returns listOf(
            remota().copy(centro = "Centro Nuevo"),
            remota().copy(id = "u-a", centro = " "),
            remota().copy(id = "u-b", tren = ""),
            remota().copy(id = "u-c", linea = "")
        )
        coEvery { catalogo.idCentro("Centro Nuevo") } returns null
        coEvery { catalogo.insertarCentro(any()) } returns 7L
        coEvery { catalogo.idTren(7L, "Tren 1") } returns 8L
        coEvery { catalogo.idLinea(8L, "Línea 1") } returns 9L

        assertEquals(1, conCatalogo.recibir())
    }

    @Test
    fun recibir_guardaElAnalisisIaDelServidor() = runTest {
        coEvery { muestraDao.buscarPorUuid(any()) } returns null
        coEvery { api.listar(any()) } returns listOf(
            remota().copy(iaChoritos = 170, iaCholgas = 30, iaConfianza = "media", iaModelo = "gemini", iaAnalizadoPor = "supervisor", iaFecha = 99L)
        )
        val guardada = slot<Muestra>()
        coEvery { muestraDao.insertar(capture(guardada)) } returns 20L

        repositorio.recibir()

        val analisis = com.acuimuestra.app.data.model.AnalisisGuardado.desdeJson(guardada.captured.analisisIa)
        assertEquals(170, analisis?.choritos)
        assertEquals(15.0, analisis!!.porcentajeCholga, 0.0)
        assertEquals("supervisor", analisis.analizadoPor)
    }

    @Test
    fun aEnvio_incluyeLasCoordenadasGps() {
        val envio = pendiente(Datos.muestra().copy(latitud = -41.5, longitud = -72.9, precisionGpsM = 8.0)).aEnvio()

        assertEquals(-41.5, envio.latitud!!, 0.0)
        assertEquals(-72.9, envio.longitud!!, 0.0)
        assertEquals(8.0, envio.precisionGpsM!!, 0.0)
    }

    @Test
    fun recibir_conservaElGpsLocalSiElServidorNoLoTiene() = runTest {
        val local = Datos.muestra(estado = EstadoRevision.VALIDADO).copy(uuid = "u-7", sincronizada = true, latitud = -41.5, longitud = -72.9)
        coEvery { muestraDao.buscarPorUuid("u-7") } returns local
        coEvery { api.listar(any()) } returns listOf(remota(EstadoRevision.OBSERVADO))
        val actualizada = slot<Muestra>()
        coEvery { muestraDao.actualizar(capture(actualizada)) } just runs

        repositorio.recibir()

        assertEquals(-41.5, actualizada.captured.latitud!!, 0.0)
    }

    @Test
    fun calibreYEstimacion_viajanAlServidorYVuelven() = runTest {
        val medicion = "0.1,0.1,0.2,0.2,52.0"
        val envio = pendiente(
            Datos.muestra().copy(calibreMinMm = 41.0, calibreMaxMm = 63.0, enTallaPct = 47, pesoTotalKg = 250.0, medicionFoto = medicion)
        ).aEnvio()
        assertEquals(41.0, envio.calibreMinMm!!, 0.0)
        assertEquals(63.0, envio.calibreMaxMm!!, 0.0)
        assertEquals(47, envio.enTallaPct)
        assertEquals(250.0, envio.pesoTotalKg!!, 0.0)
        assertEquals(medicion, envio.medicionFoto)

        coEvery { muestraDao.buscarPorUuid("u-7") } returns null
        coEvery { api.listar(any()) } returns listOf(
            remota().copy(calibreMinMm = 41.0, calibreMaxMm = 63.0, enTallaPct = 47, pesoTotalKg = 250.0, medicionFoto = medicion)
        )
        val insertada = slot<Muestra>()
        coEvery { muestraDao.insertar(capture(insertada)) } returns 20L

        repositorio.recibir()

        assertEquals(47, insertada.captured.enTallaPct)
        assertEquals(medicion, insertada.captured.medicionFoto)
        assertEquals(63.0, insertada.captured.calibreMaxMm!!, 0.0)
    }

    @Test
    fun sincronizar_enviaYRecibe() = runTest {
        coEvery { muestraDao.pendientes() } returns listOf(pendiente(Datos.muestra()))
        coEvery { muestraDao.buscarPorUuid("u-7") } returns null
        coEvery { api.listar(any()) } returns listOf(remota())

        assertEquals(ResultadoSincronizacion(enviadas = 1, recibidas = 1), repositorio.sincronizar())
    }

    @Test
    fun enviar_conFoto_laSubeComoOperador() = runTest {
        coEvery { muestraDao.pendientes() } returns listOf(pendiente(Datos.muestra()))
        coEvery { fotos.leerParaEnviar("file:///fotos/muestra7.jpg") } returns byteArrayOf(1, 2, 3)

        repositorio.enviar()

        coVerify { api.subirFoto("operador", "u-7", match { it.contentLength() == 3L }) }
        coVerify { muestraDao.marcarSincronizada("u-7") }
    }

    @Test
    fun enviar_fotoIlegible_noLaSubePeroSincronizaLosDatos() = runTest {
        coEvery { muestraDao.pendientes() } returns listOf(pendiente(Datos.muestra()))

        assertEquals(1, repositorio.enviar())

        coVerify(exactly = 0) { api.subirFoto(any(), any(), any()) }
    }

    @Test
    fun enviar_sinFoto_noIntentaLeerla() = runTest {
        coEvery { muestraDao.pendientes() } returns listOf(pendiente(Datos.muestra().copy(fotoUri = null)))

        repositorio.enviar()

        coVerify(exactly = 0) { fotos.leerParaEnviar(any()) }
    }

    @Test
    fun recibir_muestraConFoto_laDescargaYLaGuarda() = runTest {
        coEvery { muestraDao.buscarPorUuid("u-7") } returns null
        coEvery { api.listar(any()) } returns listOf(remota().copy(tieneFoto = true))
        coEvery { api.descargarFoto("operador", "u-7") } returns "jpg".toResponseBody(null)
        coEvery { fotos.guardarRecibida("u-7", any()) } returns "content://fotos/remota_u-7.jpg"
        val insertada = slot<Muestra>()
        coEvery { muestraDao.insertar(capture(insertada)) } returns 20L

        repositorio.recibir()

        assertEquals("content://fotos/remota_u-7.jpg", insertada.captured.fotoUri)
    }

    @Test
    fun recibir_fotoNoDisponible_insertaSinFoto() = runTest {
        coEvery { muestraDao.buscarPorUuid(any()) } returns null
        coEvery { api.listar(any()) } returns listOf(
            remota().copy(tieneFoto = true),
            remota().copy(id = "u-8", tieneFoto = true)
        )
        coEvery { api.descargarFoto(any(), "u-7") } throws errorHttp(404)
        coEvery { api.descargarFoto(any(), "u-8") } throws IOException("sin red")
        val insertadas = mutableListOf<Muestra>()
        coEvery { muestraDao.insertar(capture(insertadas)) } returns 20L

        assertEquals(2, repositorio.recibir())

        assertTrue(insertadas.all { it.fotoUri == null })
    }

    @Test
    fun recibir_conFotoLocal_noLaDescargaDeNuevo() = runTest {
        coEvery { muestraDao.buscarPorUuid("u-7") } returns Datos.muestra(sincronizada = true)
        coEvery { api.listar(any()) } returns listOf(remota().copy(tieneFoto = true))

        repositorio.recibir()

        coVerify(exactly = 0) { api.descargarFoto(any(), any()) }
    }

    @Test
    fun enviar_muestraRevisada_usaElSupervisorQueLaReviso() = runTest {
        val validada = Datos.muestra(estado = EstadoRevision.VALIDADO).copy(revisadoPor = "supervisora2", usuarioCambio = "operador")
        coEvery { muestraDao.pendientes() } returns listOf(pendiente(validada))

        repositorio.enviar()

        coVerify { api.cambiarEstado("supervisora2", "u-7", any()) }
    }

    @Test
    fun recibir_guardaQuienRevisoLaMuestra() = runTest {
        coEvery { muestraDao.buscarPorUuid("u-7") } returns null
        coEvery { api.listar(any()) } returns listOf(remota().copy(revisadoPor = "supervisor"))
        val insertada = slot<Muestra>()
        coEvery { muestraDao.insertar(capture(insertada)) } returns 20L

        repositorio.recibir()

        assertEquals("supervisor", insertada.captured.revisadoPor)
    }
}

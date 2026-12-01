package com.acuimuestra.app.data.model

import com.acuimuestra.app.data.remote.AnalisisIa
import com.acuimuestra.app.data.remote.MuestraRemota
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalisisGuardadoTest {

    private val base = AnalisisGuardado(
        choritos = 180, cholgas = 20, porcentajeCholga = 10.0, confianza = "alta", calidadFoto = "buena",
        recomendacion = "Revisar cholgas en la línea.", modelo = "gemini", analizadoPor = "supervisor", fecha = 5
    )

    @Test
    fun json_idaYVuelta() {
        assertEquals(base, AnalisisGuardado.desdeJson(base.aJson()))
        assertNull(AnalisisGuardado.desdeJson(null))
        assertNull(AnalisisGuardado.desdeJson(""))
        assertNull(AnalisisGuardado.desdeJson("no es json"))
    }

    @Test
    fun porcentaje_seCalculaSobreElTotal() {
        assertEquals(10.0, AnalisisGuardado.porcentaje(180, 20), 0.0)
        assertEquals(0.0, AnalisisGuardado.porcentaje(0, 0), 0.0)
    }

    @Test
    fun requiereRevision_segunDiferenciaCholgaCalidadYConfianza() {
        val limpio = base.copy(cholgas = 0, porcentajeCholga = 0.0)
        assertFalse(limpio.requiereRevision(185))
        assertTrue(limpio.requiereRevision(100))
        assertTrue(base.requiereRevision(185))
        assertTrue(limpio.copy(calidadFoto = "mala").requiereRevision(185))
        assertTrue(limpio.copy(confianza = "baja").requiereRevision(185))
        assertEquals(
            listOf("el conteo difiere más de 20 %", "hay 10,0 % de cholga", "la foto no permite contar bien", "la IA tiene baja confianza"),
            base.copy(calidadFoto = "mala", confianza = "baja").motivosRevision(100)
        )
        assertNull(limpio.diferenciaPorcentaje(0))
        assertEquals(2.7, limpio.diferenciaPorcentaje(185)!!, 0.0)
    }

    @Test
    fun textoComentario_resumeElAnalisis() {
        assertEquals(
            "Análisis IA: 180 choritos y 20 cholgas (10,0 % cholga), confianza alta, foto buena. Revisar cholgas en la línea.",
            base.textoComentario()
        )
        assertEquals(
            "Análisis IA: 5 choritos y 0 cholgas (0,0 % cholga).",
            AnalisisGuardado(choritos = 5).textoComentario()
        )
    }

    @Test
    fun respuestaNueva_seConvierteConTodosLosDatos() {
        val ia = AnalisisIa(
            180, true, "buena", "ok", 185, 2.7, true, "gemini",
            conteoChoritos = 180, conteoCholgas = 20, porcentajeCholga = 10.0, confianza = "alta",
            motivoCalidad = "Buena luz", recomendacion = "Validar", analizadoPor = "analista", fechaAnalisis = 9
        )
        val g = ia.aGuardado("supervisor", ahora = 1)
        assertEquals(20, g.cholgas)
        assertEquals("analista", g.analizadoPor)
        assertEquals(9L, g.fecha)
        assertEquals("Buena luz", g.motivoCalidad)
    }

    @Test
    fun respuestaAntigua_usaValoresDeRespaldo() {
        val g = AnalisisIa(150, true, "regular", "Se ven cholgas", 185, 18.9, true, "groq").aGuardado("supervisor", ahora = 7)
        assertEquals(150, g.choritos)
        assertEquals(1, g.cholgas)
        assertEquals("supervisor", g.analizadoPor)
        assertEquals(7L, g.fecha)
        assertEquals("Se ven cholgas", g.recomendacion)
        assertEquals(0, AnalisisIa(10, false, "buena", "", 10, 0.0, false, "g").aGuardado(null, 1).cholgas)
    }

    @Test
    fun muestraRemota_sinAnalisisDevuelveNulo() {
        val remota = MuestraRemota(
            id = "u", centro = "C", tren = "T", linea = "L", operador = "operador", fechaHora = 1,
            horaVerificada = true, tramoCm = 20, conteo = 10, observaciones = null, calibrePromedioMm = null,
            pesoGramos = null, estado = EstadoRevision.PENDIENTE, comentarioSupervisor = null
        )
        assertNull(remota.analisis())
        assertNull(remota.copy(iaChoritos = 5).analisis())
        assertEquals(0, remota.copy(iaChoritos = 5, iaFecha = 3).analisis()?.cholgas)
    }

    @Test
    fun conDetector_laDiferenciaUsaElConteoAutomatico() {
        val conDetector = base.copy(cholgas = 0, porcentajeCholga = 0.0, detector = 49)
        assertEquals(2.0, conDetector.diferenciaPorcentaje(50)!!, 0.0)
        assertEquals(49, conDetector.conteoReferencia)
        assertTrue(conDetector.textoComentario().startsWith("Detector YOLO: 49 choritos. Análisis IA: 180 choritos"))
        assertEquals(180, base.conteoReferencia)
    }

    @Test
    fun detectorViajaDesdeLaRespuestaYElServidor() {
        val ia = AnalisisIa(40, false, "buena", "", 50, 20.0, false, "g", conteoDetector = 48)
        assertEquals(48, ia.aGuardado(null, 1).detector)
        val remota = MuestraRemota(
            id = "u", centro = "C", tren = "T", linea = "L", operador = "operador", fechaHora = 1,
            horaVerificada = true, tramoCm = 20, conteo = 10, observaciones = null, calibrePromedioMm = null,
            pesoGramos = null, estado = EstadoRevision.PENDIENTE, comentarioSupervisor = null,
            iaChoritos = 40, iaFecha = 3, iaConteoDetector = 47
        )
        assertEquals(47, remota.analisis()?.detector)
    }
}

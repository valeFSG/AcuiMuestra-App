package com.acuimuestra.app.ui

import com.acuimuestra.app.Datos
import com.acuimuestra.app.calculo.Jornada
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReporteJornadaTest {

    private fun dato(lista: List<Pair<String, String>>, clave: String) = lista.firstOrNull { it.first == clave }?.second

    @Test
    fun datosMuestra_incluyeCalibreRangosPesoYTiempo() {
        val m = Datos.detalle().copy(
            conteo = 40, calibrePromedioMm = 52.4, calibreMinMm = 41.0, calibreMaxMm = 63.5, enTallaPct = 75,
            pesoGramos = null, pesoEstimadoG = 800.0, duracionSeg = 72, urgente = true,
            medicionFoto = "0.1,0.1,0.2,0.2,50.0;0.3,0.1,0.4,0.2,45.0"
        )
        val d = ReporteJornada.datosMuestra(m)
        assertEquals("40 choritos", dato(d, "Conteo"))
        assertEquals("52,4 mm (41,0–63,5 mm)", dato(d, "Calibre"))
        assertEquals("75 %", dato(d, "En talla (50–60 mm)"))
        assertEquals("< 40: 0 · 40–50: 1 · 50–60: 1 · > 60: 0", dato(d, "Por rango (mm)"))
        assertEquals("800 g (estimado por calibre)", dato(d, "Peso"))
        assertEquals("50", dato(d, "Choritos por kg"))
        assertEquals("1 min 12 s", dato(d, "Tiempo de registro"))
        assertTrue(dato(d, "Estado")!!.endsWith("urgente"))
    }

    @Test
    fun datosMuestra_sinMedicion_omiteLoQueNoHay() {
        val m = Datos.detalle().copy(calibrePromedioMm = null, pesoGramos = null, pesoEstimadoG = null, observaciones = "")
        val d = ReporteJornada.datosMuestra(m)
        assertNull(dato(d, "Calibre"))
        assertNull(dato(d, "Peso"))
        assertNull(dato(d, "Por rango (mm)"))
        assertNull(dato(d, "Observaciones"))
    }

    @Test
    fun indicadores_delResumen() {
        val r = Jornada.resumir(listOf(Datos.resumen(1), Datos.resumen(2)))
        val i = ReporteJornada.indicadores(r)
        assertEquals("2", dato(i, "Muestras"))
        assertEquals("—", dato(i, "Calibre promedio"))
        assertEquals(8, i.size)
    }
}

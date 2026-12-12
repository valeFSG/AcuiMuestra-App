package com.acuimuestra.app.ui

import com.acuimuestra.app.Datos
import com.acuimuestra.app.data.model.EstadoRevision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReporteMuestraTest {

    private fun dato(secciones: List<SeccionReporte>, etiqueta: String) =
        secciones.flatMap { it.datos }.first { it.first == etiqueta }.second

    @Test
    fun muestraPendiente_incluyeTodasSusCaracteristicas() {
        val s = ReporteMuestra.secciones(Datos.detalle())

        assertEquals(listOf("Identificación", "Ubicación", "Medición", "Estimación por peso", "Responsables"), s.map { it.titulo })
        assertEquals("154", dato(s, "Choritos por kg"))
        assertEquals("Centro Ficticio Sur", dato(s, "Centro de cultivo"))
        assertEquals("Tren 1 · Línea 2", dato(s, "Tren · Línea"))
        assertEquals("Sin GPS", dato(s, "Coordenadas GPS"))
        assertEquals("30 cm", dato(s, "Tramo muestreado"))
        assertEquals("185 individuos", dato(s, "Conteo"))
        assertTrue(dato(s, "Calibre promedio").startsWith("42"))
        assertEquals("Operador", dato(s, "Registrada por"))
        assertEquals("Pendiente de revisión", dato(s, "Revisada por"))
        assertEquals("Normal", dato(s, "Prioridad"))
    }

    @Test
    fun muestraValidadaUrgenteConGps_muestraRevisorYMapa() {
        val m = Datos.detalle(EstadoRevision.VALIDADO, "Conteo correcto").copy(
            revisorNombre = "Andrea", urgente = true, latitud = -41.4, longitud = -72.9,
            calibreMinMm = 31.0, calibreMaxMm = 54.0, pesoGramos = null
        )
        val s = ReporteMuestra.secciones(m)

        assertEquals("Andrea", dato(s, "Revisada por"))
        assertEquals("Validada", dato(s, "Resultado"))
        assertEquals("Conteo correcto", dato(s, "Comentario del supervisor"))
        assertEquals("Urgente", dato(s, "Prioridad"))
        assertTrue(dato(s, "Mapa").startsWith("https://maps.google.com/?q=-41.4"))
        assertTrue(dato(s, "Calibre mín – máx").contains("–"))
        assertEquals("No registrado", dato(s, "Peso muestra"))
        assertTrue(s.none { it.titulo == "Estimación por peso" })
    }

    @Test
    fun conCalibreDeTodos_incluyeRangosYEstimacion() {
        val m = Datos.detalle().copy(
            conteo = 40, pesoGramos = 1000.0, pesoTotalKg = 250.0, enTallaPct = 75,
            medicionFoto = "0.1,0.1,0.2,0.2,50.0;0.3,0.1,0.4,0.2,60.0;0.1,0.4,0.2,0.5,40.0;0.5,0.4,0.6,0.5,50.0"
        )
        val s = ReporteMuestra.secciones(m)

        assertEquals("75 %", dato(s, "En talla (50–60 mm)"))
        assertEquals("< 40: 0 · 40–50: 1 · 50–60: 3 · > 60: 0 (4 medidos)", dato(s, "Calibre por rango (mm)"))
        assertEquals("40", dato(s, "Choritos por kg"))
        assertTrue(dato(s, "Total estimado").startsWith("10000 choritos en 250"))
        assertEquals("7500 choritos", dato(s, "En talla estimados"))
    }
}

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

        assertEquals(listOf("Identificación", "Ubicación", "Medición", "Responsables"), s.map { it.titulo })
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
        assertEquals("No registrado", dato(s, "Peso"))
    }
}

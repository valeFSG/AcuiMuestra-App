package com.acuimuestra.app.ui

import com.acuimuestra.app.Datos
import com.acuimuestra.app.data.model.EstadoRevision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportadorPdfTest {

    @Test
    fun resumen_incluyeTodasOrdenadasPorFecha() {
        val muestras = listOf(
            Datos.resumen(3, EstadoRevision.VALIDADO),
            Datos.resumen(2, EstadoRevision.PENDIENTE),
            Datos.resumen(1, EstadoRevision.VALIDADO),
            Datos.resumen(4, EstadoRevision.CORREGIDO)
        )

        val resumen = ExportadorPdf.resumen(muestras)

        assertEquals(listOf(1L, 2L, 3L, 4L), resumen.muestras.map { it.id })
        assertEquals(410, resumen.totalIndividuos)
        assertEquals(102, resumen.promedioConteo)
        assertEquals(2, resumen.porEstado[EstadoRevision.VALIDADO])
        assertEquals(1, resumen.porEstado[EstadoRevision.PENDIENTE])
        assertEquals(1, resumen.porEstado[EstadoRevision.CORREGIDO])
    }

    @Test
    fun resumen_sinMuestras_quedaEnCero() {
        val resumen = ExportadorPdf.resumen(emptyList())

        assertTrue(resumen.muestras.isEmpty())
        assertEquals(0, resumen.totalIndividuos)
        assertEquals(0, resumen.promedioConteo)
    }
}
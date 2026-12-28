package com.acuimuestra.app.calculo

import com.acuimuestra.app.Datos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RendimientoTest {

    @Test
    fun pesos_seLeenYSeCodifican() {
        assertEquals(listOf(480.0, 520.5), Rendimiento.pesos("480; 520,5;;x;-3"))
        assertEquals(emptyList<Double>(), Rendimiento.pesos(null))
        assertEquals("480;520.5", Rendimiento.codificar(listOf(480.0, 520.5, 0.0)))
        assertNull(Rendimiento.codificar(emptyList()))
    }

    @Test
    fun malla_de1Metro_seLlevaACuelgaDe8Metros() {
        val b = Rendimiento.calcular(
            conteo = 300, tramoCm = 100, largoCuelgaM = null, pesoMallaG = 5200.0,
            pesosSubmuestras = listOf(1600.0, 1700.0, 1600.0), pesoChoritosG = null, mermaG = 300.0, mermaUnidades = 10
        )
        assertEquals(4900.0, b.sumaSubmuestrasG!!, 0.01)
        assertEquals(3, b.submuestras)
        assertEquals(5200.0, b.procesadoG!!, 0.01)
        assertEquals(100, b.avancePct)
        assertEquals(0.0, b.diferenciaG!!, 0.01)
        assertEquals(5.8, b.mermaPct!!, 0.01)
        assertEquals(300.0, b.mermaGPorMetro!!, 0.01)
        assertEquals(2.4, b.mermaKgPorCuelga!!, 0.01)
        assertEquals(300, b.choritosPorMetro)
        assertEquals(2400, b.choritosPorCuelga)
        assertEquals(4.9, b.kgPorMetro!!, 0.01)
        assertEquals(39.2, b.kgPorCuelga!!, 0.01)
        assertNull(b.choritosEstimadosMalla)
        assertEquals(8.0, b.largoCuelgaM, 0.0)
        assertFalse(b.vacio)
    }

    @Test
    fun tramoDe20cm_yCuelgaEditable() {
        val b = Rendimiento.calcular(60, 20, 6.0, null, emptyList(), 400.0, 40.0, null)
        assertEquals(300, b.choritosPorMetro)
        assertEquals(1800, b.choritosPorCuelga)
        assertEquals(200.0, b.mermaGPorMetro!!, 0.01)
        assertEquals(1.2, b.mermaKgPorCuelga!!, 0.01)
        assertEquals(2.0, b.kgPorMetro!!, 0.01)
        assertEquals(12.0, b.kgPorCuelga!!, 0.01)
        assertEquals(9.1, b.mermaPct!!, 0.01)
        assertNull(b.avancePct)
    }

    @Test
    fun mallaIncompleta_estimaLosChoritosQueFaltan() {
        val b = Rendimiento.calcular(100, 100, 8.0, 2000.0, listOf(1000.0), null, null, null)
        assertEquals(50, b.avancePct)
        assertEquals(1000.0, b.diferenciaG!!, 0.01)
        assertEquals(200, b.choritosEstimadosMalla)
    }

    @Test
    fun sinDatos_balanceVacio() {
        val b = Rendimiento.calcular(0, 0, 0.0, null, emptyList(), null, null, null)
        assertTrue(b.vacio)
        assertNull(b.procesadoG)
        assertNull(b.choritosPorMetro)
        assertNull(b.kgPorMetro)
        assertEquals(Rendimiento.LARGO_CUELGA_M, b.largoCuelgaM, 0.0)
    }

    @Test
    fun de_usaLosCamposDeLaMuestra() {
        val m = Datos.resumen(1).copy(
            conteo = 120, tramoCm = 30, pesoMallaG = 1500.0, pesosSubmuestras = "700;650",
            mermaPesoG = 150.0, mermaRotos = 4, mermaVacios = 3, mermaOtros = null, largoCuelgaM = 8.0
        )
        val b = Rendimiento.de(m)
        assertEquals(1350.0, b.sumaSubmuestrasG!!, 0.01)
        assertEquals(7, b.mermaUnidades)
        assertEquals(400, b.choritosPorMetro)
        assertEquals(4.5, b.kgPorMetro!!, 0.01)
        assertNull(Rendimiento.de(Datos.resumen(2).copy(mermaRotos = null, mermaVacios = null, mermaOtros = null)).mermaUnidades)
    }

    @Test
    fun tipoNormalizado_porDefectoEsDensidad() {
        assertEquals("Densidad", Rendimiento.tipoNormalizado(null))
        assertEquals("Densidad", Rendimiento.tipoNormalizado("  "))
        assertEquals("Cuelga patrón", Rendimiento.tipoNormalizado(" Cuelga patrón "))
    }

    @Test
    fun evolucion_calculaCrecimientoMensual() {
        val dia = 86_400_000L
        val enero = Datos.resumen(1).copy(fechaHora = 0L, calibrePromedioMm = 40.0, enTallaPct = 20, pesoGramos = 1000.0, conteo = 100)
        val febrero = Datos.resumen(2).copy(fechaHora = 30 * dia, calibrePromedioMm = 44.0, enTallaPct = 45, pesoGramos = 1000.0, conteo = 80)
        val mismoDia = Datos.resumen(3).copy(fechaHora = 30 * dia + 1000, calibrePromedioMm = 44.5)
        val sinCalibre = Datos.resumen(4).copy(fechaHora = 60 * dia, calibrePromedioMm = null)
        val puntos = Rendimiento.evolucion(listOf(febrero, enero, mismoDia, sinCalibre))
        assertEquals(4, puntos.size)
        assertNull(puntos[0].crecimientoMm)
        assertEquals(4.0, puntos[1].crecimientoMm!!, 0.01)
        assertEquals(4.1, puntos[1].mmPorMes!!, 0.01)
        assertEquals(45, puntos[1].enTallaPct)
        assertEquals(80, puntos[1].porKg)
        assertEquals(0.5, puntos[2].crecimientoMm!!, 0.01)
        assertNull(puntos[2].mmPorMes)
        assertNull(puntos[3].crecimientoMm)
    }
}

package com.acuimuestra.app.calculo

import com.acuimuestra.app.data.model.DatoPeso
import com.acuimuestra.app.data.model.EstadoRevision
import com.acuimuestra.app.data.model.MuestraResumen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import kotlin.math.pow
import kotlin.random.Random

class CalculoTest {

    @Test
    fun siguienteLinea_subeElUltimoNumero() {
        assertEquals("py404", NombreLinea.siguiente("py403"))
        assertEquals("L10", NombreLinea.siguiente(" L09 "))
        assertEquals("L100", NombreLinea.siguiente("L99"))
        assertEquals("T2-L8", NombreLinea.siguiente("T2-L7"))
        assertEquals("Línea norte", NombreLinea.siguiente("Línea norte"))
    }

    @Test
    fun duracion_enTexto() {
        assertEquals("—", duracionTexto(null))
        assertEquals("—", duracionTexto(-1))
        assertEquals("45 s", duracionTexto(45))
        assertEquals("2 min", duracionTexto(120))
        assertEquals("1 min 12 s", duracionTexto(72))
    }

    private fun texto(largos: List<Double>) = largos.joinToString(";") { String.format(Locale.US, "0.1,0.1,0.2,0.2,%.1f", it) }

    @Test
    fun pesoPorCalibre_recuperaLaCurvaYEstima() {
        val r = Random(3)
        val a = 0.00012
        val b = 2.9
        val datos = (1..8).map {
            val largos = List(40) { 38.0 + r.nextDouble() * 26.0 }
            val peso = largos.sumOf { a * it.pow(b) } * (1.0 + (r.nextDouble() - 0.5) * 0.04)
            DatoPeso(peso, texto(largos), 40)
        }
        val ajuste = PesoPorCalibre.ajustar(datos)!!
        assertEquals(8, ajuste.muestras)
        assertTrue(ajuste.errorPct < 5.0)
        val nuevos = List(40) { 45.0 + r.nextDouble() * 15.0 }
        val real = nuevos.sumOf { a * it.pow(b) }
        val estimado = PesoPorCalibre.estimarGramos(ajuste, nuevos, 40)!!
        assertEquals(real, estimado, real * 0.06)
        val mitad = PesoPorCalibre.estimarGramos(ajuste, nuevos.take(20), 40)!!
        assertEquals(estimado, mitad, estimado * 0.1)
    }

    @Test
    fun pesoPorCalibre_sinDatosSuficientes_esNulo() {
        val pocos = (1..4).map { DatoPeso(500.0, texto(List(10) { 50.0 }), 10) }
        assertNull(PesoPorCalibre.ajustar(pocos))
        val sinMedidas = (1..6).map { DatoPeso(500.0, texto(List(3) { 50.0 }), 10) }
        assertNull(PesoPorCalibre.ajustar(sinMedidas))
        val ajuste = AjustePeso(0.0001, 3.0, 5, 4.0)
        assertNull(PesoPorCalibre.estimarGramos(ajuste, List(3) { 50.0 }, 10))
        assertNull(PesoPorCalibre.estimarGramos(ajuste, List(10) { 50.0 }, 0))
    }

    private fun m(id: Long, hora: Long, linea: String, conteo: Int, calibre: Double?, talla: Int?, peso: Double?, estimado: Double?, seg: Int?) =
        MuestraResumen(
            id = id, fechaHora = hora, conteo = conteo, estado = EstadoRevision.PENDIENTE, centroNombre = "Centro",
            trenNombre = "T1", lineaNombre = linea, operadorNombre = "Vale", sincronizada = false,
            calibrePromedioMm = calibre, enTallaPct = talla, pesoGramos = peso, pesoEstimadoG = estimado, duracionSeg = seg
        )

    @Test
    fun jornada_resumePorLineaYTotal() {
        val lista = listOf(
            m(1, 3_000, "py403", 50, 52.0, 40, 1000.0, null, 60),
            m(2, 1_000, "py403", 60, 54.0, 60, null, 1200.0, 80),
            m(3, 5_000, "py404", 40, null, null, null, null, null)
        )
        val r = Jornada.resumir(lista)
        assertEquals(3, r.muestras)
        assertEquals(150, r.choritos)
        assertEquals(1_000L, r.inicio)
        assertEquals(5_000L, r.fin)
        assertEquals(70, r.tiempoSeg)
        assertEquals(51, r.porHora)
        assertEquals(50, r.porKg)
        assertEquals(2, r.lineas.size)
        with(r.lineas.first { it.linea == "py403" }) {
            assertEquals(2, muestras)
            assertEquals(53.0, calibreMm!!, 0.0)
            assertEquals(50, enTallaPct)
        }
        with(r.lineas.first { it.linea == "py404" }) {
            assertNull(calibreMm)
            assertNull(porKg)
            assertNull(tiempoSeg)
        }
        val vacia = Jornada.resumir(emptyList())
        assertEquals(0, vacia.muestras)
        assertNull(vacia.porHora)
        assertNull(Jornada.porKg(m(4, 0, "x", 0, null, null, 1000.0, null, null)))
        assertNotNull(Jornada.porKg(m(4, 0, "x", 10, null, null, 1000.0, null, null)))
    }

    @Test
    fun metodologia_calculaIndicadores() {
        assertNull(Metodologia.desviacion(listOf(50.0)))
        assertEquals(2.0, Metodologia.desviacion(listOf(48.0, 50.0, 52.0))!!, 0.001)
        assertNull(Metodologia.pesoUnitario(0, 10.0))
        assertNull(Metodologia.desprendimiento(5, 3))
        val i = Metodologia.calcular(List(30) { 55.0 }, 80, 100, null, null, null, null)
        assertEquals(30, i.medidos)
        assertEquals(20, i.fueraCalibrePct)
        assertFalse(i.pocosMedidos)
        assertNull(i.diferenciaPesoPct)
        assertTrue(Metodologia.calcular(emptyList(), null, null, null, null, null, null).vacio)
        val g = Metodologia.guardado(12, 52.0, 3.1, 70, 50, 600.0, 10, 130.0, 5)
        assertEquals(30, g.fueraCalibrePct)
        assertTrue(g.pocosMedidos)
        assertEquals(10.0, g.desprendimientoPct!!, 0.001)
        assertEquals(8, g.diferenciaPesoPct)
        assertNull(Metodologia.guardado(0, 52.0, 3.1, 70, 50, null, null, null, null).promedioMm)
    }

    @Test
    fun metodologia_variacionYRendimiento() {
        assertEquals(10, Metodologia.variacion(50.0, 5.0))
        assertNull(Metodologia.variacion(null, 5.0))
        assertEquals(1.6, Metodologia.kgPorMetro(480.0, 30)!!, 0.001)
        assertNull(Metodologia.kgPorMetro(480.0, 0))
        val i = Metodologia.guardado(40, 50.0, 5.0, 50, 40, 480.0, null, null, null, 30)
        assertEquals(10, i.variacionPct)
        assertEquals(0.8, i.kgComercialPorMetro!!, 0.001)
        val d = Interpretacion.muestra(55, 50.0, 50, 40, 40, 83, i)
        assertEquals(EstadoTalla.BAJO_TALLA, d.estado)
        assertTrue(d.frases.first().startsWith("Calibre promedio 5,0 cm (50,0 mm)"))
        assertTrue(d.frases.any { it.startsWith("Rendimiento: 1,60 kg") })
        assertEquals(EstadoTalla.EN_TALLA, Interpretacion.estado(56.0, 55))
        assertEquals(EstadoTalla.SIN_CALIBRE, Interpretacion.estado(null, 55))
    }

    @Test
    fun jornada_sinPesoMuestra_usaPesoUnitarioYDaDensidad() {
        val m = m(9, 1_000, "PT2B02", 50, 48.0, 35, null, null, 60).copy(tramoCm = 20,
            individuosPesados = 20, pesoIndividuosG = 220.0)
        assertEquals(550.0, Jornada.pesoMuestra(m)!!, 0.01)
        assertTrue(Jornada.pesoEsEstimado(m))
        assertEquals(90.9, Jornada.porKg(m)!!, 0.1)
        assertEquals(250.0, Jornada.densidad(m)!!, 0.01)
        val r = Jornada.resumir(listOf(m))
        assertEquals(91, r.porKg)
        assertEquals(250, r.densidad)
        assertEquals(2.75, r.lineas.single().kgPorMetro!!, 0.001)
        assertNull(Metodologia.porKg(null, 10))
    }
}

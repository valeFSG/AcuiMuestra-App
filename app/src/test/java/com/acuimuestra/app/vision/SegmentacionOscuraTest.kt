package com.acuimuestra.app.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class SegmentacionOscuraTest {

    private val ancho = 800
    private val alto = 600
    private val fondo = 0xFFD8C8A8.toInt()
    private val oscuro = 0xFF15151E.toInt()

    private fun lienzo() = IntArray(ancho * alto) { fondo }

    private fun elipse(img: IntArray, cx: Double, cy: Double, largo: Double, grosor: Double, grados: Double) {
        val t = Math.toRadians(grados)
        for (y in 0 until alto) for (x in 0 until ancho) {
            val dx = x - cx; val dy = y - cy
            val u = dx * cos(t) + dy * sin(t); val v = -dx * sin(t) + dy * cos(t)
            if ((u / (largo / 2)) * (u / (largo / 2)) + (v / (grosor / 2)) * (v / (grosor / 2)) <= 1.0) img[y * ancho + x] = oscuro
        }
    }

    private fun rectangulo(img: IntArray, x0: Int, y0: Int, x1: Int, y1: Int, color: Int = oscuro) {
        for (y in y0 until y1) for (x in x0 until x1) img[y * ancho + x] = color
    }

    @Test
    fun cuentaChoritosSeparadosYMideSuLargo() {
        val img = lienzo()
        val angulos = listOf(0.0, 30.0, 60.0, 90.0, 120.0, 150.0)
        angulos.forEachIndexed { i, g -> elipse(img, 120.0 + (i % 3) * 250, 150.0 + (i / 3) * 280, 110.0, 50.0, g) }
        val r = SegmentacionOscura.analizar(img, ancho, alto)
        assertTrue(r.fondoClaro)
        assertEquals(6, r.cajas.size)
        assertTrue(r.cajas.all { it.grupo == 1 })
        r.cajas.forEach { assertEquals(110.0, it.largoPx.toDouble(), 6.0) }
        assertNull(r.referencia)
    }

    @Test
    fun separaDosChoritosQueSeTocan() {
        val img = lienzo()
        elipse(img, 300.0, 300.0, 120.0, 55.0, 0.0)
        elipse(img, 300.0, 350.0, 120.0, 55.0, 0.0)
        elipse(img, 600.0, 150.0, 120.0, 55.0, 90.0)
        elipse(img, 600.0, 450.0, 120.0, 55.0, 45.0)
        elipse(img, 120.0, 120.0, 120.0, 55.0, 20.0)
        val r = SegmentacionOscura.analizar(img, ancho, alto)
        assertEquals(5, r.cajas.sumOf { it.grupo })
    }

    @Test
    fun detectaElCuadradoDeReferenciaYLoUsaDeEscala() {
        val img = lienzo()
        elipse(img, 200.0, 200.0, 110.0, 50.0, 20.0)
        elipse(img, 450.0, 200.0, 110.0, 50.0, 70.0)
        elipse(img, 300.0, 420.0, 110.0, 50.0, 0.0)
        rectangulo(img, 560, 380, 640, 460)
        val r = SegmentacionOscura.analizar(img, ancho, alto)
        assertEquals(3, r.cajas.size)
        assertNotNull(r.referencia)
        assertEquals(20.0, r.pxPorCmReferencia!!, 1.0)
    }

    @Test
    fun ignoraLoQueTocaElBordeYLoMuyChico() {
        val img = lienzo()
        elipse(img, 300.0, 300.0, 110.0, 50.0, 0.0)
        elipse(img, 500.0, 300.0, 110.0, 50.0, 0.0)
        rectangulo(img, 0, 560, ancho, alto)
        rectangulo(img, 700, 100, 706, 106)
        val r = SegmentacionOscura.analizar(img, ancho, alto)
        assertEquals(2, r.cajas.size)
    }

    @Test
    fun fondoOscuroOImagenVacia() {
        val negro = IntArray(ancho * alto) { 0xFF101010.toInt() }
        val r = SegmentacionOscura.analizar(negro, ancho, alto)
        assertFalse(r.fondoClaro)
        assertTrue(r.cajas.isEmpty())
        assertTrue(SegmentacionOscura.analizar(IntArray(0), 0, 0).cajas.isEmpty())
        assertTrue(SegmentacionOscura.analizar(lienzo(), ancho, alto).cajas.isEmpty())
    }

    @Test
    fun unir_agregaLoQueElDetectorVioConSeguridadYNoDuplica() {
        val seg = ResultadoSegmentacion(
            listOf(Caja(100f, 100f, 200f, 150f), Caja(300f, 100f, 400f, 150f)),
            Caja(600f, 400f, 680f, 480f), 20.0, true
        )
        val yolo = listOf(
            Caja(105f, 102f, 198f, 148f, 0.9f),
            Caja(500f, 100f, 600f, 150f, 0.8f),
            Caja(500f, 300f, 600f, 350f, 0.3f),
            Caja(0f, 0f, 800f, 600f, 0.9f),
            Caja(601f, 401f, 679f, 479f, 0.99f)
        )
        val unidas = SegmentacionOscura.unir(seg, yolo)
        assertEquals(3, unidas.size)
        assertEquals(500f, unidas.last().x1, 0f)
        assertEquals(yolo, SegmentacionOscura.unir(seg.copy(fondoClaro = false), yolo))
        assertEquals(yolo, SegmentacionOscura.unir(seg.copy(cajas = emptyList()), yolo))
    }
}

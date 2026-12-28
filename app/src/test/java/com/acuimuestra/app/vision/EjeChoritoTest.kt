package com.acuimuestra.app.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

class EjeChoritoTest {

    private val ancho = 400
    private val alto = 300

    private fun elipse(cx: Double, cy: Double, largo: Double, grosor: Double, grados: Double, fondo: Int = 210, tono: Int = 30): IntArray {
        val t = Math.toRadians(grados)
        return IntArray(ancho * alto) { i ->
            val dx = i % ancho - cx
            val dy = i / ancho - cy
            val u = dx * cos(t) + dy * sin(t)
            val v = -dx * sin(t) + dy * cos(t)
            if ((u / (largo / 2)) * (u / (largo / 2)) + (v / (grosor / 2)) * (v / (grosor / 2)) <= 1.0) tono else fondo
        }
    }

    private fun cajaDe(cx: Double, cy: Double, largo: Double, grosor: Double, grados: Double): Caja {
        val t = Math.toRadians(grados)
        val a = largo / 2
        val b = grosor / 2
        val ex = Math.sqrt(a * a * cos(t) * cos(t) + b * b * sin(t) * sin(t))
        val ey = Math.sqrt(a * a * sin(t) * sin(t) + b * b * cos(t) * cos(t))
        return Caja((cx - ex).toFloat(), (cy - ey).toFloat(), (cx + ex).toFloat(), (cy + ey).toFloat())
    }

    @Test
    fun choritoEnDiagonal_seMideSuLargoRealYNoElDeLaCaja() {
        listOf(0.0, 25.0, 40.0, 60.0, 90.0).forEach { grados ->
            val caja = cajaDe(200.0, 150.0, 160.0, 70.0, grados)
            val eje = EjeChorito.medir(elipse(200.0, 150.0, 160.0, 70.0, grados), ancho, alto, caja)
            assertNotNull("ángulo $grados", eje)
            assertEquals("ángulo $grados", 160.0, eje!!.largo.toDouble(), 3.0)
            assertEquals("ancho $grados", 70.0, eje.anchoPx!!.toDouble(), 3.0)
        }
    }

    @Test
    fun manchaChicaOFondoClaro_noSeMide() {
        val claro = IntArray(ancho * alto) { 200 }
        assertNull(EjeChorito.medir(claro, ancho, alto, Caja(50f, 50f, 200f, 120f)))

        val chica = elipse(100.0, 100.0, 20.0, 10.0, 0.0)
        assertNull(EjeChorito.medir(chica, ancho, alto, Caja(40f, 60f, 200f, 140f)))

        val gris = elipse(200.0, 150.0, 160.0, 70.0, 30.0, fondo = 250, tono = 180)
        assertNull(EjeChorito.medir(gris, ancho, alto, cajaDe(200.0, 150.0, 160.0, 70.0, 30.0)))

        assertNull(EjeChorito.medir(claro, ancho, alto, Caja(10f, 10f, 11f, 11f)))
    }

    @Test
    fun medirTodas_agregaElEjeYUsaGris() {
        val g = elipse(200.0, 150.0, 160.0, 70.0, 30.0)
        val argb = IntArray(g.size) { (0xFF shl 24) or (g[it] shl 16) or (g[it] shl 8) or g[it] }
        assertEquals(g.toList(), EjeChorito.gris(argb).toList())
        val caja = cajaDe(200.0, 150.0, 160.0, 70.0, 30.0)
        val medidas = EjeChorito.medirTodas(argb, ancho, alto, listOf(caja))
        assertEquals(160.0, medidas.single().largoPx.toDouble(), 3.0)
        assertEquals(max(caja.ancho, caja.alto), caja.largoPx, 0.001f)
        assertEquals(emptyList<Caja>(), EjeChorito.medirTodas(argb, ancho, alto, emptyList()))
    }

    @Test
    fun otsu_separaOscuroDeClaro() {
        val h = IntArray(256).also { it[30] = 100; it[210] = 300 }
        val t = EjeChorito.otsu(h)
        assertEquals(true, t in 31..210)
        assertEquals(0, EjeChorito.otsu(IntArray(256)))
    }
}

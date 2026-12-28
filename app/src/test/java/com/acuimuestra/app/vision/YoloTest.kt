package com.acuimuestra.app.vision

import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class YoloTest {

    @Test
    fun medidas_mantienenProporcionYCentran() {
        val m = Yolo.medidas(1600, 1200)
        assertEquals(800, m.ancho)
        assertEquals(600, m.alto)
        assertEquals(0.5f, m.escala, 0.0001f)
        assertEquals(0, m.padX)
        assertEquals(100, m.padY)
    }

    @Test
    fun tensor_normalizaRgbYRellenaConGris() {
        val m = Medidas(1, 1, 1f, 0, 0)
        val datos = Yolo.tensor(intArrayOf(0xFFFF8000.toInt()), m)
        val plano = Yolo.LADO * Yolo.LADO
        assertEquals(1f, datos[0], 0.0001f)
        assertEquals(128f / 255f, datos[plano], 0.0001f)
        assertEquals(0f, datos[2 * plano], 0.0001f)
        assertEquals(114f / 255f, datos[1], 0.0001f)
    }

    @Test
    fun decodificar_filtraConfianzaYDeshaceElRelleno() {
        val m = Medidas(800, 600, 0.5f, 0, 100)
        val n = 3
        val salida = floatArrayOf(
            400f, 405f, 100f,
            400f, 400f, 150f,
            100f, 100f, 20f,
            50f, 50f, 20f,
            0.9f, 0.8f, 0.1f
        )
        val cajas = Yolo.decodificar(salida, n, m, 1600, 1200)
        assertEquals(1, cajas.size)
        val c = cajas.first()
        assertEquals(700f, c.x1, 0.01f)
        assertEquals(550f, c.y1, 0.01f)
        assertEquals(900f, c.x2, 0.01f)
        assertEquals(650f, c.y2, 0.01f)
        assertEquals(0.9f, c.confianza, 0.0001f)
    }

    @Test
    fun decodificar_recortaAlBordeDeLaFoto() {
        val m = Medidas(800, 800, 1f, 0, 0)
        val salida = floatArrayOf(5f, 5f, 20f, 20f, 0.5f)
        val c = Yolo.decodificar(salida, 1, m, 800, 800).first()
        assertEquals(0f, c.x1, 0.01f)
        assertEquals(0f, c.y1, 0.01f)
        assertEquals(15f, c.x2, 0.01f)
    }

    @Test
    fun solapamiento_calculaIouYCeroSiNoSeTocan() {
        val a = Caja(0f, 0f, 10f, 10f)
        assertEquals(1f / 3f, Yolo.solapamiento(a, Caja(5f, 0f, 15f, 10f)), 0.0001f)
        assertEquals(0f, Yolo.solapamiento(a, Caja(20f, 20f, 30f, 30f)), 0.0f)
    }

    @Test
    fun sinRestos_quitaTrozosChicosDudososYDejaChoritosReales() {
        val choritos = List(6) { Caja(it * 100f, 0f, it * 100f + 40f, 80f, 0.9f) }
        val trozo = Caja(0f, 200f, 15f, 215f, 0.3f)
        val choritoDudoso = Caja(0f, 300f, 40f, 370f, 0.3f)
        val resultado = Yolo.sinRestos(choritos + trozo + choritoDudoso)
        assertEquals(7, resultado.size)
        assertTrue(choritoDudoso in resultado)
        assertTrue(trozo !in resultado)
        val pocas = listOf(choritos[0], trozo)
        assertEquals(pocas, Yolo.sinRestos(pocas))
    }
}

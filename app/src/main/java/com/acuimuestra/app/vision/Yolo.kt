package com.acuimuestra.app.vision

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class Caja(
    val x1: Float, val y1: Float, val x2: Float, val y2: Float,
    val confianza: Float = 1f,
    val eje: Eje? = null,
    val grupo: Int = 1
) {
    val largoPx get() = eje?.largo ?: max(ancho, alto)
    val anchoChoritoPx: Float? get() = eje?.anchoPx
    val ancho get() = x2 - x1
    val alto get() = y2 - y1
    val area get() = ancho * alto
    val centroX get() = (x1 + x2) / 2f
    val centroY get() = (y1 + y2) / 2f
}

data class FotoAnalizada(
    val ancho: Int,
    val alto: Int,
    val cajas: List<Caja>,
    val pxPorCmReferencia: Double? = null,
    val referencia: Caja? = null
) {
    val conteo get() = cajas.sumOf { it.grupo }
}

interface DetectorChoritosLocal {
    suspend fun analizar(fotoUri: String): FotoAnalizada?
}

data class Medidas(val ancho: Int, val alto: Int, val escala: Float, val padX: Int, val padY: Int)

object Yolo {
    const val LADO = 800
    const val CONFIANZA = 0.25f
    const val IOU = 0.4f
    const val CONFIANZA_SEGURA = 0.5f
    const val FRACCION_RESTO = 0.4f
    private const val MIN_SEGURAS = 5
    private const val GRIS = 114f / 255f

    fun medidas(ancho: Int, alto: Int): Medidas {
        val escala = min(LADO.toFloat() / ancho, LADO.toFloat() / alto)
        val nuevoAncho = (ancho * escala).roundToInt().coerceIn(1, LADO)
        val nuevoAlto = (alto * escala).roundToInt().coerceIn(1, LADO)
        return Medidas(nuevoAncho, nuevoAlto, escala, (LADO - nuevoAncho) / 2, (LADO - nuevoAlto) / 2)
    }

    fun tensor(pixeles: IntArray, m: Medidas): FloatArray {
        val plano = LADO * LADO
        val datos = FloatArray(3 * plano) { GRIS }
        for (y in 0 until m.alto) {
            for (x in 0 until m.ancho) {
                val p = pixeles[y * m.ancho + x]
                val i = (y + m.padY) * LADO + (x + m.padX)
                datos[i] = ((p shr 16) and 0xFF) / 255f
                datos[plano + i] = ((p shr 8) and 0xFF) / 255f
                datos[2 * plano + i] = (p and 0xFF) / 255f
            }
        }
        return datos
    }

    fun decodificar(salida: FloatArray, candidatos: Int, m: Medidas, ancho: Int, alto: Int): List<Caja> {
        val cajas = ArrayList<Caja>()
        for (i in 0 until candidatos) {
            val confianza = salida[4 * candidatos + i]
            if (confianza < CONFIANZA) continue
            val cx = (salida[i] - m.padX) / m.escala
            val cy = (salida[candidatos + i] - m.padY) / m.escala
            val w = salida[2 * candidatos + i] / m.escala
            val h = salida[3 * candidatos + i] / m.escala
            cajas += Caja(
                max(0f, cx - w / 2), max(0f, cy - h / 2),
                min(ancho.toFloat(), cx + w / 2), min(alto.toFloat(), cy + h / 2), confianza
            )
        }
        return sinRestos(suprimir(cajas, IOU))
    }

    fun sinRestos(cajas: List<Caja>): List<Caja> {
        val seguras = cajas.filter { it.confianza >= CONFIANZA_SEGURA }.map { it.area }.sorted()
        if (seguras.size < MIN_SEGURAS) return cajas
        val mediana = seguras[seguras.size / 2]
        return cajas.filter { it.confianza >= CONFIANZA_SEGURA || it.area >= mediana * FRACCION_RESTO }
    }

    fun suprimir(cajas: List<Caja>, umbral: Float): List<Caja> {
        val restantes = cajas.sortedByDescending { it.confianza }.toMutableList()
        val elegidas = ArrayList<Caja>()
        while (restantes.isNotEmpty()) {
            val mejor = restantes.removeAt(0)
            elegidas += mejor
            restantes.removeAll { solapamiento(mejor, it) > umbral }
        }
        return elegidas
    }

    fun solapamiento(a: Caja, b: Caja): Float {
        val ancho = min(a.x2, b.x2) - max(a.x1, b.x1)
        val alto = min(a.y2, b.y2) - max(a.y1, b.y1)
        if (ancho <= 0f || alto <= 0f) return 0f
        val interseccion = ancho * alto
        return interseccion / (a.area + b.area - interseccion)
    }
}

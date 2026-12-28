package com.acuimuestra.app.vision

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class Eje(val ax: Float, val ay: Float, val bx: Float, val by: Float, val anchoPx: Float? = null) {
    val largo get() = hypot(bx - ax, by - ay)
}

object EjeChorito {
    private const val MARGEN = 0.04f
    private const val UMBRAL_MAXIMO = 140
    private const val FRACCION_MINIMA = 0.15
    private const val TOLERANCIA_DIAGONAL = 1.05f
    private const val FRACCION_LADO = 0.6f

    fun gris(argb: IntArray): IntArray = IntArray(argb.size) { i ->
        val p = argb[i]
        (((p shr 16) and 0xFF) * 299 + ((p shr 8) and 0xFF) * 587 + (p and 0xFF) * 114) / 1000
    }

    fun medir(gris: IntArray, ancho: Int, alto: Int, caja: Caja): Eje? {
        val mx = caja.ancho * MARGEN
        val my = caja.alto * MARGEN
        val x0 = max(0, (caja.x1 - mx).toInt())
        val y0 = max(0, (caja.y1 - my).toInt())
        val x1 = min(ancho, (caja.x2 + mx).toInt() + 1)
        val y1 = min(alto, (caja.y2 + my).toInt() + 1)
        val w = x1 - x0
        val h = y1 - y0
        if (w < 3 || h < 3) return null

        val histograma = IntArray(256)
        for (y in y0 until y1) for (x in x0 until x1) histograma[gris[y * ancho + x].coerceIn(0, 255)]++
        val umbral = otsu(histograma)
        if (umbral > UMBRAL_MAXIMO) return null

        val oscuro = BooleanArray(w * h) { i -> gris[(y0 + i / w) * ancho + x0 + i % w] < umbral }
        val mayor = componenteMayor(oscuro, w, h) ?: return null
        if (mayor.size < FRACCION_MINIMA * caja.area) return null

        var sx = 0.0
        var sy = 0.0
        mayor.forEach { sx += it % w; sy += it / w }
        val cx = sx / mayor.size
        val cy = sy / mayor.size
        var cxx = 0.0
        var cyy = 0.0
        var cxy = 0.0
        mayor.forEach {
            val dx = it % w - cx
            val dy = it / w - cy
            cxx += dx * dx; cyy += dy * dy; cxy += dx * dy
        }
        val angulo = 0.5 * atan2(2 * cxy, cxx - cyy)
        val ux = cos(angulo)
        val uy = sin(angulo)
        var minimo = Double.MAX_VALUE
        var maximo = -Double.MAX_VALUE
        var minimoT = Double.MAX_VALUE
        var maximoT = -Double.MAX_VALUE
        mayor.forEach {
            val dx = it % w - cx
            val dy = it / w - cy
            val p = dx * ux + dy * uy
            val q = -dx * uy + dy * ux
            if (p < minimo) minimo = p
            if (p > maximo) maximo = p
            if (q < minimoT) minimoT = q
            if (q > maximoT) maximoT = q
        }
        val eje = Eje(
            (x0 + cx + ux * minimo).toFloat(), (y0 + cy + uy * minimo).toFloat(),
            (x0 + cx + ux * maximo).toFloat(), (y0 + cy + uy * maximo).toFloat(),
            (maximoT - minimoT + 1).toFloat()
        )
        val diagonal = hypot(caja.ancho, caja.alto)
        val largo = eje.largo
        return if (largo > diagonal * TOLERANCIA_DIAGONAL || largo < max(caja.ancho, caja.alto) * FRACCION_LADO) null else eje
    }

    fun medirTodas(argb: IntArray, ancho: Int, alto: Int, cajas: List<Caja>): List<Caja> {
        if (cajas.isEmpty()) return cajas
        val g = gris(argb)
        return cajas.map { it.copy(eje = runCatching { medir(g, ancho, alto, it) }.getOrNull()) }
    }

    fun otsu(histograma: IntArray): Int {
        val total = histograma.sum().toDouble()
        if (total == 0.0) return 0
        var suma = 0.0
        histograma.forEachIndexed { i, n -> suma += i * n.toDouble() }
        var pesoFondo = 0.0
        var sumaFondo = 0.0
        var mejor = 0.0
        var umbral = 0
        for (t in 0 until 256) {
            pesoFondo += histograma[t]
            if (pesoFondo == 0.0) continue
            val pesoFrente = total - pesoFondo
            if (pesoFrente == 0.0) break
            sumaFondo += t * histograma[t].toDouble()
            val m0 = sumaFondo / pesoFondo
            val m1 = (suma - sumaFondo) / pesoFrente
            val varianza = pesoFondo * pesoFrente * (m0 - m1) * (m0 - m1)
            if (varianza > mejor) { mejor = varianza; umbral = t + 1 }
        }
        return umbral
    }

    private fun componenteMayor(mascara: BooleanArray, w: Int, h: Int): IntArray? {
        val visto = BooleanArray(mascara.size)
        val cola = IntArray(mascara.size)
        var mejor: IntArray? = null
        for (inicio in mascara.indices) {
            if (!mascara[inicio] || visto[inicio]) continue
            var cabeza = 0
            var fin = 0
            cola[fin++] = inicio
            visto[inicio] = true
            while (cabeza < fin) {
                val i = cola[cabeza++]
                val x = i % w
                val y = i / w
                if (x > 0 && mascara[i - 1] && !visto[i - 1]) { visto[i - 1] = true; cola[fin++] = i - 1 }
                if (x < w - 1 && mascara[i + 1] && !visto[i + 1]) { visto[i + 1] = true; cola[fin++] = i + 1 }
                if (y > 0 && mascara[i - w] && !visto[i - w]) { visto[i - w] = true; cola[fin++] = i - w }
                if (y < h - 1 && mascara[i + w] && !visto[i + w]) { visto[i + w] = true; cola[fin++] = i + w }
            }
            if (fin > (mejor?.size ?: 0)) mejor = cola.copyOf(fin)
        }
        return mejor
    }
}

package com.acuimuestra.app.vision

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class ResultadoSegmentacion(
    val cajas: List<Caja>,
    val referencia: Caja?,
    val pxPorCmReferencia: Double?,
    val fondoClaro: Boolean
)

object SegmentacionOscura {
    const val LADO = 900
    const val LADO_REFERENCIA_CM = 4.0
    private const val UMBRAL = 0.45f
    private const val VENTANA_FONDO = 61
    private const val FONDO_CLARO = 100f
    private const val AREA_MINIMA = 60
    private const val MARGEN = 4
    private const val FRACCION_PEQUENA = 0.25
    private const val RECTANGULARIDAD = 0.84
    private const val ASPECTO_CUADRADO = 1.25
    private const val FACTOR_PARTIR = 1.3
    private const val FACTOR_GRUPO = 1.6
    private const val ASPECTO_GRUPO = 1.5

    private class Mancha(val x0: Int, val y0: Int, val w: Int, val h: Int, val mascara: BooleanArray, val area: Int)

    private class Eje2(val cx: Double, val cy: Double, val ux: Double, val uy: Double, val a0: Double, val a1: Double, val ancho: Double) {
        val largo get() = a1 - a0
    }

    fun analizar(argb: IntArray, ancho: Int, alto: Int): ResultadoSegmentacion {
        val vacio = ResultadoSegmentacion(emptyList(), null, null, false)
        if (ancho <= 0 || alto <= 0 || argb.size < ancho * alto) return vacio
        val e = min(1.0, LADO.toDouble() / max(ancho, alto))
        val w = max(1, (ancho * e).roundToInt())
        val h = max(1, (alto * e).roundToInt())
        val v = reducir(argb, ancho, alto, w, h)
        val radio = VENTANA_FONDO / 2
        val fondo = promedio(minimo(maximo(v, w, h, radio), w, h, radio), w, h, radio)
        val claro = mediana(fondo.toList()) > FONDO_CLARO
        var m = BooleanArray(w * h) { v[it] < UMBRAL * max(fondo[it], 1f) }
        m = dilatar(dilatar(erosionar(erosionar(m, w, h), w, h), w, h), w, h)
        m = erosionar(erosionar(dilatar(dilatar(m, w, h), w, h), w, h), w, h)
        m = rellenar(m, w, h)

        val manchas = etiquetar(m, w, h).filter { s ->
            s.area >= AREA_MINIMA && s.x0 > MARGEN && s.y0 > MARGEN && s.x0 + s.w < w - MARGEN && s.y0 + s.h < h - MARGEN
        }
        if (manchas.isEmpty()) return ResultadoSegmentacion(emptyList(), null, null, claro)
        val areaMediana = mediana(manchas.map { it.area.toFloat() }).toDouble()

        var referencia: Mancha? = null
        val anchos = ArrayList<Double>()
        for (s in manchas) {
            val (areaRect, aspecto) = rectanguloMinimo(s)
            if (s.area >= 0.3 * areaMediana && s.area / areaRect > RECTANGULARIDAD && aspecto < ASPECTO_CUADRADO) {
                if (referencia == null || s.area > referencia.area) referencia = s
                continue
            }
            if (s.area >= FRACCION_PEQUENA * areaMediana) eje(s.mascara, s.w)?.let { anchos += it.ancho }
        }
        val anchoMediano = if (anchos.isEmpty()) 20.0 else mediana(anchos.map { it.toFloat() }).toDouble()

        class Parte(val caja: Caja, val area: Int, val largo: Double, val anchoP: Double)
        val partes = ArrayList<Parte>()
        for (s in manchas) {
            if (s === referencia || s.area < FRACCION_PEQUENA * areaMediana) continue
            val trozos = if (s.area > FACTOR_PARTIR * areaMediana) {
                partir(s.mascara, s.w, s.h, max(8.0, 0.03 * areaMediana).toInt(), (anchoMediano * 0.6).toInt())
            } else listOf(s.mascara)
            for (t in trozos) {
                val area = t.count { it }
                if (area < 0.2 * areaMediana) continue
                val ej = eje(t, s.w) ?: continue
                var minX = Int.MAX_VALUE; var minY = Int.MAX_VALUE; var maxX = -1; var maxY = -1
                for (i in t.indices) if (t[i]) {
                    val x = i % s.w; val y = i / s.w
                    if (x < minX) minX = x; if (x > maxX) maxX = x
                    if (y < minY) minY = y; if (y > maxY) maxY = y
                }
                val ax = s.x0 + ej.cx + ej.ux * ej.a0
                val ay = s.y0 + ej.cy + ej.uy * ej.a0
                val bx = s.x0 + ej.cx + ej.ux * ej.a1
                val by = s.y0 + ej.cy + ej.uy * ej.a1
                val caja = Caja(
                    ((s.x0 + minX) / e).toFloat(), ((s.y0 + minY) / e).toFloat(),
                    ((s.x0 + maxX + 1) / e).toFloat(), ((s.y0 + maxY + 1) / e).toFloat(),
                    1f,
                    Eje((ax / e).toFloat(), (ay / e).toFloat(), (bx / e).toFloat(), (by / e).toFloat(), (ej.ancho / e).toFloat())
                )
                partes += Parte(caja, area, ej.largo, ej.ancho)
            }
        }
        val cajas = if (partes.isEmpty()) emptyList() else {
            val largoMediano = mediana(partes.map { it.largo.toFloat() })
            val areaPartes = mediana(partes.map { it.area.toFloat() })
            partes.map { p ->
                val grupo = p.area > FACTOR_GRUPO * areaPartes &&
                    (p.largo / max(p.anchoP, 1.0) < ASPECTO_GRUPO || p.largo > FACTOR_GRUPO * largoMediano)
                if (grupo) p.caja.copy(grupo = max(2, (p.area / areaPartes).roundToInt())) else p.caja
            }
        }
        val ref = referencia?.let { r ->
            Caja((r.x0 / e).toFloat(), (r.y0 / e).toFloat(), ((r.x0 + r.w) / e).toFloat(), ((r.y0 + r.h) / e).toFloat())
        }
        val pxPorCm = referencia?.let { sqrt(it.area.toDouble()) / e / LADO_REFERENCIA_CM }
        return ResultadoSegmentacion(cajas, ref, pxPorCm, claro)
    }

    private fun reducir(argb: IntArray, ancho: Int, alto: Int, w: Int, h: Int): FloatArray {
        val suma = FloatArray(w * h)
        val cuenta = IntArray(w * h)
        for (y in 0 until alto) {
            val ty = min(h - 1, y * h / alto)
            for (x in 0 until ancho) {
                val p = argb[y * ancho + x]
                val i = ty * w + min(w - 1, x * w / ancho)
                suma[i] += max((p shr 16) and 0xFF, max((p shr 8) and 0xFF, p and 0xFF)).toFloat()
                cuenta[i]++
            }
        }
        return FloatArray(w * h) { if (cuenta[it] == 0) 0f else suma[it] / cuenta[it] }
    }

    fun unir(segmentacion: ResultadoSegmentacion, yolo: List<Caja>): List<Caja> {
        if (!segmentacion.fondoClaro || segmentacion.cajas.isEmpty()) return yolo
        val areaMediana = mediana(segmentacion.cajas.map { it.area })
        val extra = yolo.filter { c ->
            c.confianza >= 0.6f &&
                c.area in 0.4f * areaMediana..2.5f * areaMediana &&
                segmentacion.cajas.none { s -> Yolo.solapamiento(s, c) > 0.1f || contiene(s, c.centroX, c.centroY) || contiene(c, s.centroX, s.centroY) } &&
                segmentacion.referencia?.let { r -> Yolo.solapamiento(r, c) > 0.05f || contiene(r, c.centroX, c.centroY) } != true
        }
        return segmentacion.cajas + extra
    }

    private fun contiene(c: Caja, x: Float, y: Float) = x in c.x1..c.x2 && y in c.y1..c.y2

    private fun eje(mascara: BooleanArray, w: Int): Eje2? {
        var n = 0; var sx = 0.0; var sy = 0.0
        for (i in mascara.indices) if (mascara[i]) { n++; sx += i % w; sy += i / w }
        if (n < 3) return null
        val cx = sx / n; val cy = sy / n
        var cxx = 0.0; var cyy = 0.0; var cxy = 0.0
        for (i in mascara.indices) if (mascara[i]) {
            val dx = i % w - cx; val dy = i / w - cy
            cxx += dx * dx; cyy += dy * dy; cxy += dx * dy
        }
        val angulo = 0.5 * kotlin.math.atan2(2 * cxy, cxx - cyy)
        val ux = cos(angulo); val uy = sin(angulo)
        var a0 = Double.MAX_VALUE; var a1 = -Double.MAX_VALUE; var b0 = Double.MAX_VALUE; var b1 = -Double.MAX_VALUE
        for (i in mascara.indices) if (mascara[i]) {
            val dx = i % w - cx; val dy = i / w - cy
            val a = dx * ux + dy * uy; val b = -dx * uy + dy * ux
            if (a < a0) a0 = a; if (a > a1) a1 = a
            if (b < b0) b0 = b; if (b > b1) b1 = b
        }
        return Eje2(cx, cy, ux, uy, a0, a1, b1 - b0)
    }

    private fun rectanguloMinimo(s: Mancha): Pair<Double, Double> {
        var mejorArea = Double.MAX_VALUE
        var aspecto = 1.0
        var grados = 0
        while (grados < 90) {
            val r = Math.toRadians(grados.toDouble())
            val ux = cos(r); val uy = sin(r)
            var a0 = Double.MAX_VALUE; var a1 = -Double.MAX_VALUE; var b0 = Double.MAX_VALUE; var b1 = -Double.MAX_VALUE
            for (i in s.mascara.indices) if (s.mascara[i]) {
                val x = (i % s.w).toDouble(); val y = (i / s.w).toDouble()
                val a = x * ux + y * uy; val b = -x * uy + y * ux
                if (a < a0) a0 = a; if (a > a1) a1 = a
                if (b < b0) b0 = b; if (b > b1) b1 = b
            }
            val l = a1 - a0 + 1; val an = b1 - b0 + 1
            if (l * an < mejorArea) { mejorArea = l * an; aspecto = max(l, an) / min(l, an) }
            grados += 2
        }
        return mejorArea to aspecto
    }

    private fun partir(mascara: BooleanArray, w: Int, h: Int, semillaMinima: Int, maxIter: Int): List<BooleanArray> {
        var actual = mascara
        var mejores: List<IntArray> = emptyList()
        for (iter in 1..max(1, maxIter)) {
            actual = erosionar8(actual, w, h)
            val componentes = componentes(actual, w, h)
            if (componentes.isEmpty()) break
            val mayor = componentes.maxOf { it.size }
            val validas = componentes.filter { it.size >= semillaMinima && it.size >= 0.15 * mayor }
            if (validas.size > mejores.size) mejores = validas
        }
        if (mejores.size < 2) return listOf(mascara)
        val asignado = IntArray(mascara.size)
        val cola = IntArray(mascara.size)
        var cabeza = 0; var fin = 0
        mejores.forEachIndexed { k, comp -> comp.forEach { asignado[it] = k + 1; cola[fin++] = it } }
        while (cabeza < fin) {
            val i = cola[cabeza++]
            val x = i % w; val y = i / w
            for (dy in -1..1) for (dx in -1..1) {
                val nx = x + dx; val ny = y + dy
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                val j = ny * w + nx
                if (mascara[j] && asignado[j] == 0) { asignado[j] = asignado[i]; cola[fin++] = j }
            }
        }
        return (1..mejores.size).map { k -> BooleanArray(mascara.size) { asignado[it] == k } }
    }

    private fun componentes(m: BooleanArray, w: Int, h: Int): List<IntArray> {
        val visto = BooleanArray(m.size)
        val cola = IntArray(m.size)
        val salida = ArrayList<IntArray>()
        for (inicio in m.indices) {
            if (!m[inicio] || visto[inicio]) continue
            var cabeza = 0; var fin = 0
            cola[fin++] = inicio; visto[inicio] = true
            while (cabeza < fin) {
                val i = cola[cabeza++]
                val x = i % w; val y = i / w
                if (x > 0 && m[i - 1] && !visto[i - 1]) { visto[i - 1] = true; cola[fin++] = i - 1 }
                if (x < w - 1 && m[i + 1] && !visto[i + 1]) { visto[i + 1] = true; cola[fin++] = i + 1 }
                if (y > 0 && m[i - w] && !visto[i - w]) { visto[i - w] = true; cola[fin++] = i - w }
                if (y < h - 1 && m[i + w] && !visto[i + w]) { visto[i + w] = true; cola[fin++] = i + w }
            }
            salida += cola.copyOf(fin)
        }
        return salida
    }

    private fun etiquetar(m: BooleanArray, w: Int, h: Int): List<Mancha> = componentes(m, w, h).map { comp ->
        var x0 = w; var y0 = h; var x1 = 0; var y1 = 0
        comp.forEach { i -> val x = i % w; val y = i / w; x0 = min(x0, x); y0 = min(y0, y); x1 = max(x1, x); y1 = max(y1, y) }
        val mw = x1 - x0 + 1; val mh = y1 - y0 + 1
        val mascara = BooleanArray(mw * mh)
        comp.forEach { i -> mascara[(i / w - y0) * mw + (i % w - x0)] = true }
        Mancha(x0, y0, mw, mh, mascara, comp.size)
    }

    private fun erosionar(m: BooleanArray, w: Int, h: Int) = BooleanArray(m.size) { i ->
        val x = i % w; val y = i / w
        m[i] && x > 0 && x < w - 1 && y > 0 && y < h - 1 && m[i - 1] && m[i + 1] && m[i - w] && m[i + w]
    }

    private fun dilatar(m: BooleanArray, w: Int, h: Int) = BooleanArray(m.size) { i ->
        val x = i % w; val y = i / w
        m[i] || (x > 0 && m[i - 1]) || (x < w - 1 && m[i + 1]) || (y > 0 && m[i - w]) || (y < h - 1 && m[i + w])
    }

    private fun erosionar8(m: BooleanArray, w: Int, h: Int) = BooleanArray(m.size) { i ->
        val x = i % w; val y = i / w
        if (!m[i] || x == 0 || y == 0 || x == w - 1 || y == h - 1) false
        else m[i - 1] && m[i + 1] && m[i - w] && m[i + w] && m[i - w - 1] && m[i - w + 1] && m[i + w - 1] && m[i + w + 1]
    }

    private fun rellenar(m: BooleanArray, w: Int, h: Int): BooleanArray {
        val fuera = BooleanArray(m.size)
        val cola = IntArray(m.size)
        var cabeza = 0; var fin = 0
        fun sembrar(i: Int) { if (!m[i] && !fuera[i]) { fuera[i] = true; cola[fin++] = i } }
        for (x in 0 until w) { sembrar(x); sembrar((h - 1) * w + x) }
        for (y in 0 until h) { sembrar(y * w); sembrar(y * w + w - 1) }
        while (cabeza < fin) {
            val i = cola[cabeza++]
            val x = i % w; val y = i / w
            if (x > 0) sembrar(i - 1)
            if (x < w - 1) sembrar(i + 1)
            if (y > 0) sembrar(i - w)
            if (y < h - 1) sembrar(i + w)
        }
        return BooleanArray(m.size) { m[it] || !fuera[it] }
    }

    private fun maximo(a: FloatArray, w: Int, h: Int, r: Int) = deslizar(deslizar(a, w, h, r, true, true), w, h, r, false, true)
    private fun minimo(a: FloatArray, w: Int, h: Int, r: Int) = deslizar(deslizar(a, w, h, r, true, false), w, h, r, false, false)

    private fun deslizar(a: FloatArray, w: Int, h: Int, r: Int, filas: Boolean, esMaximo: Boolean): FloatArray {
        val salida = FloatArray(a.size)
        val largo = if (filas) w else h
        val lineas = if (filas) h else w
        val indices = IntArray(largo)
        for (l in 0 until lineas) {
            fun idx(k: Int) = if (filas) l * w + k else k * w + l
            var cabeza = 0; var fin = 0
            var siguiente = 0
            for (k in 0 until largo) {
                while (siguiente < largo && siguiente <= k + r) {
                    val val_ = a[idx(siguiente)]
                    while (fin > cabeza && (if (esMaximo) a[idx(indices[fin - 1])] <= val_ else a[idx(indices[fin - 1])] >= val_)) fin--
                    indices[fin++] = siguiente
                    siguiente++
                }
                while (indices[cabeza] < k - r) cabeza++
                salida[idx(k)] = a[idx(indices[cabeza])]
            }
        }
        return salida
    }

    private fun promedio(a: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        fun pasada(src: FloatArray, filas: Boolean): FloatArray {
            val out = FloatArray(src.size)
            val largo = if (filas) w else h
            val lineas = if (filas) h else w
            val acumulado = DoubleArray(largo + 1)
            for (l in 0 until lineas) {
                for (k in 0 until largo) acumulado[k + 1] = acumulado[k] + src[if (filas) l * w + k else k * w + l]
                for (k in 0 until largo) {
                    val a0 = max(0, k - r); val a1 = min(largo - 1, k + r)
                    out[if (filas) l * w + k else k * w + l] = ((acumulado[a1 + 1] - acumulado[a0]) / (a1 - a0 + 1)).toFloat()
                }
            }
            return out
        }
        return pasada(pasada(a, true), false)
    }

    private fun mediana(valores: List<Float>): Float {
        if (valores.isEmpty()) return 0f
        val orden = valores.sorted()
        val medio = orden.size / 2
        return if (orden.size % 2 == 1) orden[medio] else (orden[medio - 1] + orden[medio]) / 2f
    }
}

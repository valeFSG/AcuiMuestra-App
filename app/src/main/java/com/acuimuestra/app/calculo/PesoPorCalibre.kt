package com.acuimuestra.app.calculo

import com.acuimuestra.app.data.model.DatoPeso
import com.acuimuestra.app.vision.MedicionFoto
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

data class AjustePeso(val a: Double, val b: Double, val muestras: Int, val errorPct: Double)

object PesoPorCalibre {
    const val MINIMO_MUESTRAS = 5
    const val MINIMO_MEDIDOS = 5
    private const val B_MIN = 2.0
    private const val B_MAX = 3.6
    private const val PASO = 0.02

    private class Punto(val lnPeso: Double, val lnLargos: DoubleArray, val lnFactor: Double)

    private fun punto(pesoG: Double, largosMm: List<Double>, conteo: Int): Punto? {
        val validos = largosMm.filter { it > 0.0 }
        if (pesoG <= 0.0 || conteo <= 0 || validos.size < MINIMO_MEDIDOS) return null
        return Punto(ln(pesoG), DoubleArray(validos.size) { ln(validos[it]) }, ln(conteo.toDouble() / validos.size))
    }

    private fun lnSuma(p: Punto, b: Double): Double {
        var s = 0.0
        for (l in p.lnLargos) s += exp(b * l)
        return ln(s) + p.lnFactor
    }

    private fun mejor(puntos: List<Punto>): Pair<Double, Double> {
        var mejorB = 3.0
        var mejorLnA = 0.0
        var menor = Double.MAX_VALUE
        var b = B_MIN
        while (b <= B_MAX + 1e-9) {
            val c = puntos.map { it.lnPeso - lnSuma(it, b) }
            val media = c.average()
            val error = c.sumOf { (it - media) * (it - media) }
            if (error < menor) { menor = error; mejorB = b; mejorLnA = media }
            b += PASO
        }
        return mejorLnA to mejorB
    }

    fun ajustar(datos: List<DatoPeso>): AjustePeso? {
        val puntos = datos.mapNotNull { d -> punto(d.pesoGramos, MedicionFoto.decodificar(d.medicionFoto).map { it.largoMm }, d.conteo) }
        if (puntos.size < MINIMO_MUESTRAS) return null
        val (lnA, b) = mejor(puntos)
        val errores = puntos.indices.map { i ->
            val resto = puntos.filterIndexed { j, _ -> j != i }
            val (lnAi, bi) = mejor(resto)
            val predicho = exp(lnAi + lnSuma(puntos[i], bi))
            val real = exp(puntos[i].lnPeso)
            abs(predicho - real) / real * 100.0
        }
        return AjustePeso(exp(lnA), b, puntos.size, Math.round(errores.average() * 10) / 10.0)
    }

    fun estimarGramos(ajuste: AjustePeso, largosMm: List<Double>, conteo: Int): Double? {
        val p = punto(1.0, largosMm, conteo) ?: return null
        return Math.round(ajuste.a * exp(lnSuma(p, ajuste.b))).toDouble()
    }
}

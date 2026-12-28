package com.acuimuestra.app.calculo

import kotlin.math.roundToInt

data class Forma(
    val largoMm: Double,
    val anchoMm: Double,
    val relacionPct: Int,
    val tipo: String,
    val pesoUnitarioG: Double?,
    val indicePeso: Double?
)

object IndiceForma {
    const val ALARGADO_PCT = 50
    const val REDONDEADO_PCT = 60

    fun tipo(relacionPct: Int): String = when {
        relacionPct < ALARGADO_PCT -> "Alargado"
        relacionPct > REDONDEADO_PCT -> "Redondeado"
        else -> "Normal"
    }

    fun calcular(largoMm: Double?, anchoMm: Double?, pesoUnitarioG: Double?): Forma? {
        if (largoMm == null || anchoMm == null || largoMm <= 0 || anchoMm <= 0) return null
        val relacion = (anchoMm * 100 / largoMm).roundToInt()
        val volumenCm3 = largoMm / 10 * (anchoMm / 10) * (anchoMm / 10)
        val indice = pesoUnitarioG?.takeIf { it > 0 }?.let { Math.round(it / volumenCm3 * 100) / 100.0 }
        return Forma(largoMm, anchoMm, relacion, tipo(relacion), pesoUnitarioG?.takeIf { it > 0 }, indice)
    }

    fun pesoUnitario(individuos: Int?, pesoIndividuosG: Double?, pesoMuestraG: Double?, conteo: Int): Double? =
        Metodologia.pesoUnitario(individuos, pesoIndividuosG)
            ?: pesoMuestraG?.takeIf { it > 0 && conteo > 0 }?.let { Math.round(it / conteo * 100) / 100.0 }
}

package com.acuimuestra.app.calculo

import kotlin.math.roundToInt
import kotlin.math.sqrt

data class Indicadores(
    val medidos: Int?,
    val promedioMm: Double?,
    val desviacionMm: Double?,
    val fueraCalibrePct: Int?,
    val pocosMedidos: Boolean,
    val pesoUnitarioG: Double?,
    val pocosPesados: Boolean,
    val pesoEstimadoMuestraG: Double?,
    val diferenciaPesoPct: Int?,
    val desprendimientoPct: Double?,
    val variacionPct: Int? = null,
    val kgPorMetro: Double? = null,
    val kgComercialPorMetro: Double? = null
) {
    val vacio: Boolean
        get() = medidos == null && pesoUnitarioG == null && desprendimientoPct == null
}

object Metodologia {
    const val MIN_MEDIDOS = 30
    const val MIN_PESADOS = 10

    fun desviacion(largos: List<Double>): Double? {
        if (largos.size < 2) return null
        val media = largos.average()
        val varianza = largos.sumOf { (it - media) * (it - media) } / (largos.size - 1)
        return redondear(sqrt(varianza))
    }

    fun pesoUnitario(individuos: Int?, pesoG: Double?): Double? =
        if (individuos == null || pesoG == null || individuos <= 0 || pesoG <= 0.0) null
        else redondear(pesoG / individuos)

    fun pesoEfectivo(pesoG: Double?, pesoEstimadoG: Double?, individuos: Int?, pesoIndividuosG: Double?, conteo: Int): Double? =
        pesoG ?: pesoEstimadoG ?: pesoUnitario(individuos, pesoIndividuosG)?.takeIf { conteo > 0 }?.let { Math.round(it * conteo * 10) / 10.0 }

    fun porKg(peso: Double?, conteo: Int): Int? =
        peso?.takeIf { it > 0 && conteo > 0 }?.let { Math.round(conteo / (it / 1000.0)).toInt() }

    fun variacion(promedioMm: Double?, desviacionMm: Double?): Int? =
        if (promedioMm == null || desviacionMm == null || promedioMm <= 0.0) null else Math.round(desviacionMm * 100 / promedioMm).toInt()

    fun kgPorMetro(pesoMuestraG: Double?, tramoCm: Int?): Double? =
        if (pesoMuestraG == null || tramoCm == null || pesoMuestraG <= 0.0 || tramoCm <= 0) null
        else Math.round(pesoMuestraG / tramoCm * 100.0 / 1000.0 * 100) / 100.0

    fun desprendimiento(sueltos: Int?, total: Int?): Double? =
        if (sueltos == null || total == null || total <= 0 || sueltos < 0 || sueltos > total) null
        else redondear(sueltos * 100.0 / total)

    fun calcular(
        largos: List<Double>,
        enTallaPct: Int?,
        conteo: Int?,
        pesoMuestraG: Double?,
        individuosPesados: Int?,
        pesoIndividuosG: Double?,
        sueltos: Int?,
        tramoCm: Int? = null
    ): Indicadores {
        val unitario = pesoUnitario(individuosPesados, pesoIndividuosG)
        val estimado = if (unitario != null && conteo != null && conteo > 0) redondear(unitario * conteo) else null
        val diferencia = if (estimado != null && pesoMuestraG != null && pesoMuestraG > 0.0)
            ((estimado - pesoMuestraG) * 100.0 / pesoMuestraG).roundToInt() else null
        val medidos = largos.size.takeIf { it > 0 }
        return Indicadores(
            medidos = medidos,
            promedioMm = if (largos.isEmpty()) null else redondear(largos.average()),
            desviacionMm = desviacion(largos),
            fueraCalibrePct = if (medidos != null) enTallaPct?.let { 100 - it } else null,
            pocosMedidos = medidos != null && medidos < MIN_MEDIDOS,
            pesoUnitarioG = unitario,
            pocosPesados = unitario != null && (individuosPesados ?: 0) < MIN_PESADOS,
            pesoEstimadoMuestraG = estimado,
            diferenciaPesoPct = diferencia,
            desprendimientoPct = desprendimiento(sueltos, conteo)
        ).conRendimiento(pesoMuestraG, tramoCm, enTallaPct).let { i ->
            i.copy(variacionPct = variacion(i.promedioMm, i.desviacionMm))
        }
    }

    private fun Indicadores.conRendimiento(pesoMuestraG: Double?, tramoCm: Int?, enTallaPct: Int?): Indicadores {
        val kg = kgPorMetro(pesoMuestraG, tramoCm)
        return copy(kgPorMetro = kg, kgComercialPorMetro = if (kg != null && enTallaPct != null) Math.round(kg * enTallaPct) / 100.0 else null)
    }

    fun guardado(
        medidos: Int?,
        promedioMm: Double?,
        desviacionMm: Double?,
        enTallaPct: Int?,
        conteo: Int?,
        pesoMuestraG: Double?,
        individuosPesados: Int?,
        pesoIndividuosG: Double?,
        sueltos: Int?,
        tramoCm: Int? = null
    ): Indicadores {
        val base = calcular(emptyList(), null, conteo, pesoMuestraG, individuosPesados, pesoIndividuosG, sueltos, tramoCm)
        val n = medidos?.takeIf { it > 0 }
        return base.copy(
            medidos = n,
            promedioMm = if (n != null) promedioMm else null,
            desviacionMm = if (n != null) desviacionMm else null,
            fueraCalibrePct = if (n != null) enTallaPct?.let { 100 - it } else null,
            pocosMedidos = n != null && n < MIN_MEDIDOS,
            variacionPct = if (n != null) variacion(promedioMm, desviacionMm) else null
        ).conRendimiento(pesoMuestraG, tramoCm, if (n != null) enTallaPct else null)
    }

    private fun redondear(v: Double) = Math.round(v * 10) / 10.0
}

package com.acuimuestra.app.calculo

import com.acuimuestra.app.data.model.MuestraResumen
import kotlin.math.roundToInt

data class Balance(
    val pesoMallaG: Double?,
    val sumaSubmuestrasG: Double?,
    val submuestras: Int,
    val mermaG: Double?,
    val mermaUnidades: Int?,
    val procesadoG: Double?,
    val avancePct: Int?,
    val diferenciaG: Double?,
    val mermaPct: Double?,
    val mermaGPorMetro: Double?,
    val mermaKgPorCuelga: Double?,
    val choritosPorMetro: Int?,
    val choritosPorCuelga: Int?,
    val kgPorMetro: Double?,
    val kgPorCuelga: Double?,
    val choritosEstimadosMalla: Int?,
    val largoCuelgaM: Double
) {
    val vacio: Boolean get() = pesoMallaG == null && sumaSubmuestrasG == null && mermaG == null && mermaUnidades == null
}

data class PuntoEvolucion(
    val fecha: Long,
    val calibreMm: Double?,
    val crecimientoMm: Double?,
    val mmPorMes: Double?,
    val enTallaPct: Int?,
    val porKg: Int?
)

object Rendimiento {
    const val LARGO_CUELGA_M = 8.0
    private const val MS_MES = 30.44 * 86_400_000.0

    val TIPOS = listOf("Densidad", "Cuelga patrón", "Poscalceta")
    const val TIPO_CUELGA = "Cuelga patrón"
    const val TIPO_OTRO = "Otro"

    fun pesos(texto: String?): List<Double> =
        texto?.split(';')?.mapNotNull { it.trim().replace(',', '.').toDoubleOrNull() }?.filter { it > 0 }.orEmpty()

    fun codificar(pesos: List<Double>): String? =
        pesos.filter { it > 0 }.takeIf { it.isNotEmpty() }?.joinToString(";") { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }

    private fun r1(v: Double) = Math.round(v * 10) / 10.0
    private fun r2(v: Double) = Math.round(v * 100) / 100.0

    fun calcular(
        conteo: Int,
        tramoCm: Int?,
        largoCuelgaM: Double?,
        pesoMallaG: Double?,
        pesosSubmuestras: List<Double>,
        pesoChoritosG: Double?,
        mermaG: Double?,
        mermaUnidades: Int?
    ): Balance {
        val largo = largoCuelgaM?.takeIf { it > 0 } ?: LARGO_CUELGA_M
        val suma = pesosSubmuestras.takeIf { it.isNotEmpty() }?.sum()
        val choritosG = suma ?: pesoChoritosG
        val merma = mermaG?.takeIf { it >= 0 }
        val malla = pesoMallaG?.takeIf { it > 0 }
        val procesado = if (choritosG == null && merma == null) null else (choritosG ?: 0.0) + (merma ?: 0.0)
        val tramoM = tramoCm?.takeIf { it > 0 }?.let { it / 100.0 }
        val util = malla?.let { it - (merma ?: 0.0) } ?: choritosG
        val unitario = if (choritosG != null && conteo > 0) choritosG / conteo else null
        val pendiente = if (malla != null && procesado != null) malla - procesado else null
        val base = malla ?: procesado
        return Balance(
            pesoMallaG = malla,
            sumaSubmuestrasG = suma,
            submuestras = pesosSubmuestras.size,
            mermaG = merma,
            mermaUnidades = mermaUnidades,
            procesadoG = procesado,
            avancePct = if (malla != null && procesado != null) (procesado * 100 / malla).roundToInt() else null,
            diferenciaG = pendiente?.let(::r1),
            mermaPct = if (merma != null && base != null && base > 0) r1(merma * 100 / base) else null,
            mermaGPorMetro = if (merma != null && tramoM != null) r1(merma / tramoM) else null,
            mermaKgPorCuelga = if (merma != null && tramoM != null) r2(merma / tramoM * largo / 1000) else null,
            choritosPorMetro = tramoM?.let { (conteo / it).roundToInt() },
            choritosPorCuelga = tramoM?.let { (conteo / it * largo).roundToInt() },
            kgPorMetro = if (util != null && tramoM != null && util > 0) r2(util / tramoM / 1000) else null,
            kgPorCuelga = if (util != null && tramoM != null && util > 0) r2(util / tramoM * largo / 1000) else null,
            choritosEstimadosMalla = if (unitario != null && unitario > 0 && pendiente != null && pendiente > 0 && merma == null)
                conteo + (pendiente / unitario).roundToInt() else null,
            largoCuelgaM = largo
        )
    }

    fun de(m: MuestraResumen): Balance = calcular(
        m.conteo, m.tramoCm, m.largoCuelgaM, m.pesoMallaG, pesos(m.pesosSubmuestras), m.pesoGramos, m.mermaPesoG,
        listOfNotNull(m.mermaRotos, m.mermaVacios, m.mermaOtros).takeIf { it.isNotEmpty() }?.sum()
    )

    fun tipoNormalizado(tipo: String?): String = tipo?.trim()?.ifBlank { null } ?: TIPOS.first()

    fun evolucion(historial: List<MuestraResumen>): List<PuntoEvolucion> {
        val orden = historial.sortedBy { it.fechaHora }
        var anterior: MuestraResumen? = null
        return orden.map { m ->
            val prev = anterior
            val crec = if (prev?.calibrePromedioMm != null && m.calibrePromedioMm != null) r1(m.calibrePromedioMm - prev.calibrePromedioMm) else null
            val meses = prev?.let { (m.fechaHora - it.fechaHora) / MS_MES }
            anterior = m
            PuntoEvolucion(
                m.fechaHora, m.calibrePromedioMm, crec,
                if (crec != null && meses != null && meses > 0.2) r1(crec / meses) else null,
                m.enTallaPct, Jornada.porKg(m)?.roundToInt()
            )
        }
    }
}

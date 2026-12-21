package com.acuimuestra.app.calculo

import com.acuimuestra.app.data.model.MuestraResumen
import kotlin.math.roundToInt

data class FilaLinea(
    val centro: String,
    val tren: String,
    val linea: String,
    val muestras: Int,
    val choritos: Int,
    val calibreMm: Double?,
    val enTallaPct: Int?,
    val porKg: Int?,
    val tiempoSeg: Int?,
    val kgPorMetro: Double? = null
)

data class ResumenJornada(
    val muestras: Int,
    val choritos: Int,
    val calibreMm: Double?,
    val enTallaPct: Int?,
    val porKg: Int?,
    val tiempoSeg: Int?,
    val porHora: Int?,
    val inicio: Long?,
    val fin: Long?,
    val lineas: List<FilaLinea>
)

object Jornada {
    fun porKg(m: MuestraResumen): Double? {
        val peso = m.pesoGramos ?: m.pesoEstimadoG ?: return null
        return if (peso <= 0.0 || m.conteo <= 0) null else m.conteo / (peso / 1000.0)
    }

    private fun promedio(valores: List<Double>): Double? = if (valores.isEmpty()) null else valores.average()

    private fun fila(lista: List<MuestraResumen>): FilaLinea {
        val p = lista.first()
        return FilaLinea(
            p.centroNombre, p.trenNombre, p.lineaNombre, lista.size, lista.sumOf { it.conteo },
            promedio(lista.mapNotNull { it.calibrePromedioMm })?.let { Math.round(it * 10) / 10.0 },
            promedio(lista.mapNotNull { it.enTallaPct?.toDouble() })?.roundToInt(),
            promedio(lista.mapNotNull(::porKg))?.roundToInt(),
            promedio(lista.mapNotNull { it.duracionSeg?.toDouble() })?.roundToInt(),
            promedio(lista.mapNotNull { Metodologia.kgPorMetro(it.pesoGramos, it.tramoCm) })?.let { Math.round(it * 100) / 100.0 }
        )
    }

    fun resumir(lista: List<MuestraResumen>): ResumenJornada {
        val orden = lista.sortedBy { it.fechaHora }
        val total = if (orden.isEmpty()) null else fila(orden)
        val tiempo = total?.tiempoSeg
        return ResumenJornada(
            muestras = orden.size,
            choritos = orden.sumOf { it.conteo },
            calibreMm = total?.calibreMm,
            enTallaPct = total?.enTallaPct,
            porKg = total?.porKg,
            tiempoSeg = tiempo,
            porHora = tiempo?.takeIf { it > 0 }?.let { (3600.0 / it).roundToInt() },
            inicio = orden.firstOrNull()?.fechaHora,
            fin = orden.lastOrNull()?.fechaHora,
            lineas = orden.groupBy { Triple(it.centroNombre, it.trenNombre, it.lineaNombre) }.values.map(::fila)
        )
    }
}
